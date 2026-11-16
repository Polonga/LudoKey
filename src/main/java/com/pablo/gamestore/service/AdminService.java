package com.pablo.gamestore.service;

import com.pablo.gamestore.dao.*;
import com.pablo.gamestore.model.*;
import com.pablo.gamestore.util.DatabaseConnection;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Servicio exclusivo para herramientas de Administración (CU-02, RF-01, RF-02, RN-04).
 */
public class AdminService {

    private final VideojuegoDAO videojuegoDAO;
    private final ClaveDigitalDAO claveDigitalDAO;
    private final ReservaDAO reservaDAO;
    private final ClienteDAO clienteDAO;

    public AdminService() {
        this(new VideojuegoDAOImpl(), new ClaveDigitalDAOImpl(), new ReservaDAOImpl(), new ClienteDAOImpl());
    }

    public AdminService(VideojuegoDAO videojuegoDAO, ClaveDigitalDAO claveDigitalDAO, ReservaDAO reservaDAO, ClienteDAO clienteDAO) {
        this.videojuegoDAO = videojuegoDAO;
        this.claveDigitalDAO = claveDigitalDAO;
        this.reservaDAO = reservaDAO;
        this.clienteDAO = clienteDAO;
    }

    /**
     * Da de alta un nuevo videojuego en el catálogo.
     */
    public OperationResult<Videojuego> crearVideojuego(Videojuego v) {
        if (v.getTitulo() == null || v.getTitulo().trim().isEmpty()) {
            return OperationResult.error("El título del videojuego es obligatorio.");
        }
        if (v.getGenero() == null || v.getGenero().trim().isEmpty()) {
            return OperationResult.error("El género es obligatorio.");
        }
        if (v.getPrecioVenta() == null || v.getPrecioVenta().compareTo(BigDecimal.ZERO) <= 0) {
            return OperationResult.error("El precio de venta debe ser superior a 0 €.");
        }
        if (v.getPrecioAlquilerSemana() == null || v.getPrecioAlquilerSemana().compareTo(BigDecimal.ZERO) <= 0) {
            return OperationResult.error("La tarifa de alquiler semanal debe ser superior a 0 €.");
        }

        int id = videojuegoDAO.save(v);
        if (id > 0) {
            v.setId(id);
            return OperationResult.ok("Videojuego añadido correctamente al catálogo.", v);
        }
        return OperationResult.error("Error al registrar el videojuego en base de datos.");
    }

    /**
     * Modifica los datos de un videojuego existente.
     */
    public OperationResult<Videojuego> actualizarVideojuego(Videojuego v) {
        boolean ok = videojuegoDAO.update(v);
        if (ok) {
            return OperationResult.ok("Ficha técnica actualizada correctamente.", v);
        }
        return OperationResult.error("No se pudo actualizar el videojuego.");
    }

    /**
     * Baja lógica de un título en catálogo.
     */
    public OperationResult<Void> darDeBajaVideojuego(int id) {
        boolean ok = videojuegoDAO.deleteLogico(id);
        if (ok) {
            return OperationResult.ok("Videojuego dado de baja del catálogo.");
        }
        return OperationResult.error("No se pudo dar de baja el título.");
    }

    /**
     * Inyecta un lote de claves de activación y prioriza su asignación a reservas FIFO (CU-02, RN-04).
     */
    public OperationResult<Integer> cargarLoteClaves(int videojuegoId, List<String> codigos) {
        if (codigos == null || codigos.isEmpty()) {
            return OperationResult.error("Debes proporcionar al menos una clave digital.");
        }

        int insertadas = claveDigitalDAO.saveBatch(videojuegoId, codigos);
        if (insertadas > 0) {
            // Verificar cola de reservas FIFO (RN-04)
            Connection conn = null;
            try {
                conn = DatabaseConnection.getConnection();
                List<Reserva> reservas = reservaDAO.findPendientesByVideojuego(videojuegoId);
                for (Reserva r : reservas) {
                    // Notificar o marcar resolución de lista de espera
                    reservaDAO.actualizarEstado(r.getId(), EstadoReserva.COMPLETADA, conn);
                }
            } catch (SQLException ignored) {
            } finally {
                if (conn != null) {
                    try { conn.close(); } catch (SQLException ignored) {}
                }
            }
            return OperationResult.ok("Se han inyectado " + insertadas + " claves digitales al inventario.", insertadas);
        }
        return OperationResult.error("No se pudieron registrar las claves en el almacén.");
    }

    /**
     * Métricas globales de la plataforma.
     */
    public Map<String, Object> getMetricasGlobales() {
        Map<String, Object> metricas = new HashMap<>();
        List<Videojuego> juegos = videojuegoDAO.findAll(false);
        metricas.put("totalJuegos", juegos.size());
        metricas.put("totalClientes", clienteDAO.findAll().size());
        return metricas;
    }
}
