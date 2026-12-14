package com.pablo.gamestore.service;

import com.pablo.gamestore.dao.AlquilerDetalleDAO;
import com.pablo.gamestore.dao.BibliotecaDAO;
import com.pablo.gamestore.dao.ClienteDAO;
import com.pablo.gamestore.dao.ReservaDAO;
import com.pablo.gamestore.dao.TransaccionDAO;
import com.pablo.gamestore.dao.jdbc.AlquilerDetalleDAOImpl;
import com.pablo.gamestore.dao.jdbc.BibliotecaDAOImpl;
import com.pablo.gamestore.dao.jdbc.ClienteDAOImpl;
import com.pablo.gamestore.dao.jdbc.ReservaDAOImpl;
import com.pablo.gamestore.dao.jdbc.TransaccionDAOImpl;
import com.pablo.gamestore.dto.BibliotecaItemDTO;
import com.pablo.gamestore.dto.ImporteDTO;
import com.pablo.gamestore.model.AlquilerDetalle;
import com.pablo.gamestore.model.Cliente;
import com.pablo.gamestore.model.EstadoLicencia;
import com.pablo.gamestore.model.LineaTransaccion;
import com.pablo.gamestore.model.ReglasNegocio;
import com.pablo.gamestore.model.Reserva;
import com.pablo.gamestore.model.TipoTransaccion;
import com.pablo.gamestore.model.Transaccion;
import com.pablo.gamestore.security.SessionContext;
import com.pablo.gamestore.util.Formatos;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Panel "Mi Biblioteca": licencias del cliente, historial, reservas, prórrogas
 * y reactivaciones con recargo (CU-04, RF-08, RN-02, RN-05, CL-02).
 *
 * Cada prórroga o reactivación es un cobro: se registra como una nueva Transaccion
 * de tipo ALQUILER (sin AlquilerDetalle propio; el contrato sigue siendo el original)
 * y suma puntos de fidelidad, como indica el paso 6 del CU-04.
 */
public class BibliotecaService extends ServicioBase {

    /** Presupuesto que se enseña antes de confirmar una prórroga o reactivación. */
    public record PresupuestoRenovacion(ImporteDTO importe, LocalDateTime nuevaFechaLimite, long diasDemora) {
    }

    private final BibliotecaDAO bibliotecaDAO;
    private final AlquilerDetalleDAO alquilerDetalleDAO;
    private final TransaccionDAO transaccionDAO;
    private final ClienteDAO clienteDAO;
    private final ReservaDAO reservaDAO;
    private final VencimientoService vencimientoService;

    public BibliotecaService() {
        this(new BibliotecaDAOImpl(), new AlquilerDetalleDAOImpl(), new TransaccionDAOImpl(),
                new ClienteDAOImpl(), new ReservaDAOImpl(), new VencimientoService());
    }

    public BibliotecaService(BibliotecaDAO bibliotecaDAO, AlquilerDetalleDAO alquilerDetalleDAO,
                             TransaccionDAO transaccionDAO, ClienteDAO clienteDAO, ReservaDAO reservaDAO,
                             VencimientoService vencimientoService) {
        this.bibliotecaDAO = bibliotecaDAO;
        this.alquilerDetalleDAO = alquilerDetalleDAO;
        this.transaccionDAO = transaccionDAO;
        this.clienteDAO = clienteDAO;
        this.reservaDAO = reservaDAO;
        this.vencimientoService = vencimientoService;
    }

    // ------------------------------------------------------------------
    // Consultas
    // ------------------------------------------------------------------

    /** Títulos del cliente con su semáforo calculado. Antes se actualizan los vencimientos. */
    public List<BibliotecaItemDTO> getBiblioteca(int clienteId) {
        SessionContext.exigirCliente(clienteId);
        vencimientoService.procesar();
        LocalDateTime ahora = LocalDateTime.now();
        List<BibliotecaItemDTO> items = leer(conn -> bibliotecaDAO.findItemsCliente(conn, clienteId));
        for (BibliotecaItemDTO item : items) {
            if (!item.esPermanente()) {
                completarEstadoAlquiler(item, ahora);
            }
        }
        return items;
    }

    public List<Transaccion> getHistorial(int clienteId) {
        SessionContext.exigirCliente(clienteId);
        return leer(conn -> transaccionDAO.findByCliente(conn, clienteId));
    }

    public List<Reserva> getReservas(int clienteId) {
        SessionContext.exigirCliente(clienteId);
        return leer(conn -> reservaDAO.findByCliente(conn, clienteId));
    }

    public Cliente getCliente(int clienteId) {
        SessionContext.exigirCliente(clienteId);
        return leer(conn -> clienteDAO.findById(conn, clienteId))
                .orElseThrow(() -> new BusinessException("El cliente no existe."));
    }

