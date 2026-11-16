package com.pablo.gamestore.service;

import com.pablo.gamestore.dao.*;
import com.pablo.gamestore.model.*;
import com.pablo.gamestore.util.DatabaseConnection;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Servicio encargado de la gestión del área "Mi Biblioteca",
 * control de vencimientos, prórrogas, reactivaciones con recargo de mora y revocaciones FIFO
 * (CU-04, RF-08, RN-02, RN-03, RN-04, CL-02).
 */
public class BibliotecaService {

    private final AlquilerDetalleDAO alquilerDetalleDAO;
    private final TransaccionDAO transaccionDAO;
    private final VideojuegoDAO videojuegoDAO;
    private final ClaveDigitalDAO claveDigitalDAO;
    private final ClienteDAO clienteDAO;
    private final ReservaDAO reservaDAO;

    public BibliotecaService() {
        this(new AlquilerDetalleDAOImpl(), new TransaccionDAOImpl(), new VideojuegoDAOImpl(),
             new ClaveDigitalDAOImpl(), new ClienteDAOImpl(), new ReservaDAOImpl());
    }

    public BibliotecaService(AlquilerDetalleDAO alquilerDetalleDAO, TransaccionDAO transaccionDAO,
                             VideojuegoDAO videojuegoDAO, ClaveDigitalDAO claveDigitalDAO,
                             ClienteDAO clienteDAO, ReservaDAO reservaDAO) {
        this.alquilerDetalleDAO = alquilerDetalleDAO;
        this.transaccionDAO = transaccionDAO;
        this.videojuegoDAO = videojuegoDAO;
        this.claveDigitalDAO = claveDigitalDAO;
        this.clienteDAO = clienteDAO;
        this.reservaDAO = reservaDAO;
    }

    /**
     * Recupera todos los títulos asociados a la biblioteca del cliente (compras y alquileres).
     */
    public List<BibliotecaItemDTO> getBibliotecaCliente(int clienteId) {
        // Ejecutar primero la sincronización automática de vencimientos
        procesarVencimientosAutomatizados();

        List<BibliotecaItemDTO> items = new ArrayList<>();
        List<Transaccion> transacciones = transaccionDAO.findByCliente(clienteId);

        for (Transaccion t : transacciones) {
            for (LineaTransaccion linea : t.getLineas()) {
                Optional<Videojuego> vjOpt = videojuegoDAO.findById(linea.getVideojuegoId());
                if (vjOpt.isEmpty()) continue;
                Videojuego vj = vjOpt.get();

                BibliotecaItemDTO item = new BibliotecaItemDTO();
                item.setVideojuegoId(vj.getId());
                item.setTitulo(vj.getTitulo());
                item.setGenero(vj.getGenero());
                item.setPegi(vj.getPegi());
                item.setSinopsis(vj.getSinopsis());
                item.setTipoAcceso(t.getTipo());

                if (t.getTipo() == TipoTransaccion.VENTA) {
                    item.setSemaforoColor("VERDE");
                    item.setEstadoLicencia(EstadoLicencia.ACTIVO);
                    item.setCodigoActivacion("PROPIEDAD PERMANENTE");
                    items.add(item);
                } else if (t.getTipo() == TipoTransaccion.ALQUILER) {
                    Optional<AlquilerDetalle> detalleOpt = alquilerDetalleDAO.findByTransaccionId(t.getId());
                    if (detalleOpt.isPresent()) {
                        AlquilerDetalle d = detalleOpt.get();
                        // No mostrar licencias revocadas definitivamente
                        if (d.getEstadoLicencia() == EstadoLicencia.REVOCADO) {
                            continue;
                        }

                        item.setAlquilerDetalleId(d.getId());
                        item.setCodigoActivacion(d.getCodigoActivacion());
                        item.setFechaLimite(d.getFechaLimite());
                        item.setDiasRestantes(d.getDiasRestantes());
                        item.setDiasDemora(d.getDiasDemora());
                        item.setRecargoDemora(d.calcularPenalizacion());
                        item.setEstadoLicencia(d.getEstadoLicencia());
                        item.setSemaforoColor(d.getSemaforoColor());
                        items.add(item);
                    }
                }
            }
        }
        return items;
    }

    /**
     * Prórroga de alquiler dentro de plazo (demora = 0) (CU-04 flujo principal).
     */
    public OperationResult<AlquilerDetalle> prorrogarAlquiler(int alquilerDetalleId, int semanasAdicionales) {
        if (semanasAdicionales <= 0) {
            return OperationResult.error("Debes indicar al menos 1 semana adicional.");
        }

        Optional<AlquilerDetalle> detalleOpt = alquilerDetalleDAO.findById(alquilerDetalleId);
        if (detalleOpt.isEmpty()) {
            return OperationResult.error("Registro de alquiler no encontrado.");
        }
        AlquilerDetalle detalle = detalleOpt.get();

        if (detalle.getEstadoLicencia() != EstadoLicencia.ACTIVO || detalle.getDiasDemora() > 0) {
            return OperationResult.error("El alquiler tiene días de demora. Utiliza la opción de reactivación con recargo.");
        }

        LocalDateTime nuevaFecha = detalle.getFechaLimite().plusDays(semanasAdicionales * 7L);
        boolean ok = alquilerDetalleDAO.actualizarFechaLimiteYEstado(
                detalle.getId(), nuevaFecha, BigDecimal.ZERO, EstadoLicencia.ACTIVO, null);

        if (ok) {
            detalle.setFechaLimite(nuevaFecha);
            return OperationResult.ok("Prórroga completada con éxito. Nueva fecha límite: " + nuevaFecha.toLocalDate(), detalle);
        }
        return OperationResult.error("Error al actualizar la prórroga en base de datos.");
    }

