package com.pablo.gamestore.service;

import com.pablo.gamestore.dao.AlquilerDetalleDAO;
import com.pablo.gamestore.dao.BibliotecaDAO;
import com.pablo.gamestore.dao.ClaveDigitalDAO;
import com.pablo.gamestore.dao.ClienteDAO;
import com.pablo.gamestore.dao.ReservaDAO;
import com.pablo.gamestore.dao.TransaccionDAO;
import com.pablo.gamestore.dao.VideojuegoDAO;
import com.pablo.gamestore.dao.jdbc.AlquilerDetalleDAOImpl;
import com.pablo.gamestore.dao.jdbc.BibliotecaDAOImpl;
import com.pablo.gamestore.dao.jdbc.ClaveDigitalDAOImpl;
import com.pablo.gamestore.dao.jdbc.ClienteDAOImpl;
import com.pablo.gamestore.dao.jdbc.ReservaDAOImpl;
import com.pablo.gamestore.dao.jdbc.TransaccionDAOImpl;
import com.pablo.gamestore.dao.jdbc.VideojuegoDAOImpl;
import com.pablo.gamestore.dto.BibliotecaItemDTO;
import com.pablo.gamestore.dto.ContextoClienteDTO;
import com.pablo.gamestore.dto.ImporteDTO;
import com.pablo.gamestore.model.AlquilerDetalle;
import com.pablo.gamestore.model.ClaveDigital;
import com.pablo.gamestore.model.Cliente;
import com.pablo.gamestore.model.EstadoClave;
import com.pablo.gamestore.model.EstadoReserva;
import com.pablo.gamestore.model.LineaTransaccion;
import com.pablo.gamestore.model.ReglasNegocio;
import com.pablo.gamestore.model.Reserva;
import com.pablo.gamestore.model.TipoTransaccion;
import com.pablo.gamestore.model.Transaccion;
import com.pablo.gamestore.model.Videojuego;
import com.pablo.gamestore.security.SessionContext;
import com.pablo.gamestore.util.Formatos;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Tienda y catálogo: compra definitiva, alquiler semanal y cola de reservas
 * (CU-03, CU-05, CU-06, RF-06, RF-07, RF-09, RN-01, RN-03, RN-04, RN-05, RN-06, CL-01).
 */
public class TiendaService extends ServicioBase {

    private final VideojuegoDAO videojuegoDAO;
    private final ClaveDigitalDAO claveDigitalDAO;
    private final ClienteDAO clienteDAO;
    private final TransaccionDAO transaccionDAO;
    private final AlquilerDetalleDAO alquilerDetalleDAO;
    private final ReservaDAO reservaDAO;
    private final BibliotecaDAO bibliotecaDAO;

    public TiendaService() {
        this(new VideojuegoDAOImpl(), new ClaveDigitalDAOImpl(), new ClienteDAOImpl(), new TransaccionDAOImpl(),
                new AlquilerDetalleDAOImpl(), new ReservaDAOImpl(), new BibliotecaDAOImpl());
    }

    public TiendaService(VideojuegoDAO videojuegoDAO, ClaveDigitalDAO claveDigitalDAO, ClienteDAO clienteDAO,
                         TransaccionDAO transaccionDAO, AlquilerDetalleDAO alquilerDetalleDAO,
                         ReservaDAO reservaDAO, BibliotecaDAO bibliotecaDAO) {
        this.videojuegoDAO = videojuegoDAO;
        this.claveDigitalDAO = claveDigitalDAO;
        this.clienteDAO = clienteDAO;
        this.transaccionDAO = transaccionDAO;
        this.alquilerDetalleDAO = alquilerDetalleDAO;
        this.reservaDAO = reservaDAO;
        this.bibliotecaDAO = bibliotecaDAO;
    }

    // ------------------------------------------------------------------
    // Consultas del catálogo
    // ------------------------------------------------------------------

    public List<Videojuego> getCatalogo() {
        return leer(conn -> videojuegoDAO.findAll(conn, true));
    }

    /** Filtro tradicional por texto, género y rango de precio (también es el plan B si falla la IA, CL-04). */
    public List<Videojuego> buscar(String texto, String genero, BigDecimal precioMin, BigDecimal precioMax) {
        return leer(conn -> videojuegoDAO.buscar(conn, texto, genero, precioMin, precioMax));
    }

    public List<String> getGeneros() {
        return leer(videojuegoDAO::findGeneros);
    }

