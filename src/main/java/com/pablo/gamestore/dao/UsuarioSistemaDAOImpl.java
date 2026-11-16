package com.pablo.gamestore.dao;

import com.pablo.gamestore.model.UsuarioSistema;
import com.pablo.gamestore.util.DatabaseConnection;

import java.sql.*;
import java.util.Optional;

public class UsuarioSistemaDAOImpl implements UsuarioSistemaDAO {

    @Override
    public Optional<UsuarioSistema> findById(int id) {
        String sql = "SELECT * FROM usuarios_sistema WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("[UsuarioSistemaDAOImpl] Error en findById: " + e.getMessage());
        }
        return Optional.empty();
    }

    @Override
    public Optional<UsuarioSistema> findByUsername(String username) {
        String sql = "SELECT * FROM usuarios_sistema WHERE LOWER(username) = LOWER(?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("[UsuarioSistemaDAOImpl] Error en findByUsername: " + e.getMessage());
        }
        return Optional.empty();
    }

    @Override
    public int save(UsuarioSistema u) {
        String sql = "INSERT INTO usuarios_sistema (username, password_hash, rol) VALUES (?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, u.getUsername());
            ps.setString(2, u.getPasswordHash());
            ps.setString(3, u.getRol());

            int affected = ps.executeUpdate();
            if (affected > 0) {
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) {
                        int id = rs.getInt(1);
                        u.setId(id);
                        return id;
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("[UsuarioSistemaDAOImpl] Error en save: " + e.getMessage());
        }
        return -1;
    }

    private UsuarioSistema mapRow(ResultSet rs) throws SQLException {
        return new UsuarioSistema(
                rs.getInt("id"),
                rs.getString("username"),
                rs.getString("password_hash"),
                rs.getString("rol")
        );
    }
}
