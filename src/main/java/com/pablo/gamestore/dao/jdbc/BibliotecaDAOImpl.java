package com.pablo.gamestore.dao.jdbc;

import com.pablo.gamestore.dao.BibliotecaDAO;
import com.pablo.gamestore.dto.BibliotecaItemDTO;
import com.pablo.gamestore.model.EstadoLicencia;
import com.pablo.gamestore.model.TipoTransaccion;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

public class BibliotecaDAOImpl extends JdbcDAO implements BibliotecaDAO {

    /**
     * Optimización: antes se hacían 1 + N + M consultas (transacciones, líneas de cada
     * transacción, videojuego de cada línea y detalle de cada alquiler). Ahora es UNA.
     * Las prórrogas (ALQUILER sin detalle propio) quedan fuera por la condición del WHERE.
     */
    private static final String SQL = """
            SELECT t.tipo, v.id AS videojuego_id, v.titulo, v.genero, v.pegi,
                   ad.id AS alquiler_id, ad.fecha_limite, ad.estado_licencia, ad.renovaciones,
                   COALESCE(ca.codigo_activacion, cv.codigo_activacion) AS codigo_activacion
              FROM transacciones t
              JOIN lineas_transaccion l      ON l.transaccion_id = t.id
              JOIN videojuegos v             ON v.id = l.videojuego_id
              LEFT JOIN alquiler_detalles ad ON ad.transaccion_id = t.id
              LEFT JOIN claves_digitales ca  ON ca.id = ad.clave_digital_id
              LEFT JOIN claves_digitales cv  ON cv.id = l.clave_digital_id
             WHERE t.cliente_id = ?
               AND (t.tipo = 'VENTA' OR ad.estado_licencia IN ('ACTIVO', 'SUSPENDIDO'))
             ORDER BY CASE WHEN t.tipo = 'ALQUILER' THEN 0 ELSE 1 END, ad.fecha_limite, v.titulo
            """;

    @Override
    public List<BibliotecaItemDTO> findItemsCliente(Connection conn, int clienteId) throws SQLException {
        return consultarLista(conn, SQL, rs -> {
            BibliotecaItemDTO item = new BibliotecaItemDTO();
            item.setTipoAcceso(TipoTransaccion.valueOf(rs.getString("tipo")));
            item.setVideojuegoId(rs.getInt("videojuego_id"));
            item.setTitulo(rs.getString("titulo"));
            item.setGenero(rs.getString("genero"));
            item.setPegi(rs.getInt("pegi"));
            item.setCodigoActivacion(rs.getString("codigo_activacion"));
            Integer alquilerId = leerEnteroNulo(rs, "alquiler_id");
            if (alquilerId != null) {
                item.setAlquilerDetalleId(alquilerId);
                item.setFechaLimite(leerFecha(rs, "fecha_limite"));
                item.setEstadoLicencia(EstadoLicencia.valueOf(rs.getString("estado_licencia")));
                item.setRenovaciones(rs.getInt("renovaciones"));
            } else {
                item.setEstadoLicencia(EstadoLicencia.ACTIVO);
            }
            return item;
        }, clienteId);
    }
}
