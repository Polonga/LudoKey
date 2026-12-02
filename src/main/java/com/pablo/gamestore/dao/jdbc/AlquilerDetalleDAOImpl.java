package com.pablo.gamestore.dao.jdbc;

import com.pablo.gamestore.dao.AlquilerDetalleDAO;
import com.pablo.gamestore.model.AlquilerDetalle;
import com.pablo.gamestore.model.EstadoLicencia;
import com.pablo.gamestore.model.ReglasNegocio;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public class AlquilerDetalleDAOImpl extends JdbcDAO implements AlquilerDetalleDAO {

    private static final String SELECT = """
            SELECT ad.*, t.cliente_id, cd.videojuego_id, v.precio_alquiler_semana
              FROM alquiler_detalles ad
              JOIN transacciones t     ON t.id = ad.transaccion_id
              JOIN claves_digitales cd ON cd.id = ad.clave_digital_id
              JOIN videojuegos v       ON v.id = cd.videojuego_id
            """;

    @Override
    public int insert(Connection conn, AlquilerDetalle d) throws SQLException {
        int id = insertar(conn, """
                        INSERT INTO alquiler_detalles (transaccion_id, clave_digital_id, fecha_limite, recargo_demora, estado_licencia)
                        VALUES (?, ?, ?, ?, ?)""",
                d.getTransaccionId(), d.getClaveDigitalId(), d.getFechaLimite(), d.getRecargoDemora(), d.getEstadoLicencia());
        d.setId(id);
        return id;
    }

    @Override
    public Optional<AlquilerDetalle> findById(Connection conn, int id) throws SQLException {
        return consultarUno(conn, SELECT + " WHERE ad.id = ?", this::mapear, id);
    }

    @Override
    public int contarAlquileresVigentes(Connection conn, int clienteId) throws SQLException {
        return consultarEntero(conn, """
                SELECT COUNT(*) FROM alquiler_detalles ad
                  JOIN transacciones t ON t.id = ad.transaccion_id
                 WHERE t.cliente_id = ? AND ad.estado_licencia IN ('ACTIVO', 'SUSPENDIDO')""", clienteId);
    }

    @Override
    public boolean tieneLicenciaVigente(Connection conn, int clienteId, int videojuegoId) throws SQLException {
        return consultarEntero(conn, """
                SELECT COUNT(*) FROM transacciones t
                  JOIN lineas_transaccion l ON l.transaccion_id = t.id
                  LEFT JOIN alquiler_detalles ad ON ad.transaccion_id = t.id
                 WHERE t.cliente_id = ? AND l.videojuego_id = ?
                   AND (t.tipo = 'VENTA' OR ad.estado_licencia IN ('ACTIVO', 'SUSPENDIDO'))""",
                clienteId, videojuegoId) > 0;
    }

    @Override
    public boolean aplicarExtension(Connection conn, int id, EstadoLicencia estadoEsperado,
                                    LocalDateTime nuevaFecha, BigDecimal recargo, EstadoLicencia nuevoEstado)
            throws SQLException {
        return actualizar(conn, """
                        UPDATE alquiler_detalles
                           SET fecha_limite = ?, recargo_demora = recargo_demora + ?, estado_licencia = ?,
                               renovaciones = renovaciones + 1
                         WHERE id = ? AND estado_licencia = ? AND renovaciones < ?""",
                nuevaFecha, recargo, nuevoEstado, id, estadoEsperado, ReglasNegocio.MAX_RENOVACIONES) == 1;
    }

    @Override
    public int suspenderVencidos(Connection conn, LocalDateTime ahora) throws SQLException {
        return actualizar(conn,
                "UPDATE alquiler_detalles SET estado_licencia = 'SUSPENDIDO' "
                        + "WHERE estado_licencia = 'ACTIVO' AND fecha_limite < ? AND renovaciones < ?",
                ahora, ReglasNegocio.MAX_RENOVACIONES);
    }

    @Override
    public List<AlquilerDetalle> findParaRevocar(Connection conn, LocalDateTime vencidosAntesDe) throws SQLException {
        return consultarLista(conn,
                SELECT + " WHERE ad.estado_licencia IN ('ACTIVO', 'SUSPENDIDO') AND ad.fecha_limite < ? AND ad.renovaciones < ?",
                this::mapear, vencidosAntesDe, ReglasNegocio.MAX_RENOVACIONES);
    }

    @Override
    public List<AlquilerDetalle> findTerminados(Connection conn, LocalDateTime ahora) throws SQLException {
        return consultarLista(conn,
                SELECT + " WHERE ad.estado_licencia IN ('ACTIVO', 'SUSPENDIDO') AND ad.fecha_limite < ? AND ad.renovaciones >= ?",
                this::mapear, ahora, ReglasNegocio.MAX_RENOVACIONES);
    }

    @Override
    public boolean revocar(Connection conn, int id) throws SQLException {
        return actualizar(conn,
                "UPDATE alquiler_detalles SET estado_licencia = 'REVOCADO' WHERE id = ? AND estado_licencia <> 'REVOCADO'",
                id) == 1;
    }

    private AlquilerDetalle mapear(ResultSet rs) throws SQLException {
        AlquilerDetalle d = new AlquilerDetalle(rs.getInt("transaccion_id"), rs.getInt("clave_digital_id"),
                leerFecha(rs, "fecha_limite"));
        d.setId(rs.getInt("id"));
        d.setRecargoDemora(rs.getBigDecimal("recargo_demora"));
        d.setEstadoLicencia(EstadoLicencia.valueOf(rs.getString("estado_licencia")));
        d.setRenovaciones(rs.getInt("renovaciones"));
        d.setClienteId(rs.getInt("cliente_id"));
        d.setVideojuegoId(rs.getInt("videojuego_id"));
        d.setPrecioAlquilerSemana(rs.getBigDecimal("precio_alquiler_semana"));
        return d;
    }
}