    private void completarEstadoAlquiler(BibliotecaItemDTO item, LocalDateTime ahora) {
        AlquilerDetalle d = new AlquilerDetalle(0, 0, item.getFechaLimite());
        d.setEstadoLicencia(item.getEstadoLicencia());
        item.setInicioVentanaExtension(d.inicioVentanaExtension());
        item.setTiempoRestante(d.tiempoRestante(ahora));
        item.setDiasDemora(d.diasDemora(ahora));
        item.setRecargoDemora(d.calcularPenalizacion(ahora));
        item.setSuperaCortesia(d.superaPeriodoCortesia(ahora));
        item.setSemaforo(d.semaforo(ahora));
    }

    // ------------------------------------------------------------------
    // CU-04 flujo principal: prórroga dentro de plazo
    // ------------------------------------------------------------------

    public PresupuestoRenovacion presupuestoProrroga(int clienteId, int alquilerId, int semanas, boolean canjear) {
        CalculadoraImportes.validarSemanas(semanas);
        AlquilerDetalle d = cargarAlquilerDelCliente(clienteId, alquilerId);
        Cliente cliente = getCliente(clienteId);
        return new PresupuestoRenovacion(
                CalculadoraImportes.calcular(CalculadoraImportes.precioSemanas(d.getPrecioAlquilerSemana(), semanas),
                        BigDecimal.ZERO, canjear, cliente.getPuntosFidelidad()),
                CalculadoraImportes.sumarSemanas(d.getFechaLimite(), semanas), 0);
    }

    public OperationResult<AlquilerDetalle> prorrogar(int clienteId, int alquilerId, int semanas, boolean canjear) {
        return ejecutar(() -> {
            SessionContext.exigirCliente(clienteId);
            CalculadoraImportes.validarSemanas(semanas);
            LocalDateTime ahora = LocalDateTime.now();
            OperationResult<AlquilerDetalle> resultado = enTransaccion(conn -> {
                AlquilerDetalle d = cargarAlquilerDelCliente(conn, clienteId, alquilerId);
                comprobarExtensionDisponible(d);
                if (d.getEstadoLicencia() != EstadoLicencia.ACTIVO || d.estaVencido(ahora)) {
                    throw new BusinessException("Este alquiler ya ha vencido: usa \"Reactivar licencia\" (se aplica recargo).");
                }
                if (!d.estaEnVentanaExtension(ahora)) {
                    throw new BusinessException("Solo puedes extender el alquiler cuando le queden "
                            + ReglasNegocio.DIAS_ANTES_PARA_EXTENDER + " días o menos (a partir del "
                            + Formatos.fechaHora(d.inicioVentanaExtension()) + ").");
                }
                Cliente cliente = clienteDAO.findById(conn, clienteId)
                        .orElseThrow(() -> new BusinessException("El cliente no existe."));
                ImporteDTO importe = CalculadoraImportes.calcular(
                        CalculadoraImportes.precioSemanas(d.getPrecioAlquilerSemana(), semanas),
                        BigDecimal.ZERO, canjear, cliente.getPuntosFidelidad());
                LocalDateTime nuevaFecha = CalculadoraImportes.sumarSemanas(d.getFechaLimite(), semanas);

                if (!alquilerDetalleDAO.aplicarExtension(conn, d.getId(), EstadoLicencia.ACTIVO,
                        nuevaFecha, BigDecimal.ZERO, EstadoLicencia.ACTIVO)) {
                    throw new BusinessException("El estado de la licencia ha cambiado. Actualiza la biblioteca.");
                }
                registrarCobro(conn, clienteId, d, semanas, importe);
                d.setFechaLimite(nuevaFecha);
                return OperationResult.ok("Alquiler ampliado hasta el " + Formatos.fechaHora(nuevaFecha)
                        + ". Importe: " + Formatos.euros(importe.total()) + ".", d);
            });
            return resultado;
        });
    }

    // ------------------------------------------------------------------
    // CU-04 FA-01: reactivación con recargo dentro del periodo de cortesía
    // ------------------------------------------------------------------

    public PresupuestoRenovacion presupuestoReactivacion(int clienteId, int alquilerId, int semanas, boolean canjear) {
        CalculadoraImportes.validarSemanas(semanas);
        LocalDateTime ahora = LocalDateTime.now();
        AlquilerDetalle d = cargarAlquilerDelCliente(clienteId, alquilerId);
        Cliente cliente = getCliente(clienteId);
        return new PresupuestoRenovacion(
                CalculadoraImportes.calcular(CalculadoraImportes.precioSemanas(d.getPrecioAlquilerSemana(), semanas),
                        d.calcularPenalizacion(ahora), canjear, cliente.getPuntosFidelidad()),
                CalculadoraImportes.sumarSemanas(ahora, semanas), d.diasDemora(ahora));
    }

