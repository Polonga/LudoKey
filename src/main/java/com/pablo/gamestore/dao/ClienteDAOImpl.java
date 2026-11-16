package com.pablo.gamestore.dao;

import com.pablo.gamestore.model.Cliente;
import com.pablo.gamestore.util.DatabaseConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ClienteDAOImpl implements ClienteDAO {

    @Override
    public Optional<Cliente> findById(int id) {
        String sql = "SELECT * FROM clientes WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("[ClienteDAOImpl] Error en findById: " + e.getMessage());
        }
        return Optional.empty();
    }

    @Override
    public Optional<Cliente> findByUsername(String username) {
        String sql = "SELECT * FROM clientes WHERE LOWER(username) = LOWER(?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("[ClienteDAOImpl] Error en findByUsername: " + e.getMessage());
        }
        return Optional.empty();
    }

    @Override
    public Optional<Cliente> findByEmail(String email) {
        String sql = "SELECT * FROM clientes WHERE LOWER(email) = LOWER(?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("[ClienteDAOImpl] Error en findByEmail: " + e.getMessage());
        }
        return Optional.empty();
    }

    @Override
    public List<Cliente> findAll() {
        List<Cliente> lista = new ArrayList<>();
        String sql = "SELECT * FROM clientes ORDER BY username ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                lista.add(mapRow(rs));
            }
        } catch (SQLException e) {
            System.err.println("[ClienteDAOImpl] Error en findAll: " + e.getMessage());
        }
        return lista;
    }

    @Override
    public int save(Cliente c) {
        String sql = "INSERT INTO clientes (username, password_hash, email, telefono, puntos_fidelidad, sancionado) " +
                     "VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, c.getUsername());
            ps.setString(2, c.getPasswordHash());
            ps.setString(3, c.getEmail());
            ps.setString(4, c.getTelefono());
            ps.setInt(5, c.getPuntosFidelidad());
            ps.setBoolean(6, c.isSancionado());

            int affected = ps.executeUpdate();
            if (affected > 0) {
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) {
                        int id = rs.getInt(1);
                        c.setId(id);
                        return id;
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("[ClienteDAOImpl] Error en save: " + e.getMessage());
        }
        return -1;
    }

    @Override
    public boolean update(Cliente c) {
        String sql = "UPDATE clientes SET email = ?, telefono = ?, puntos_fidelidad = ?, sancionado = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, c.getEmail());
            ps.setString(2, c.getTelefono());
            ps.setInt(3, c.getPuntosFidelidad());
            ps.setBoolean(4, c.isSancionado());
            ps.setInt(5, c.getId());

            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("[ClienteDAOImpl] Error en update: " + e.getMessage());
        }
        return false;
    }

    @Override
    public boolean updatePuntos(int clienteId, int nuevosPuntos, Connection externalConn) {
        String sql = "UPDATE clientes SET puntos_fidelidad = ? WHERE id = ?";
        boolean closeConn = false;
        Connection conn = externalConn;
        try {
            if (conn == null || conn.isClosed()) {
                conn = DatabaseConnection.getConnection();
                closeConn = true;
            }
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setInt(1, nuevosPuntos);
                ps.setInt(2, clienteId);
                return ps.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            System.err.println("[ClienteDAOImpl] Error en updatePuntos: " + e.getMessage());
        } finally {
            if (closeConn && conn != null) {
                try { conn.close(); } catch (SQLException ignored) {}
            }
        }
        return false;
    }

    @Override
    public boolean setSancionado(int clienteId, boolean sancionado, Connection externalConn) {
        String sql = "UPDATE clientes SET sancionado = ? WHERE id = ?";
        boolean closeConn = false;
        Connection conn = externalConn;
        try {
            if (conn == null || conn.isClosed()) {
                conn = DatabaseConnection.getConnection();
                closeConn = true;
            }
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setBoolean(1, sancionado);
                ps.setInt(2, clienteId);
                return ps.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            System.err.println("[ClienteDAOImpl] Error en setSancionado: " + e.getMessage());
        } finally {
            if (closeConn && conn != null) {
                try { conn.close(); } catch (SQLException ignored) {}
            }
        }
        return false;
    }

    private Cliente mapRow(ResultSet rs) throws SQLException {
        return new Cliente(
                rs.getInt("id"),
                rs.getString("username"),
                rs.getString("password_hash"),
                rs.getString("email"),
                rs.getString("telefono"),
                rs.getInt("puntos_fidelidad"),
                rs.getBoolean("sancionado")
        );
    }
}
