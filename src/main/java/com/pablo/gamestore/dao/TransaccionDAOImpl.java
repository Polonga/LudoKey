package com.pablo.gamestore.dao;

import com.pablo.gamestore.model.LineaTransaccion;
import com.pablo.gamestore.model.TipoTransaccion;
import com.pablo.gamestore.model.Transaccion;
import com.pablo.gamestore.util.DatabaseConnection;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class TransaccionDAOImpl implements TransaccionDAO {

    @Override
    public int save(Transaccion t, Connection externalConn) {
        String sqlTrans = "INSERT INTO transacciones (cliente_id, usuario_sistema_id, fecha_hora, tipo, total) " +
                          "VALUES (?, ?, ?, ?, ?)";
        String sqlLinea = "INSERT INTO lineas_transaccion (transaccion_id, videojuego_id, cantidad, precio_unitario) " +
                          "VALUES (?, ?, ?, ?)";

        boolean closeConn = false;
        Connection conn = externalConn;
        try {
            if (conn == null || conn.isClosed()) {
                conn = DatabaseConnection.getConnection();
                conn.setAutoCommit(false);
                closeConn = true;
            }

            try (PreparedStatement ps = conn.prepareStatement(sqlTrans, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, t.getClienteId());
                if (t.getUsuarioSistemaId() != null) {
                    ps.setInt(2, t.getUsuarioSistemaId());
                } else {
                    ps.setNull(2, Types.INTEGER);
                }
                ps.setTimestamp(3, Timestamp.valueOf(t.getFechaHora()));
                ps.setString(4, t.getTipo().name());
                ps.setBigDecimal(5, t.getTotal());

                int affected = ps.executeUpdate();
                if (affected > 0) {
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        if (rs.next()) {
                            int id = rs.getInt(1);
                            t.setId(id);

                            // Insertar líneas de transacción
                            try (PreparedStatement psL = conn.prepareStatement(sqlLinea)) {
                                for (LineaTransaccion l : t.getLineas()) {
                                    psL.setInt(1, id);
                                    psL.setInt(2, l.getVideojuegoId());
                                    psL.setInt(3, l.getCantidad());
                                    psL.setBigDecimal(4, l.getPrecioUnitario());
                                    psL.addBatch();
                                }
                                psL.executeBatch();
                            }

                            if (closeConn) {
                                conn.commit();
                            }
                            return id;
                        }
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("[TransaccionDAOImpl] Error en save: " + e.getMessage());
            if (closeConn && conn != null) {
                try { conn.rollback(); } catch (SQLException ignored) {}
            }
        } finally {
            if (closeConn && conn != null) {
                try { conn.setAutoCommit(true); conn.close(); } catch (SQLException ignored) {}
            }
        }
        return -1;
    }

    @Override
    public Optional<Transaccion> findById(int id) {
        String sql = "SELECT * FROM transacciones WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    Transaccion t = mapRow(rs);
                    t.setLineas(findLineasByTransaccion(t.getId(), conn));
                    return Optional.of(t);
                }
            }
        } catch (SQLException e) {
            System.err.println("[TransaccionDAOImpl] Error en findById: " + e.getMessage());
        }
        return Optional.empty();
    }

    @Override
    public List<Transaccion> findByCliente(int clienteId) {
        List<Transaccion> lista = new ArrayList<>();
        String sql = "SELECT * FROM transacciones WHERE cliente_id = ? ORDER BY fecha_hora DESC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, clienteId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Transaccion t = mapRow(rs);
                    t.setLineas(findLineasByTransaccion(t.getId(), conn));
                    lista.add(t);
                }
            }
        } catch (SQLException e) {
            System.err.println("[TransaccionDAOImpl] Error en findByCliente: " + e.getMessage());
        }
        return lista;
    }

    private List<LineaTransaccion> findLineasByTransaccion(int transaccionId, Connection conn) throws SQLException {
        List<LineaTransaccion> lineas = new ArrayList<>();
        String sql = "SELECT l.*, v.titulo as titulo_videojuego FROM lineas_transaccion l " +
                     "JOIN videojuegos v ON l.videojuego_id = v.id WHERE l.transaccion_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, transaccionId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    LineaTransaccion l = new LineaTransaccion(
                            rs.getInt("id"),
                            rs.getInt("transaccion_id"),
                            rs.getInt("videojuego_id"),
                            rs.getInt("cantidad"),
                            rs.getBigDecimal("precio_unitario")
                    );
                    l.setTituloVideojuego(rs.getString("titulo_videojuego"));
                    lineas.add(l);
                }
            }
        }
        return lineas;
    }

    private Transaccion mapRow(ResultSet rs) throws SQLException {
        int usuarioId = rs.getInt("usuario_sistema_id");
        Integer usId = rs.wasNull() ? null : usuarioId;
        return new Transaccion(
                rs.getInt("id"),
                rs.getInt("cliente_id"),
                usId,
                rs.getTimestamp("fecha_hora").toLocalDateTime(),
                TipoTransaccion.valueOf(rs.getString("tipo")),
                rs.getBigDecimal("total")
        );
    }
}