    public OperationResult<AlquilerDetalle> reactivar(int clienteId, int alquilerId, int semanas, boolean canjear) {
        return ejecutar(() -> {
            SessionContext.exigirCliente(clienteId);
            CalculadoraImportes.validarSemanas(semanas);
            LocalDateTime ahora = LocalDateTime.now();
            OperationResult<AlquilerDetalle> resultado = enTransaccion(conn -> {
                AlquilerDetalle d = cargarAlquilerDelCliente(conn, clienteId, alquilerId);
                // CL-02 / E-01: pasados los 3 días de cortesía ya no se puede reactivar
                if (d.getEstadoLicencia() == EstadoLicencia.REVOCADO || d.superaPeriodoCortesia(ahora)) {
                    throw new BusinessException("La licencia expiró definitivamente al superar los "
                            + "3 días de cortesía. Debes contratar un nuevo alquiler desde la tienda.");
                }
                if (!d.estaVencido(ahora)) {
                    throw new BusinessException("El alquiler sigue en plazo: usa \"Extender alquiler\" (sin recargo).");
                }
                comprobarExtensionDisponible(d);
                Cliente cliente = clienteDAO.findById(conn, clienteId)
                        .orElseThrow(() -> new BusinessException("El cliente no existe."));
                BigDecimal recargo = d.calcularPenalizacion(ahora);
                ImporteDTO importe = CalculadoraImportes.calcular(
                        CalculadoraImportes.precioSemanas(d.getPrecioAlquilerSemana(), semanas),
                        recargo, canjear, cliente.getPuntosFidelidad());
                LocalDateTime nuevaFecha = CalculadoraImportes.sumarSemanas(ahora, semanas);

                if (!alquilerDetalleDAO.aplicarExtension(conn, d.getId(), d.getEstadoLicencia(),
                        nuevaFecha, recargo, EstadoLicencia.ACTIVO)) {
                    throw new BusinessException("El estado de la licencia ha cambiado. Actualiza la biblioteca.");
                }
                registrarCobro(conn, clienteId, d, semanas, importe);
                d.setFechaLimite(nuevaFecha);
                d.setEstadoLicencia(EstadoLicencia.ACTIVO);
                return OperationResult.ok("Licencia reactivada hasta el " + Formatos.fechaHora(nuevaFecha)
                        + ". Recargo por demora: " + Formatos.euros(recargo)
                        + ". Total: " + Formatos.euros(importe.total()) + ".", d);
            });
            return resultado;
        });
    }

    // ------------------------------------------------------------------

    /** Solo se permite una extensión por alquiler (prórroga o reactivación). */
    private static void comprobarExtensionDisponible(AlquilerDetalle d) {
        if (!d.puedeRenovarse()) {
            throw new BusinessException("Ya has usado la extensión de este alquiler (solo se permite "
                    + ReglasNegocio.MAX_RENOVACIONES + "). Cuando termine podrás volver a alquilarlo desde la tienda.");
        }
    }

    /** Nueva transacción de cobro (prórroga/reactivación) y puntos de fidelidad. */
    private void registrarCobro(Connection conn, int clienteId, AlquilerDetalle d, int semanas, ImporteDTO importe)
            throws SQLException {
        Transaccion t = new Transaccion(0, clienteId, null, LocalDateTime.now(), TipoTransaccion.ALQUILER, importe.total());
        LineaTransaccion linea = new LineaTransaccion(d.getVideojuegoId(), semanas, d.getPrecioAlquilerSemana());
        linea.setClaveDigitalId(d.getClaveDigitalId()); // Misma clave: el contrato no cambia
        t.agregarLinea(linea);
        transaccionDAO.insert(conn, t);
        if (!clienteDAO.actualizarPuntos(conn, clienteId, importe.puntosCanjeados(), importe.puntosGanados())) {
            throw new BusinessException("No tienes puntos suficientes para el canje.");
        }
    }

    private AlquilerDetalle cargarAlquilerDelCliente(int clienteId, int alquilerId) {
        SessionContext.exigirCliente(clienteId);
        return leer(conn -> cargarAlquilerDelCliente(conn, clienteId, alquilerId));
    }

    /** Comprueba que el alquiler existe y que pertenece al cliente que lo pide (seguridad). */
    private AlquilerDetalle cargarAlquilerDelCliente(Connection conn, int clienteId, int alquilerId) throws SQLException {
        return alquilerDetalleDAO.findById(conn, alquilerId)
                .filter(d -> d.getClienteId() == clienteId)
                .orElseThrow(() -> new BusinessException("No se encontró ese alquiler en tu biblioteca."));
    }
}
