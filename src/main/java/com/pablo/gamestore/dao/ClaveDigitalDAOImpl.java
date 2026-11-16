package com.pablo.gamestore.dao;

import com.pablo.gamestore.model.ClaveDigital;
import com.pablo.gamestore.model.EstadoClave;
import com.pablo.gamestore.util.DatabaseConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ClaveDigitalDAOImpl implements ClaveDigitalDAO {

    @Override
    public Optional<ClaveDigital> findById(int id) {
        String sql = "SELECT c.*, v.titulo as titulo_videojuego FROM claves_digitales c " +
                     "JOIN videojuegos v ON c.videojuego_id = v.id WHERE c.id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("[ClaveDigitalDAOImpl] Error en findById: " + e.getMessage());
        }
        return Optional.empty();
    }

    @Override
    public Optional<ClaveDigital> findPrimeraDisponible(int videojuegoId, Connection externalConn) {
        String sql = "SELECT c.*, v.titulo as titulo_videojuego FROM claves_digitales c " +
                     "JOIN videojuegos v ON c.videojuego_id = v.id " +
                     "WHERE c.videojuego_id = ? AND c.estado = 'DISPONIBLE' ORDER BY c.id ASC LIMIT 1";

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
            System.err.println("[ClaveDigitalDAOImpl] Error en findPrimeraDisponible: " + e.getMessage());
        } finally {
            if (closeConn && conn != null) {
                try { conn.close(); } catch (SQLException ignored) {}
            }
        }
        return Optional.empty();
    }

    @Override
    public List<ClaveDigital> findByVideojuego(int videojuegoId) {
        List<ClaveDigital> lista = new ArrayList<>();
        String sql = "SELECT c.*, v.titulo as titulo_videojuego FROM claves_digitales c " +
                     "JOIN videojuegos v ON c.videojuego_id = v.id WHERE c.videojuego_id = ? ORDER BY c.id DESC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, videojuegoId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("[ClaveDigitalDAOImpl] Error en findByVideojuego: " + e.getMessage());
        }
        return lista;
    }

    @Override
    public int saveBatch(int videojuegoId, List<String> codigos) {
        String sql = "INSERT INTO claves_digitales (videojuego_id, codigo_activacion, estado) VALUES (?, ?, 'DISPONIBLE')";
        int count = 0;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            conn.setAutoCommit(false);
            for (String codigo : codigos) {
                if (codigo != null && !codigo.trim().isEmpty()) {
                    ps.setInt(1, videojuegoId);
                    ps.setString(2, codigo.trim().toUpperCase());
                    ps.addBatch();
                }
            }
            int[] results = ps.executeBatch();
            conn.commit();
            for (int r : results) {
                if (r >= 0 || r == Statement.SUCCESS_NO_INFO) count++;
            }
        } catch (SQLException e) {
            System.err.println("[ClaveDigitalDAOImpl] Error en saveBatch: " + e.getMessage());
        }
        return count;
    }

    @Override
    public boolean updateEstado(int claveId, EstadoClave nuevoEstado, Connection externalConn) {
        String sql = "UPDATE claves_digitales SET estado = ? WHERE id = ?";
        boolean closeConn = false;
        Connection conn = externalConn;
        try {
            if (conn == null || conn.isClosed()) {
                conn = DatabaseConnection.getConnection();
                closeConn = true;
            }
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, nuevoEstado.name());
                ps.setInt(2, claveId);
                return ps.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            System.err.println("[ClaveDigitalDAOImpl] Error en updateEstado: " + e.getMessage());
        } finally {
            if (closeConn && conn != null) {
                try { conn.close(); } catch (SQLException ignored) {}
            }
        }
        return false;
    }

    private ClaveDigital mapRow(ResultSet rs) throws SQLException {
        ClaveDigital c = new ClaveDigital(
                rs.getInt("id"),
                rs.getInt("videojuego_id"),
                rs.getString("codigo_activacion"),
                EstadoClave.valueOf(rs.getString("estado"))
        );
        try {
            c.setTituloVideojuego(rs.getString("titulo_videojuego"));
        } catch (SQLException ignored) {}
        return c;
    }
}
