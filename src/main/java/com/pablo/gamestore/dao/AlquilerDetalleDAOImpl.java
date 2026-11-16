package com.pablo.gamestore.dao;

import com.pablo.gamestore.model.AlquilerDetalle;
import com.pablo.gamestore.model.EstadoLicencia;
import com.pablo.gamestore.util.DatabaseConnection;

import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class AlquilerDetalleDAOImpl implements AlquilerDetalleDAO {

    @Override
    public int save(AlquilerDetalle d, Connection externalConn) {
        String sql = "INSERT INTO alquiler_detalles (transaccion_id, clave_digital_id, fecha_limite, recargo_demora, estado_licencia) " +
                     "VALUES (?, ?, ?, ?, ?)";
        boolean closeConn = false;
        Connection conn = externalConn;
        try {
            if (conn == null || conn.isClosed()) {
                conn = DatabaseConnection.getConnection();
                closeConn = true;
            }
            try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                ps.setInt(1, d.getTransaccionId());
                ps.setInt(2, d.getClaveDigitalId());
                ps.setTimestamp(3, Timestamp.valueOf(d.getFechaLimite()));
                ps.setBigDecimal(4, d.getRecargoDemora());
                ps.setString(5, d.getEstadoLicencia().name());

                int affected = ps.executeUpdate();
                if (affected > 0) {
                    try (ResultSet rs = ps.getGeneratedKeys()) {
                        if (rs.next()) {
                            int id = rs.getInt(1);
                            d.setId(id);
                            return id;
                        }
                    }
                }
            }
        } catch (SQLException e) {
            System.err.println("[AlquilerDetalleDAOImpl] Error en save: " + e.getMessage());
        } finally {
            if (closeConn && conn != null) {
                try { conn.close(); } catch (SQLException ignored) {}
            }
        }
        return -1;
    }

    @Override
    public Optional<AlquilerDetalle> findById(int id) {
        String sql = "SELECT ad.*, cd.codigo_activacion, cd.videojuego_id, v.titulo as titulo_videojuego " +
                     "FROM alquiler_detalles ad " +
                     "JOIN claves_digitales cd ON ad.clave_digital_id = cd.id " +
                     "JOIN videojuegos v ON cd.videojuego_id = v.id " +
                     "WHERE ad.id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("[AlquilerDetalleDAOImpl] Error en findById: " + e.getMessage());
        }
        return Optional.empty();
    }

    @Override
    public Optional<AlquilerDetalle> findByTransaccionId(int transaccionId) {
        String sql = "SELECT ad.*, cd.codigo_activacion, cd.videojuego_id, v.titulo as titulo_videojuego " +
                     "FROM alquiler_detalles ad " +
                     "JOIN claves_digitales cd ON ad.clave_digital_id = cd.id " +
                     "JOIN videojuegos v ON cd.videojuego_id = v.id " +
                     "WHERE ad.transaccion_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, transaccionId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("[AlquilerDetalleDAOImpl] Error en findByTransaccionId: " + e.getMessage());
        }
        return Optional.empty();
    }

    @Override
    public List<AlquilerDetalle> findByCliente(int clienteId) {
        List<AlquilerDetalle> lista = new ArrayList<>();
        String sql = "SELECT ad.*, cd.codigo_activacion, cd.videojuego_id, v.titulo as titulo_videojuego " +
                     "FROM alquiler_detalles ad " +
                     "JOIN transacciones t ON ad.transaccion_id = t.id " +
                     "JOIN claves_digitales cd ON ad.clave_digital_id = cd.id " +
                     "JOIN videojuegos v ON cd.videojuego_id = v.id " +
                     "WHERE t.cliente_id = ? " +
                     "ORDER BY ad.fecha_limite ASC";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, clienteId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(mapRow(rs));
                }
            }
        } catch (SQLException e) {
            System.err.println("[AlquilerDetalleDAOImpl] Error en findByCliente: " + e.getMessage());
        }
        return lista;
    }

    @Override
    public int countAlquileresActivosCliente(int clienteId) {
        String sql = "SELECT COUNT(*) FROM alquiler_detalles ad " +
                     "JOIN transacciones t ON ad.transaccion_id = t.id " +
                     "WHERE t.cliente_id = ? AND ad.estado_licencia IN ('ACTIVO', 'SUSPENDIDO')";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, clienteId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
        } catch (SQLException e) {
            System.err.println("[AlquilerDetalleDAOImpl] Error en countAlquileresActivosCliente: " + e.getMessage());
        }
        return 0;
    }

    @Override
    public boolean tieneLicenciaActiva(int clienteId, int videojuegoId) {
        // Verifica si tiene una compra permanente (VENTA) o un alquiler temporal ACTIVO o SUSPENDIDO
        String sql = "SELECT COUNT(*) FROM transacciones t " +
                     "JOIN lineas_transaccion lt ON t.id = lt.transaccion_id " +
                     "LEFT JOIN alquiler_detalles ad ON t.id = ad.transaccion_id " +
                     "WHERE t.cliente_id = ? AND lt.videojuego_id = ? " +
                     "AND (t.tipo = 'VENTA' OR (t.tipo = 'ALQUILER' AND ad.estado_licencia IN ('ACTIVO', 'SUSPENDIDO')))";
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
            System.err.println("[AlquilerDetalleDAOImpl] Error en tieneLicenciaActiva: " + e.getMessage());
        }
        return false;
    }

    @Override
    public boolean actualizarFechaLimiteYEstado(int alquilerId, LocalDateTime nuevaFecha, BigDecimal recargo, EstadoLicencia estado, Connection externalConn) {
        String sql = "UPDATE alquiler_detalles SET fecha_limite = ?, recargo_demora = ?, estado_licencia = ? WHERE id = ?";
        boolean closeConn = false;
        Connection conn = externalConn;
        try {
            if (conn == null || conn.isClosed()) {
                conn = DatabaseConnection.getConnection();
                closeConn = true;
            }
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setTimestamp(1, Timestamp.valueOf(nuevaFecha));
                ps.setBigDecimal(2, recargo);
                ps.setString(3, estado.name());
                ps.setInt(4, alquilerId);
                return ps.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            System.err.println("[AlquilerDetalleDAOImpl] Error en actualizarFechaLimiteYEstado: " + e.getMessage());
        } finally {
            if (closeConn && conn != null) {
                try { conn.close(); } catch (SQLException ignored) {}
            }
        }
        return false;
    }

    @Override
    public boolean actualizarEstado(int alquilerId, EstadoLicencia estado, Connection externalConn) {
        String sql = "UPDATE alquiler_detalles SET estado_licencia = ? WHERE id = ?";
        boolean closeConn = false;
        Connection conn = externalConn;
        try {
            if (conn == null || conn.isClosed()) {
                conn = DatabaseConnection.getConnection();
                closeConn = true;
            }
            try (PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, estado.name());
                ps.setInt(2, alquilerId);
                return ps.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            System.err.println("[AlquilerDetalleDAOImpl] Error en actualizarEstado: " + e.getMessage());
        } finally {
            if (closeConn && conn != null) {
                try { conn.close(); } catch (SQLException ignored) {}
            }
        }
        return false;
    }

    @Override
    public List<AlquilerDetalle> findVencidosOEnCortesia() {
        List<AlquilerDetalle> lista = new ArrayList<>();
        String sql = "SELECT ad.*, cd.codigo_activacion, cd.videojuego_id, v.titulo as titulo_videojuego " +
                     "FROM alquiler_detalles ad " +
                     "JOIN claves_digitales cd ON ad.clave_digital_id = cd.id " +
                     "JOIN videojuegos v ON cd.videojuego_id = v.id " +
                     "WHERE ad.estado_licencia IN ('ACTIVO', 'SUSPENDIDO') AND ad.fecha_limite < CURRENT_TIMESTAMP";
        try (Connection conn = DatabaseConnection.getConnection();
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                lista.add(mapRow(rs));
            }
        } catch (SQLException e) {
            System.err.println("[AlquilerDetalleDAOImpl] Error en findVencidosOEnCortesia: " + e.getMessage());
        }
        return lista;
    }

    private AlquilerDetalle mapRow(ResultSet rs) throws SQLException {
        AlquilerDetalle d = new AlquilerDetalle(
                rs.getInt("id"),
                rs.getInt("transaccion_id"),
                rs.getInt("clave_digital_id"),
                rs.getTimestamp("fecha_limite").toLocalDateTime(),
                rs.getBigDecimal("recargo_demora"),
                EstadoLicencia.valueOf(rs.getString("estado_licencia"))
        );
        try {
            d.setCodigoActivacion(rs.getString("codigo_activacion"));
            d.setTituloVideojuego(rs.getString("titulo_videojuego"));
            d.setVideojuegoId(rs.getInt("videojuego_id"));
        } catch (SQLException ignored) {}
        return d;
    }
}