    /**
     * Reactivación de licencia en periodo de cortesía abonando recargo de demora (RN-02, RN-03, FA-01, CL-02).
     */
    public OperationResult<AlquilerDetalle> reactivarAlquilerConDemora(int alquilerDetalleId, int semanasNuevas) {
        if (semanasNuevas <= 0) {
            return OperationResult.error("Debes contratar al menos 1 semana adicional para reactivar.");
        }

        Optional<AlquilerDetalle> detalleOpt = alquilerDetalleDAO.findById(alquilerDetalleId);
        if (detalleOpt.isEmpty()) {
            return OperationResult.error("Registro de alquiler no encontrado.");
        }
        AlquilerDetalle detalle = detalleOpt.get();

        // Validar si superó el plazo de gracia de 3 días (CL-02)
        if (detalle.debeRevocarse() || detalle.getEstadoLicencia() == EstadoLicencia.REVOCADO) {
            return OperationResult.error("La licencia ha superado los 3 días de cortesía y fue revocada definitivamente (CL-02). Debes alquilar nuevamente desde la tienda.");
        }

        // Cómputo de penalización: 1,50 € por cada día de mora (RN-02)
        BigDecimal penalizacion = detalle.calcularPenalizacion();
        LocalDateTime nuevaFecha = LocalDateTime.now().plusDays(semanasNuevas * 7L);

        boolean ok = alquilerDetalleDAO.actualizarFechaLimiteYEstado(
                detalle.getId(), nuevaFecha, penalizacion, EstadoLicencia.ACTIVO, null);

        if (ok) {
            detalle.setFechaLimite(nuevaFecha);
            detalle.setEstadoLicencia(EstadoLicencia.ACTIVO);
            detalle.setRecargoDemora(penalizacion);
            return OperationResult.ok("Licencia reactivada correctamente tras abonar recargo de " + penalizacion + " €. Válida hasta " + nuevaFecha.toLocalDate(), detalle);
        }

        return OperationResult.error("Error al reactivar la licencia en base de datos.");
    }

    /**
     * Proceso automatizado de revocación y gestión de colas FIFO (RN-03, RN-04, FA-02).
     */
    public int procesarVencimientosAutomatizados() {
        List<AlquilerDetalle> vencidos = alquilerDetalleDAO.findVencidosOEnCortesia();
        int procesados = 0;

        for (AlquilerDetalle d : vencidos) {
            long diasDemora = d.getDiasDemora();

            // Caso 1: Vencido hace <= 3 días naturales (Suspender acceso)
            if (diasDemora > 0 && diasDemora <= AlquilerDetalle.DIAS_CORTESIA) {
                if (d.getEstadoLicencia() != EstadoLicencia.SUSPENDIDO) {
                    alquilerDetalleDAO.actualizarEstado(d.getId(), EstadoLicencia.SUSPENDIDO, null);
                    procesados++;
                }
            }
            // Caso 2: Superó los 3 días naturales de cortesía (Revocación y reasignación FIFO)
            else if (diasDemora > AlquilerDetalle.DIAS_CORTESIA) {
                Connection conn = null;
                try {
                    conn = DatabaseConnection.getConnection();
                    conn.setAutoCommit(false);

                    // 1. Marcar licencia como REVOCADO
                    alquilerDetalleDAO.actualizarEstado(d.getId(), EstadoLicencia.REVOCADO, conn);

                    // 2. Sancionar al cliente por impago prolongado (RN-03)
                    Optional<Transaccion> transOpt = transaccionDAO.findById(d.getTransaccionId());
                    if (transOpt.isPresent()) {
                        clienteDAO.setSancionado(transOpt.get().getClienteId(), true, conn);
                    }

                    // 3. Regla RN-04: Prioridad estricta en cola de reservas FIFO
                    Optional<Reserva> reservaOpt = reservaDAO.findPrimeraPendienteFIFO(d.getVideojuegoId(), conn);
                    if (reservaOpt.isPresent()) {
                        Reserva reserva = reservaOpt.get();
                        reservaDAO.actualizarEstado(reserva.getId(), EstadoReserva.COMPLETADA, conn);
                        // La clave pasa a DISPONIBLE pero queda reservada o se asigna directamente
                        claveDigitalDAO.updateEstado(d.getClaveDigitalId(), EstadoClave.DISPONIBLE, conn);
                        System.out.println("[BibliotecaService] Clave liberada reasignada al cliente en espera ID: " + reserva.getClienteId());
                    } else {
                        // Vuelve a estar DISPONIBLE para la tienda pública
                        claveDigitalDAO.updateEstado(d.getClaveDigitalId(), EstadoClave.DISPONIBLE, conn);
                    }

                    conn.commit();
                    procesados++;
                } catch (Exception e) {
                    if (conn != null) {
                        try { conn.rollback(); } catch (SQLException ignored) {}
                    }
                    System.err.println("[BibliotecaService] Error en revocación desatendida: " + e.getMessage());
                } finally {
                    if (conn != null) {
                        try { conn.setAutoCommit(true); conn.close(); } catch (SQLException ignored) {}
                    }
                }
            }
        }
        return procesados;
    }
}
