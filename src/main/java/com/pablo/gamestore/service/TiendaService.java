package com.pablo.gamestore.service;

import com.pablo.gamestore.dao.*;
import com.pablo.gamestore.model.*;
import com.pablo.gamestore.util.DatabaseConnection;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Servicio encargado de la operativa de Tienda y Catálogo:
 * compras definitivas, alquileres semanales y reservas FIFO (CU-03, CU-05, CU-06, RN-01, RN-02, RN-05, RN-06).
 */
public class TiendaService {

    public static final BigDecimal DESCUENTO_PUNTOS = new BigDecimal("5.00");
    public static final int PUNTOS_REQUERIDOS_CANJE = 100;

    private final VideojuegoDAO videojuegoDAO;
    private final ClaveDigitalDAO claveDigitalDAO;
    private final ClienteDAO clienteDAO;
    private final TransaccionDAO transaccionDAO;
    private final AlquilerDetalleDAO alquilerDetalleDAO;
    private final ReservaDAO reservaDAO;

    public TiendaService() {
        this(new VideojuegoDAOImpl(), new ClaveDigitalDAOImpl(), new ClienteDAOImpl(),
             new TransaccionDAOImpl(), new AlquilerDetalleDAOImpl(), new ReservaDAOImpl());
    }

    public TiendaService(VideojuegoDAO videojuegoDAO, ClaveDigitalDAO claveDigitalDAO,
                         ClienteDAO clienteDAO, TransaccionDAO transaccionDAO,
                         AlquilerDetalleDAO alquilerDetalleDAO, ReservaDAO reservaDAO) {
        this.videojuegoDAO = videojuegoDAO;
        this.claveDigitalDAO = claveDigitalDAO;
        this.clienteDAO = clienteDAO;
        this.transaccionDAO = transaccionDAO;
        this.alquilerDetalleDAO = alquilerDetalleDAO;
        this.reservaDAO = reservaDAO;
    }

    public List<Videojuego> getCatalogo(boolean soloActivos) {
        return videojuegoDAO.findAll(soloActivos);
    }

    public List<Videojuego> buscarVideojuegos(String query, String genero) {
        return videojuegoDAO.search(query, genero);
    }

    public Optional<Videojuego> getDetalleVideojuego(int videojuegoId) {
        return videojuegoDAO.findById(videojuegoId);
    }

    /**
     * Procesa la compra definitiva de un videojuego (CU-06, RF-06, RN-05, RN-06).
     */
    public OperationResult<Transaccion> comprarVideojuego(int clienteId, int videojuegoId, boolean canjearPuntos) {
        // 1. Validar cliente existente
        Optional<Cliente> clienteOpt = clienteDAO.findById(clienteId);
        if (clienteOpt.isEmpty()) {
            return OperationResult.error("El cliente especificado no existe.");
        }
        Cliente cliente = clienteOpt.get();

        // 2. Validar videojuego existente y activo
        Optional<Videojuego> juegoOpt = videojuegoDAO.findById(videojuegoId);
        if (juegoOpt.isEmpty() || !juegoOpt.get().isActivo()) {
            return OperationResult.error("El videojuego no está disponible en catálogo.");
        }
        Videojuego juego = juegoOpt.get();

        // 3. Regla RN-06: No duplicidad en biblioteca
        if (alquilerDetalleDAO.tieneLicenciaActiva(clienteId, videojuegoId)) {
            return OperationResult.error("Ya dispones de una licencia activa para este videojuego en tu biblioteca (RN-06).");
        }

        Connection conn = null;
        try {
            conn = DatabaseConnection.getConnection();
            conn.setAutoCommit(false); // Inicio transacción ACID (RNF-03, CL-05)

            // 4. Regla CL-01: Comprobar existencia de clave disponible
            Optional<ClaveDigital> claveOpt = claveDigitalDAO.findPrimeraDisponible(videojuegoId, conn);
            if (claveOpt.isEmpty()) {
                conn.rollback();
                return OperationResult.error("No hay claves disponibles para este título. Puedes unirte a la lista de espera (CL-01).");
            }
            ClaveDigital clave = claveOpt.get();

            // 5. Cómputo de importe y puntos (RN-05)
            BigDecimal subtotal = juego.getPrecioVenta();
            BigDecimal total = subtotal;
            int puntosUsados = 0;

            if (canjearPuntos && cliente.getPuntosFidelidad() >= PUNTOS_REQUERIDOS_CANJE) {
                total = subtotal.subtract(DESCUENTO_PUNTOS);
                if (total.compareTo(BigDecimal.ZERO) < 0) {
                    total = BigDecimal.ZERO;
                }
                puntosUsados = PUNTOS_REQUERIDOS_CANJE;
            }

            int puntosGanados = total.intValue(); // 1 punto por cada euro gastado
            int saldoPuntosFinal = cliente.getPuntosFidelidad() - puntosUsados + puntosGanados;

            // 6. Asignar clave digital permanente
            claveDigitalDAO.updateEstado(clave.getId(), EstadoClave.ASIGNADA, conn);

            // 7. Registrar Transacción
            Transaccion trans = new Transaccion(0, clienteId, null, LocalDateTime.now(), TipoTransaccion.VENTA, total);
            LineaTransaccion linea = new LineaTransaccion(0, 0, videojuegoId, 1, subtotal);
            trans.agregarLinea(linea);

            int transId = transaccionDAO.save(trans, conn);
            if (transId <= 0) {
                conn.rollback();
                return OperationResult.error("Error al registrar la transacción de compra.");
            }

            // 8. Actualizar saldo de puntos de fidelidad del cliente
            clienteDAO.updatePuntos(clienteId, saldoPuntosFinal, conn);

            conn.commit(); // Confirmación atómica
            trans.setId(transId);
            cliente.setPuntosFidelidad(saldoPuntosFinal);

            return OperationResult.ok("¡Compra realizada con éxito! Clave asignada: " + clave.getCodigoActivacion(), trans);

        } catch (Exception e) {
            if (conn != null) {
                try { conn.rollback(); } catch (SQLException ignored) {}
            }
            return OperationResult.error("Error inesperado al procesar la compra: " + e.getMessage());
        } finally {
            if (conn != null) {
                try { conn.setAutoCommit(true); conn.close(); } catch (SQLException ignored) {}
            }
        }
    }

