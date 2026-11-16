package com.pablo.gamestore.dao;

import com.pablo.gamestore.model.Videojuego;
import com.pablo.gamestore.util.DatabaseConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class VideojuegoDAOImpl implements VideojuegoDAO {

    @Override
    public Optional<Videojuego> findById(int id) {
        String sql = "SELECT * FROM videojuegos WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Videojuego v = mapRow(rs);
                    v.setClavesDisponibles(countClavesDisponibles(id));
                    return Optional.of(v);
                }
            }
        } catch (SQLException e) {
            System.err.println("[VideojuegoDAOImpl] Error en findById: " + e.getMessage());
        }
        return Optional.empty();
    }

    @Override
    public List<Videojuego> findAll(boolean soloActivos) {
        List<Videojuego> lista = new ArrayList<>();
        String sql = soloActivos ? "SELECT * FROM videojuegos WHERE activo = TRUE ORDER BY titulo ASC"
                                 : "SELECT * FROM videojuegos ORDER BY titulo ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                Videojuego v = mapRow(rs);
                v.setClavesDisponibles(countClavesDisponibles(v.getId()));
                lista.add(v);
            }
        } catch (SQLException e) {
            System.err.println("[VideojuegoDAOImpl] Error en findAll: " + e.getMessage());
        }
        return lista;
    }

    @Override
    public List<Videojuego> search(String query, String genero) {
        List<Videojuego> lista = new ArrayList<>();
        StringBuilder sql = new StringBuilder("SELECT * FROM videojuegos WHERE activo = TRUE");
        List<Object> params = new ArrayList<>();

        if (query != null && !query.trim().isEmpty()) {
            sql.append(" AND (LOWER(titulo) LIKE ? OR LOWER(sinopsis) LIKE ?)");
            String q = "%" + query.toLowerCase().trim() + "%";
            params.add(q);
            params.add(q);
        }

        if (genero != null && !genero.trim().isEmpty() && !genero.equalsIgnoreCase("TODOS")) {
            sql.append(" AND LOWER(genero) LIKE ?");
            params.add("%" + genero.toLowerCase().trim() + "%");
        }

        sql.append(" ORDER BY titulo ASC");

        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Videojuego v = mapRow(rs);
                    v.setClavesDisponibles(countClavesDisponibles(v.getId()));
                    lista.add(v);
                }
            }
        } catch (SQLException e) {
            System.err.println("[VideojuegoDAOImpl] Error en search: " + e.getMessage());
        }
        return lista;
    }

    @Override
    public int save(Videojuego v) {
        String sql = "INSERT INTO videojuegos (titulo, genero, pegi, sinopsis, precio_venta, precio_alquiler_semana, activo) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, v.getTitulo());
            ps.setString(2, v.getGenero());
            ps.setInt(3, v.getPegi());
            ps.setString(4, v.getSinopsis());
            ps.setBigDecimal(5, v.getPrecioVenta());
            ps.setBigDecimal(6, v.getPrecioAlquilerSemana());
            ps.setBoolean(7, v.isActivo());

            int affected = ps.executeUpdate();
            if (affected > 0) {
                try (ResultSet rs = ps.getGeneratedKeys()) {
                    if (rs.next()) {
                        int id = rs.getInt(1);
                        v.setId(id);
                        return id;
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("[VideojuegoDAOImpl] Error en save: " + e.getMessage());
        }
        return -1;
    }

    @Override
    public boolean update(Videojuego v) {
        String sql = "UPDATE videojuegos SET titulo = ?, genero = ?, pegi = ?, sinopsis = ?, " +
                     "precio_venta = ?, precio_alquiler_semana = ?, activo = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, v.getTitulo());
            ps.setString(2, v.getGenero());
            ps.setInt(3, v.getPegi());
            ps.setString(4, v.getSinopsis());
            ps.setBigDecimal(5, v.getPrecioVenta());
            ps.setBigDecimal(6, v.getPrecioAlquilerSemana());
            ps.setBoolean(7, v.isActivo());
            ps.setInt(8, v.getId());

            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("[VideojuegoDAOImpl] Error en update: " + e.getMessage());
        }
        return false;
    }

    @Override
    public boolean deleteLogico(int id) {
        String sql = "UPDATE videojuegos SET activo = FALSE WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            System.err.println("[VideojuegoDAOImpl] Error en deleteLogico: " + e.getMessage());
        }
        return false;
    }

    @Override
    public int countClavesDisponibles(int videojuegoId) {
        String sql = "SELECT COUNT(*) FROM claves_digitales WHERE videojuego_id = ? AND estado = 'DISPONIBLE'";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, videojuegoId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        } catch (SQLException e) {
            System.err.println("[VideojuegoDAOImpl] Error en countClavesDisponibles: " + e.getMessage());
        }
        return 0;
    }

    private Videojuego mapRow(ResultSet rs) throws SQLException {
        return new Videojuego(
                rs.getInt("id"),
                rs.getString("titulo"),
                rs.getString("genero"),
                rs.getInt("pegi"),
                rs.getString("sinopsis"),
                rs.getBigDecimal("precio_venta"),
                rs.getBigDecimal("precio_alquiler_semana"),
                rs.getBoolean("activo")
        );
    }
}
