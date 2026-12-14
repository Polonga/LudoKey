package com.pablo.gamestore.dao.jdbc;

import com.pablo.gamestore.dao.VideojuegoDAO;
import com.pablo.gamestore.model.Videojuego;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public class VideojuegoDAOImpl extends JdbcDAO implements VideojuegoDAO {

    /**
     * Stock público calculado en la MISMA consulta (optimización: antes se lanzaba
     * una consulta COUNT extra por cada juego del catálogo).
     * Una clave cuenta como libre si está DISPONIBLE y no está apartada para
     * ninguna reserva pendiente (RN-04).
     */
    private static final String SELECT_CON_STOCK = """
            SELECT v.*,
                   (SELECT COUNT(*) FROM claves_digitales c
                     WHERE c.videojuego_id = v.id
                       AND c.estado = 'DISPONIBLE'
                       AND NOT EXISTS (SELECT 1 FROM reservas r
                                        WHERE r.clave_digital_id = c.id
                                          AND r.estado_reserva = 'PENDIENTE')) AS claves_disponibles
              FROM videojuegos v
            """;

    @Override
    public Optional<Videojuego> findById(Connection conn, int id) throws SQLException {
        return consultarUno(conn, SELECT_CON_STOCK + " WHERE v.id = ?", this::mapear, id);
    }

    @Override
    public List<Videojuego> findAll(Connection conn, boolean soloActivos) throws SQLException {
        String sql = SELECT_CON_STOCK + (soloActivos ? " WHERE v.activo = TRUE" : "") + " ORDER BY v.titulo";
        return consultarLista(conn, sql, this::mapear);
    }

    @Override
    public List<Videojuego> buscar(Connection conn, String texto, String genero,
                                   BigDecimal precioMin, BigDecimal precioMax) throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT_CON_STOCK).append(" WHERE v.activo = TRUE");
        List<Object> params = new ArrayList<>();
        if (texto != null && !texto.isBlank()) {
            sql.append(" AND (LOWER(v.titulo) LIKE ? ESCAPE '!' OR LOWER(v.sinopsis) LIKE ? ESCAPE '!'"
                    + " OR LOWER(v.genero) LIKE ? ESCAPE '!')");
            String patron = "%" + escaparLike(texto.trim().toLowerCase(Locale.ROOT)) + "%";
            params.add(patron);
            params.add(patron);
            params.add(patron);
        }
        if (genero != null && !genero.isBlank()) {
            sql.append(" AND v.genero = ?");
            params.add(genero);
        }
        if (precioMin != null) {
            sql.append(" AND v.precio_venta >= ?");
            params.add(precioMin);
        }
        if (precioMax != null) {
            sql.append(" AND v.precio_venta <= ?");
            params.add(precioMax);
        }
        sql.append(" ORDER BY v.titulo");
        return consultarLista(conn, sql.toString(), this::mapear, params.toArray());
    }

    /**
     * Hace que %, _ y el propio carácter de escape escritos por el usuario se busquen
     * literalmente. Sin esto, buscar "%" o "_" devolvía el catálogo entero.
     * Se usa '!' como escape porque la barra invertida se interpreta distinto en MySQL y en H2.
     */
    static String escaparLike(String texto) {
        return texto.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    @Override
    public List<String> findGeneros(Connection conn) throws SQLException {
        return consultarLista(conn,
                "SELECT DISTINCT genero FROM videojuegos WHERE activo = TRUE ORDER BY genero",
                rs -> rs.getString(1));
    }

    @Override
    public boolean existeTitulo(Connection conn, String titulo, int excluirId) throws SQLException {
        return consultarEntero(conn,
                "SELECT COUNT(*) FROM videojuegos WHERE LOWER(titulo) = LOWER(?) AND id <> ?",
                titulo.trim(), excluirId) > 0;
    }

    @Override
    public int insert(Connection conn, Videojuego v) throws SQLException {
        int id = insertar(conn, """
                        INSERT INTO videojuegos (titulo, genero, pegi, sinopsis, precio_venta, precio_alquiler_semana, activo)
                        VALUES (?, ?, ?, ?, ?, ?, ?)""",
                v.getTitulo(), v.getGenero(), v.getPegi(), v.getSinopsis(),
                v.getPrecioVenta(), v.getPrecioAlquilerSemana(), v.isActivo());
        v.setId(id);
        return id;
    }

    @Override
    public boolean update(Connection conn, Videojuego v) throws SQLException {
        return actualizar(conn, """
                        UPDATE videojuegos
                           SET titulo = ?, genero = ?, pegi = ?, sinopsis = ?,
                               precio_venta = ?, precio_alquiler_semana = ?, activo = ?
                         WHERE id = ?""",
                v.getTitulo(), v.getGenero(), v.getPegi(), v.getSinopsis(),
                v.getPrecioVenta(), v.getPrecioAlquilerSemana(), v.isActivo(), v.getId()) == 1;
    }

    @Override
    public boolean bajaLogica(Connection conn, int id) throws SQLException {
        return actualizar(conn, "UPDATE videojuegos SET activo = FALSE WHERE id = ?", id) == 1;
    }

    private Videojuego mapear(ResultSet rs) throws SQLException {
        Videojuego v = new Videojuego(
                rs.getInt("id"),
                rs.getString("titulo"),
                rs.getString("genero"),
                rs.getInt("pegi"),
                rs.getString("sinopsis"),
                rs.getBigDecimal("precio_venta"),
                rs.getBigDecimal("precio_alquiler_semana"),
                rs.getBoolean("activo"));
        v.setClavesDisponibles(rs.getInt("claves_disponibles"));
        return v;
    }
}
