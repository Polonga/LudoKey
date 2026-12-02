package com.pablo.gamestore.dao.jdbc;

import com.pablo.gamestore.dao.TransaccionDAO;
import com.pablo.gamestore.model.LineaTransaccion;
import com.pablo.gamestore.model.TipoTransaccion;
import com.pablo.gamestore.model.Transaccion;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class TransaccionDAOImpl extends JdbcDAO implements TransaccionDAO {

    /**
     * Cabecera + líneas + título en UNA consulta (antes: 1 consulta por transacción
     * para cargar sus líneas). "renovacion" = alquiler sin AlquilerDetalle propio.
     */
    private static final String SELECT_CON_LINEAS = """
            SELECT t.id, t.cliente_id, t.usuario_sistema_id, t.fecha_hora, t.tipo, t.total,
                   c.username AS username_cliente,
                   CASE WHEN t.tipo = 'ALQUILER' AND ad.id IS NULL THEN 1 ELSE 0 END AS renovacion,
                   l.videojuego_id, l.clave_digital_id, l.cantidad, l.precio_unitario,
                   v.titulo AS titulo_videojuego
              FROM transacciones t
              JOIN clientes c ON c.id = t.cliente_id
              JOIN lineas_transaccion l ON l.transaccion_id = t.id
              JOIN videojuegos v ON v.id = l.videojuego_id
              LEFT JOIN alquiler_detalles ad ON ad.transaccion_id = t.id
            """;

    @Override
    public int insert(Connection conn, Transaccion t) throws SQLException {
        int id = insertar(conn, """
                        INSERT INTO transacciones (cliente_id, usuario_sistema_id, fecha_hora, tipo, total)
                        VALUES (?, ?, ?, ?, ?)""",
                t.getClienteId(), t.getUsuarioSistemaId(), t.getFechaHora(), t.getTipo(), t.getTotal());
        t.setId(id);
        for (LineaTransaccion l : t.getLineas()) {
            insertar(conn, """
                            INSERT INTO lineas_transaccion (transaccion_id, videojuego_id, clave_digital_id, cantidad, precio_unitario)
                            VALUES (?, ?, ?, ?, ?)""",
                    id, l.getVideojuegoId(), l.getClaveDigitalId(), l.getCantidad(), l.getPrecioUnitario());
        }
        return id;
    }

    @Override
    public List<Transaccion> findByCliente(Connection conn, int clienteId) throws SQLException {
        return agrupar(consultarLista(conn,
                SELECT_CON_LINEAS + " WHERE t.cliente_id = ? ORDER BY t.fecha_hora DESC, t.id DESC, l.id",
                this::mapearFila, clienteId));
    }

    @Override
    public List<Transaccion> findUltimas(Connection conn, int limite) throws SQLException {
        // Se limita por cabecera con una subconsulta para no cortar líneas de una misma transacción
        return agrupar(consultarLista(conn, SELECT_CON_LINEAS + """
                         WHERE t.id IN (SELECT id FROM (SELECT id FROM transacciones ORDER BY fecha_hora DESC, id DESC LIMIT ?) ult)
                         ORDER BY t.fecha_hora DESC, t.id DESC, l.id""",
                this::mapearFila, limite));
    }

    @Override
    public BigDecimal sumarTotal(Connection conn, TipoTransaccion tipo) throws SQLException {
        return consultarDecimal(conn, "SELECT SUM(total) FROM transacciones WHERE tipo = ?", tipo);
    }

    @Override
    public int contar(Connection conn, TipoTransaccion tipo) throws SQLException {
        return consultarEntero(conn, "SELECT COUNT(*) FROM transacciones WHERE tipo = ?", tipo);
    }

    /** Cada fila es una línea; se agrupan en su transacción manteniendo el orden. */
    private List<Transaccion> agrupar(List<Object[]> filas) {
        Map<Integer, Transaccion> porId = new LinkedHashMap<>();
        for (Object[] fila : filas) {
            Transaccion cabecera = (Transaccion) fila[0];
            porId.computeIfAbsent(cabecera.getId(), id -> cabecera).agregarLinea((LineaTransaccion) fila[1]);
        }
        return new ArrayList<>(porId.values());
    }

    private Object[] mapearFila(ResultSet rs) throws SQLException {
        Transaccion t = new Transaccion(
                rs.getInt("id"),
                rs.getInt("cliente_id"),
                leerEnteroNulo(rs, "usuario_sistema_id"),
                leerFecha(rs, "fecha_hora"),
                TipoTransaccion.valueOf(rs.getString("tipo")),
                rs.getBigDecimal("total"));
        t.setUsernameCliente(rs.getString("username_cliente"));
        t.setRenovacion(rs.getInt("renovacion") == 1);

        LineaTransaccion l = new LineaTransaccion(
                rs.getInt("videojuego_id"),
                rs.getInt("cantidad"),
                rs.getBigDecimal("precio_unitario"));
        l.setClaveDigitalId(leerEnteroNulo(rs, "clave_digital_id"));
        l.setTituloVideojuego(rs.getString("titulo_videojuego"));
        return new Object[]{t, l};
    }
}