    /** Estado del cliente respecto al catálogo (3 consultas en total, no una por juego). */
    public ContextoClienteDTO getContextoCliente(int clienteId) {
        SessionContext.exigirCliente(clienteId);
        return leer(conn -> {
            Cliente cliente = clienteDAO.findById(conn, clienteId)
                    .orElseThrow(() -> new BusinessException("El cliente no existe."));
            Set<Integer> enBiblioteca = bibliotecaDAO.findItemsCliente(conn, clienteId).stream()
                    .map(BibliotecaItemDTO::getVideojuegoId).collect(Collectors.toSet());
            List<Reserva> pendientes = reservaDAO.findByCliente(conn, clienteId).stream()
                    .filter(r -> r.getEstadoReserva() == EstadoReserva.PENDIENTE).toList();
            Set<Integer> apartados = pendientes.stream().filter(Reserva::tieneClaveApartada)
                    .map(Reserva::getVideojuegoId).collect(Collectors.toSet());
            Set<Integer> enCola = pendientes.stream().filter(r -> !r.tieneClaveApartada())
                    .map(Reserva::getVideojuegoId).collect(Collectors.toSet());
            int vigentes = alquilerDetalleDAO.contarAlquileresVigentes(conn, clienteId);
            return new ContextoClienteDTO(cliente, enBiblioteca, enCola, apartados, vigentes);
        });
    }

    /** Desglose que se muestra en el diálogo de confirmación antes de pagar. */
    public ImporteDTO presupuestoCompra(Videojuego juego, boolean canjear, int puntosCliente) {
        return CalculadoraImportes.calcular(juego.getPrecioVenta(), BigDecimal.ZERO, canjear, puntosCliente);
    }

    public ImporteDTO presupuestoAlquiler(Videojuego juego, int semanas, boolean canjear, int puntosCliente) {
        CalculadoraImportes.validarSemanas(semanas);
        return CalculadoraImportes.calcular(
                CalculadoraImportes.precioSemanas(juego.getPrecioAlquilerSemana(), semanas),
                BigDecimal.ZERO, canjear, puntosCliente);
    }

    // ------------------------------------------------------------------
    // CU-06 Comprar licencia permanente
    // ------------------------------------------------------------------

    public OperationResult<Transaccion> comprar(int clienteId, int videojuegoId, boolean canjearPuntos) {
        return ejecutar(() -> enTransaccion(conn -> {
            SessionContext.exigirCliente(clienteId);
            Cliente cliente = cargarCliente(conn, clienteId);
            Videojuego juego = cargarJuegoActivo(conn, videojuegoId);
            comprobarNoDuplicado(conn, clienteId, videojuegoId);

            Optional<Reserva> reserva = reservaDAO.findApartadaDeCliente(conn, clienteId, videojuegoId);
            ClaveDigital clave = obtenerClave(conn, videojuegoId, reserva);
            int claveId = clave.getId();
            ImporteDTO importe = CalculadoraImportes.calcular(juego.getPrecioVenta(), BigDecimal.ZERO,
                    canjearPuntos, cliente.getPuntosFidelidad());

            asignarClave(conn, claveId, EstadoClave.ASIGNADA);
            Transaccion t = nuevaTransaccion(clienteId, TipoTransaccion.VENTA, importe,
                    new LineaTransaccion(videojuegoId, 1, juego.getPrecioVenta()), claveId);
            transaccionDAO.insert(conn, t);
            aplicarPuntos(conn, clienteId, importe);
            if (reserva.isPresent()) {
                reservaDAO.completar(conn, reserva.get().getId());
            }

            return OperationResult.ok("Compra completada. Tu clave de " + juego.getTitulo() + " es " + clave.getCodigoActivacion()
                    + ". Has ganado " + importe.puntosGanados() + " puntos.", t);
        }));
    }

    // ------------------------------------------------------------------
    // CU-03 Contratar alquiler temporal
    // ------------------------------------------------------------------

    public OperationResult<Transaccion> alquilar(int clienteId, int videojuegoId, int semanas, boolean canjearPuntos) {
        return ejecutar(() -> {
            SessionContext.exigirCliente(clienteId);
            CalculadoraImportes.validarSemanas(semanas);
            OperationResult<Transaccion> resultado = enTransaccion(conn -> {
                Cliente cliente = cargarCliente(conn, clienteId);
                if (!cliente.puedeAlquilar()) {
                    throw new BusinessException("Tu cuenta tiene una restricción por impago de un alquiler anterior (RN-03). "
                            + "Contacta con el administrador para regularizarla.");
                }
                if (alquilerDetalleDAO.contarAlquileresVigentes(conn, clienteId) >= ReglasNegocio.MAX_ALQUILERES_SIMULTANEOS) {
                    throw new BusinessException("Ya tienes " + ReglasNegocio.MAX_ALQUILERES_SIMULTANEOS
                            + " alquileres activos, que es el máximo permitido (RN-01).");
                }
                Videojuego juego = cargarJuegoActivo(conn, videojuegoId);
                comprobarNoDuplicado(conn, clienteId, videojuegoId);

                Optional<Reserva> reserva = reservaDAO.findApartadaDeCliente(conn, clienteId, videojuegoId);
                ClaveDigital clave = obtenerClave(conn, videojuegoId, reserva);
                int claveId = clave.getId();
                ImporteDTO importe = CalculadoraImportes.calcular(
                        CalculadoraImportes.precioSemanas(juego.getPrecioAlquilerSemana(), semanas),
                        BigDecimal.ZERO, canjearPuntos, cliente.getPuntosFidelidad());
                LocalDateTime fechaLimite = CalculadoraImportes.sumarSemanas(LocalDateTime.now(), semanas);

                asignarClave(conn, claveId, EstadoClave.EN_ALQUILER);
                Transaccion t = nuevaTransaccion(clienteId, TipoTransaccion.ALQUILER, importe,
                        new LineaTransaccion(videojuegoId, semanas, juego.getPrecioAlquilerSemana()), claveId);
                transaccionDAO.insert(conn, t);
                alquilerDetalleDAO.insert(conn, new AlquilerDetalle(t.getId(), claveId, fechaLimite));
                aplicarPuntos(conn, clienteId, importe);
                if (reserva.isPresent()) {
                    reservaDAO.completar(conn, reserva.get().getId());
                }

                return OperationResult.ok("Alquiler contratado hasta el " + Formatos.fechaHora(fechaLimite)
                        + ". Tu clave es " + clave.getCodigoActivacion() + ".", t);
            });
            return resultado;
        });
    }

