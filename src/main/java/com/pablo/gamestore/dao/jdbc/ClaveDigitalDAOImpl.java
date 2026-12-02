package com.pablo.gamestore.dao.jdbc;

import com.pablo.gamestore.dao.ClaveDigitalDAO;
import com.pablo.gamestore.model.ClaveDigital;
import com.pablo.gamestore.model.EstadoClave;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public class ClaveDigitalDAOImpl extends JdbcDAO implements ClaveDigitalDAO {

    /** Además de la clave, indica si está apartada para una reserva pendiente (RN-04). */
    private static final String SELECT = """
            SELECT c.*, EXISTS (SELECT 1 FROM reservas r
                                 WHERE r.clave_digital_id = c.id AND r.estado_reserva = 'PENDIENTE') AS apartada
              FROM claves_digitales c
            """;

    @Override
    public Optional<ClaveDigital> findById(Connection conn, int id) throws SQLException {
        return consultarUno(conn, SELECT + " WHERE c.id = ?", this::mapear, id);
    }

    @Override
    public Optional<ClaveDigital> findPrimeraLibre(Connection conn, int videojuegoId) throws SQLException {
        return consultarUno(conn, SELECT + """
                         WHERE c.videojuego_id = ? AND c.estado = 'DISPONIBLE'
                           AND NOT EXISTS (SELECT 1 FROM reservas r2
                                            WHERE r2.clave_digital_id = c.id AND r2.estado_reserva = 'PENDIENTE')
                         ORDER BY c.id
                         LIMIT 1""",
                this::mapear, videojuegoId);
    }

    @Override
    public List<ClaveDigital> findByVideojuego(Connection conn, int videojuegoId) throws SQLException {
        return consultarLista(conn, SELECT + " WHERE c.videojuego_id = ? ORDER BY c.id", this::mapear, videojuegoId);
    }

    @Override
    public Set<String> findCodigosExistentes(Connection conn, Collection<String> codigos) throws SQLException {
        Set<String> existentes = new HashSet<>();
        if (codigos.isEmpty()) {
            return existentes;
        }
        String huecos = String.join(",", java.util.Collections.nCopies(codigos.size(), "?"));
        existentes.addAll(consultarLista(conn,
                "SELECT codigo_activacion FROM claves_digitales WHERE codigo_activacion IN (" + huecos + ")",
                rs -> rs.getString(1), codigos.toArray()));
        return existentes;
    }

    @Override
    public int insert(Connection conn, int videojuegoId, String codigo) throws SQLException {
        return insertar(conn,
                "INSERT INTO claves_digitales (videojuego_id, codigo_activacion, estado) VALUES (?, ?, 'DISPONIBLE')",
                videojuegoId, codigo);
    }

    @Override
    public boolean cambiarEstado(Connection conn, int claveId, EstadoClave esperado, EstadoClave nuevo)
            throws SQLException {
        return actualizar(conn, "UPDATE claves_digitales SET estado = ? WHERE id = ? AND estado = ?",
                nuevo, claveId, esperado) == 1;
    }

    @Override
    public Map<EstadoClave, Integer> contarPorEstado(Connection conn) throws SQLException {
        Map<EstadoClave, Integer> conteo = new EnumMap<>(EstadoClave.class);
        for (EstadoClave e : EstadoClave.values()) {
            conteo.put(e, 0);
        }
        consultarLista(conn, "SELECT estado, COUNT(*) FROM claves_digitales GROUP BY estado",
                rs -> conteo.put(EstadoClave.valueOf(rs.getString(1)), rs.getInt(2)));
        return conteo;
    }

    private ClaveDigital mapear(ResultSet rs) throws SQLException {
        return new ClaveDigital(
                rs.getInt("id"),
                rs.getString("codigo_activacion"),
                EstadoClave.valueOf(rs.getString("estado")),
                rs.getBoolean("apartada"));
    }
}