    /**
     * Procesa la contratación de un alquiler temporal por semanas (CU-03, RF-07, RN-01, RN-02, RN-03, RN-05, RN-06).
     */
    public OperationResult<Transaccion> alquilarVideojuego(int clienteId, int videojuegoId, int semanas, boolean canjearPuntos) {
        if (semanas <= 0) {
            return OperationResult.error("Debes contratar al menos 1 semana de alquiler.");
        }

        // 1. Validar cliente existente
        Optional<Cliente> clienteOpt = clienteDAO.findById(clienteId);
        if (clienteOpt.isEmpty()) {
            return OperationResult.error("El cliente especificado no existe.");
        }
        Cliente cliente = clienteOpt.get();

        // 2. Regla RN-03: Validación de sanciones por impagos previos
        if (!cliente.puedeAlquilar()) {
            return OperationResult.error("Tu cuenta está temporalmente sancionada por impagos prolongados de alquiler (RN-03).");
        }

        // 3. Regla RN-01: Límite de 2 alquileres simultáneos
        if (alquilerDetalleDAO.countAlquileresActivosCliente(clienteId) >= 2) {
            return OperationResult.error("No puedes mantener más de 2 alquileres temporales activos simultáneos (RN-01).");
        }

        // 4. Regla RN-06: No duplicidad en biblioteca
        if (alquilerDetalleDAO.tieneLicenciaActiva(clienteId, videojuegoId)) {
            return OperationResult.error("Ya tienes una licencia activa para este videojuego en tu biblioteca (RN-06).");
        }

        // 5. Validar videojuego existente
        Optional<Videojuego> juegoOpt = videojuegoDAO.findById(videojuegoId);
        if (juegoOpt.isEmpty() || !juegoOpt.get().isActivo()) {
            return OperationResult.error("El videojuego no está disponible en catálogo.");
        }
        Videojuego juego = juegoOpt.get();

        Connection conn = null;
        try {
            conn = DatabaseConnection.getConnection();
            conn.setAutoCommit(false); // Transacción atómica

            // 6. Regla CL-01: Verificar clave disponible
            Optional<ClaveDigital> claveOpt = claveDigitalDAO.findPrimeraDisponible(videojuegoId, conn);
            if (claveOpt.isEmpty()) {
                conn.rollback();
                return OperationResult.error("Sin claves disponibles en este momento. Puedes solicitar una reserva en lista de espera (CL-01).");
            }
            ClaveDigital clave = claveOpt.get();

            // 7. Cómputo de fecha límite (RN-02: semanas exactas de 7 días) y precio
            LocalDateTime fechaLimite = LocalDateTime.now().plusDays(semanas * 7L);
            BigDecimal subtotal = juego.getPrecioAlquilerSemana().multiply(BigDecimal.valueOf(semanas));
            BigDecimal total = subtotal;
            int puntosUsados = 0;

            if (canjearPuntos && cliente.getPuntosFidelidad() >= PUNTOS_REQUERIDOS_CANJE) {
                total = subtotal.subtract(DESCUENTO_PUNTOS);
                if (total.compareTo(BigDecimal.ZERO) < 0) {
                    total = BigDecimal.ZERO;
                }
                puntosUsados = PUNTOS_REQUERIDOS_CANJE;
            }

            int puntosGanados = total.intValue();
            int saldoPuntosFinal = cliente.getPuntosFidelidad() - puntosUsados + puntosGanados;

            // 8. Actualizar estado de clave a EN_ALQUILER
            claveDigitalDAO.updateEstado(clave.getId(), EstadoClave.EN_ALQUILER, conn);

            // 9. Registrar transacción de alquiler
            Transaccion trans = new Transaccion(0, clienteId, null, LocalDateTime.now(), TipoTransaccion.ALQUILER, total);
            LineaTransaccion linea = new LineaTransaccion(0, 0, videojuegoId, 1, subtotal);
            trans.agregarLinea(linea);

            int transId = transaccionDAO.save(trans, conn);
            if (transId <= 0) {
                conn.rollback();
                return OperationResult.error("Error al registrar la transacción de alquiler.");
            }

            // 10. Registrar registro satélite AlquilerDetalle (1:1)
            AlquilerDetalle detalle = new AlquilerDetalle(0, transId, clave.getId(), fechaLimite, BigDecimal.ZERO, EstadoLicencia.ACTIVO);
            int detalleId = alquilerDetalleDAO.save(detalle, conn);
            if (detalleId <= 0) {
                conn.rollback();
                return OperationResult.error("Error al registrar el detalle de vigencia del alquiler.");
            }

            // 11. Actualizar puntos del cliente
            clienteDAO.updatePuntos(clienteId, saldoPuntosFinal, conn);

            conn.commit();
            trans.setId(transId);
            detalle.setId(detalleId);
            trans.setAlquilerDetalle(detalle);

            return OperationResult.ok("Alquiler contratado con éxito hasta el " + fechaLimite.toLocalDate() + ". Clave: " + clave.getCodigoActivacion(), trans);

        } catch (Exception e) {
            if (conn != null) {
                try { conn.rollback(); } catch (SQLException ignored) {}
            }
            return OperationResult.error("Error al procesar el alquiler: " + e.getMessage());
        } finally {
            if (conn != null) {
                try { conn.setAutoCommit(true); conn.close(); } catch (SQLException ignored) {}
            }
        }
    }