    // ------------------------------------------------------------------
    // CU-05 Reservar título sin claves disponibles
    // ------------------------------------------------------------------

    public OperationResult<Reserva> reservar(int clienteId, int videojuegoId) {
        return ejecutar(() -> enTransaccion(conn -> {
            SessionContext.exigirCliente(clienteId);
            cargarCliente(conn, clienteId);
            Videojuego juego = cargarJuegoActivo(conn, videojuegoId);
            comprobarNoDuplicado(conn, clienteId, videojuegoId);
            if (reservaDAO.tieneReservaPendiente(conn, clienteId, videojuegoId)) {
                throw new BusinessException("Ya estás en la lista de espera de este título.");
            }
            if (juego.hayStock()) {
                throw new BusinessException("Hay claves disponibles: puedes comprarlo o alquilarlo directamente.");
            }
            Reserva r = new Reserva(0, clienteId, videojuegoId, LocalDateTime.now(), EstadoReserva.PENDIENTE);
            reservaDAO.insert(conn, r);
            return OperationResult.ok("Te has apuntado a la lista de espera de " + juego.getTitulo()
                    + ". La primera clave que quede libre se apartará para ti por orden de llegada.", r);
        }));
    }

    // ------------------------------------------------------------------
    // Pasos comunes de compra y alquiler (antes duplicados en los dos métodos)
    // ------------------------------------------------------------------

    private Cliente cargarCliente(Connection conn, int clienteId) throws SQLException {
        return clienteDAO.findById(conn, clienteId)
                .orElseThrow(() -> new BusinessException("El cliente no existe."));
    }

    private Videojuego cargarJuegoActivo(Connection conn, int videojuegoId) throws SQLException {
        return videojuegoDAO.findById(conn, videojuegoId)
                .filter(Videojuego::isActivo)
                .orElseThrow(() -> new BusinessException("El videojuego no está disponible en el catálogo."));
    }

    /** RN-06: no se puede adquirir ni alquilar un título del que ya se tiene licencia vigente. */
    private void comprobarNoDuplicado(Connection conn, int clienteId, int videojuegoId) throws SQLException {
        if (alquilerDetalleDAO.tieneLicenciaVigente(conn, clienteId, videojuegoId)) {
            throw new BusinessException("Ya tienes una licencia vigente de este título en tu biblioteca (RN-06).");
        }
    }

    /** Usa la clave apartada para el cliente (RN-04) o, si no tiene, la primera libre del público (CL-01). */
    private ClaveDigital obtenerClave(Connection conn, int videojuegoId, Optional<Reserva> reserva) throws SQLException {
        Optional<ClaveDigital> clave = reserva.isPresent()
                ? claveDigitalDAO.findById(conn, reserva.get().getClaveDigitalId())
                : claveDigitalDAO.findPrimeraLibre(conn, videojuegoId);
        return clave.orElseThrow(() -> new BusinessException(
                "No quedan claves disponibles de este título. Puedes apuntarte a la lista de espera (CL-01)."));
    }

    /** El UPDATE solo funciona si la clave sigue DISPONIBLE: evita entregar la misma clave dos veces. */
    private void asignarClave(Connection conn, int claveId, EstadoClave nuevoEstado) throws SQLException {
        if (!claveDigitalDAO.cambiarEstado(conn, claveId, EstadoClave.DISPONIBLE, nuevoEstado)) {
            throw new BusinessException("La clave acaba de asignarse a otro cliente. Vuelve a intentarlo.");
        }
    }

    private void aplicarPuntos(Connection conn, int clienteId, ImporteDTO importe) throws SQLException {
        if (!clienteDAO.actualizarPuntos(conn, clienteId, importe.puntosCanjeados(), importe.puntosGanados())) {
            throw new BusinessException("No tienes puntos suficientes para el canje.");
        }
    }

    private Transaccion nuevaTransaccion(int clienteId, TipoTransaccion tipo, ImporteDTO importe,
                                         LineaTransaccion linea, int claveId) {
        Transaccion t = new Transaccion(0, clienteId, null, LocalDateTime.now(), tipo, importe.total());
        linea.setClaveDigitalId(claveId);
        t.agregarLinea(linea);
        return t;
    }
}
