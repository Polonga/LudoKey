package com.pablo.gamestore.dao;

import com.pablo.gamestore.model.EstadoReserva;
import com.pablo.gamestore.model.Reserva;
import com.pablo.gamestore.util.DatabaseConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ReservaDAOImpl implements ReservaDAO {

    @Override
    public int save(Reserva r) {
        String sql = "INSERT INTO reservas (cliente_id, videojuego_id, fecha_reserva, estado_reserva) " +
                     "VALUES (?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, r.getClienteId());
            ps.setInt(2, r.getVideojuegoId());
            ps.setTimestamp(3, Timestamp.valueOf(r.getFechaReserva()));
            ps.setString(4, r.getEstadoReserva().name());

            int affected = ps.executeUpdate();
            if (affected > 0) {
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) {
                        int id = rs.getInt(1);
                        r.setId(id);
                        return id;
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("[ReservaDAOImpl] Error en save: " + e.getMessage());
        }
        return -1;
    }

    @Override
    public Optional<Reserva> findPrimeraPendienteFIFO(int videojuegoId, Connection externalConn) {
        // Orden estricto FIFO (fecha_reserva ASC, id ASC)
        String sql = "SELECT r.*, c.username as username_cliente, v.titulo as titulo_videojuego " +
                     "FROM reservas r " +
                     "JOIN clientes c ON r.cliente_id = c.id " +
                     "JOIN videojuegos v ON r.videojuego_id = v.id " +
                     "WHERE r.videojuego_id = ? AND r.estado_reserva = 'PENDIENTE' " +
                     "ORDER BY r.fecha_reserva ASC, r.id ASC LIMIT 1";

        boolean closeConn = false;
        Connection conn = externalConn;
        try {
            if (conn == null || conn.isClosed()) {
                conn = DatabaseConnection.getConnection();
                closeConn = true;
            }
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, videojuegoId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return Optional.of(mapRow(rs));
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("[ReservaDAOImpl] Error en findPrimeraPendienteFIFO: " + e.getMessage());
        } finally {
            if (closeConn && conn != null) {
                try { conn.close(); } catch (SQLException ignored) {}
            }
        }
        return Optional.empty();
    }

    @Override
    public boolean actualizarEstado(int reservaId, EstadoReserva nuevoEstado, Connection externalConn) {
        String sql = "UPDATE reservas SET estado_reserva = ? WHERE id = ?";
        boolean closeConn = false;
        Connection conn = externalConn;
        try {
            if (conn == null || conn.isClosed()) {
                conn = DatabaseConnection.getConnection();
                closeConn = true;
            }
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, nuevoEstado.name());
                ps.setInt(2, reservaId);
                return ps.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            System.err.println("[ReservaDAOImpl] Error en actualizarEstado: " + e.getMessage());
        } finally {
            if (closeConn && conn != null) {
                try { conn.close(); } catch (SQLException ignored) {}
            }
        }
        return false;
    }

    @Override
    public List<Reserva> findPendientesByVideojuego(int videojuegoId) {
        List<Reserva> lista = new ArrayList<>();
        String sql = "SELECT r.*, c.username as username_cliente, v.titulo as titulo_videojuego " +
                     "FROM reservas r " +
                     "JOIN clientes c ON r.cliente_id = c.id " +
                     "JOIN videojuegos v ON r.videojuego_id = v.id " +
                     "WHERE r.videojuego_id = ? AND r.estado_reserva = 'PENDIENTE' " +
                     "ORDER BY r.fecha_reserva ASC, r.id ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, videojuegoId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("[ReservaDAOImpl] Error en findPendientesByVideojuego: " + e.getMessage());
        }
        return lista;
    }

    @Override
    public List<Reserva> findByCliente(int clienteId) {
        List<Reserva> lista = new ArrayList<>();
        String sql = "SELECT r.*, c.username as username_cliente, v.titulo as titulo_videojuego " +
                     "FROM reservas r " +
                     "JOIN clientes c ON r.cliente_id = c.id " +
                     "JOIN videojuegos v ON r.videojuego_id = v.id " +
                     "WHERE r.cliente_id = ? " +
                     "ORDER BY r.fecha_reserva DESC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, clienteId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("[ReservaDAOImpl] Error en findByCliente: " + e.getMessage());
        }
        return lista;
    }

    @Override
    public boolean tieneReservaPendiente(int clienteId, int videojuegoId) {
        String sql = "SELECT COUNT(*) FROM reservas WHERE cliente_id = ? AND videojuego_id = ? AND estado_reserva = 'PENDIENTE'";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, clienteId);
            ps.setInt(2, videojuegoId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1) > 0;
                }
            }
        } catch (SQLException e) {
            System.err.println("[ReservaDAOImpl] Error en tieneReservaPendiente: " + e.getMessage());
        }
        return false;
    }

    private Reserva mapRow(ResultSet rs) throws SQLException {
        Reserva r = new Reserva(
                rs.getInt("id"),
                rs.getInt("cliente_id"),
                rs.getInt("videojuego_id"),
                rs.getTimestamp("fecha_reserva").toLocalDateTime(),
                EstadoReserva.valueOf(rs.getString("estado_reserva"))
        );
        try {
            r.setUsernameCliente(rs.getString("username_cliente"));
            r.setTituloVideojuego(rs.getString("titulo_videojuego"));
        } catch (SQLException ignored) {}
        return r;
    }
}