    /**
     * Inscribe al cliente en la cola de reservas FIFO para un título agotado (CU-05, RF-09).
     */
    public OperationResult<Reserva> reservarVideojuego(int clienteId, int videojuegoId) {
        if (reservaDAO.tieneReservaPendiente(clienteId, videojuegoId)) {
            return OperationResult.error("Ya tienes una reserva pendiente en cola para este videojuego.");
        }

        if (alquilerDetalleDAO.tieneLicenciaActiva(clienteId, videojuegoId)) {
            return OperationResult.error("Ya posees una licencia activa de este título; no es necesario reservarlo.");
        }

        // Si existen claves libres, no se debe poner en lista de espera
        int disponibles = videojuegoDAO.countClavesDisponibles(videojuegoId);
        if (disponibles > 0) {
            return OperationResult.error("Hay claves disponibles en la tienda. Puedes comprar o alquilar directamente.");
        }

        Reserva reserva = new Reserva(0, clienteId, videojuegoId, LocalDateTime.now(), EstadoReserva.PENDIENTE);
        int id = reservaDAO.save(reserva);
        if (id > 0) {
            reserva.setId(id);
            return OperationResult.ok("Te has inscrito con éxito en la lista de espera (orden FIFO). Te avisaremos en cuanto haya stock.", reserva);
        }

        return OperationResult.error("Error al registrar la solicitud de reserva.");
    }
}
