package com.pablo.gamestore.dao.jdbc;

import com.pablo.gamestore.dao.ReservaDAO;
import com.pablo.gamestore.model.EstadoReserva;
import com.pablo.gamestore.model.Reserva;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class ReservaDAOImpl extends JdbcDAO implements ReservaDAO {

    private static final String SELECT = """
            SELECT r.*, c.username AS username_cliente, v.titulo AS titulo_videojuego
              FROM reservas r
              JOIN clientes c    ON c.id = r.cliente_id
              JOIN videojuegos v ON v.id = r.videojuego_id
            """;

    /** Orden FIFO estricto: primero el que antes se apuntó; a igualdad de fecha, el id menor. */
    private static final String ORDEN_FIFO = " ORDER BY r.fecha_reserva, r.id";

    @Override
    public int insert(Connection conn, Reserva r) throws SQLException {
        int id = insertar(conn,
                "INSERT INTO reservas (cliente_id, videojuego_id, fecha_reserva, estado_reserva) VALUES (?, ?, ?, ?)",
                r.getClienteId(), r.getVideojuegoId(), r.getFechaReserva(), r.getEstadoReserva());
        r.setId(id);
        return id;
    }

    @Override
    public boolean tieneReservaPendiente(Connection conn, int clienteId, int videojuegoId) throws SQLException {
        return consultarEntero(conn,
                "SELECT COUNT(*) FROM reservas WHERE cliente_id = ? AND videojuego_id = ? AND estado_reserva = 'PENDIENTE'",
                clienteId, videojuegoId) > 0;
    }

    @Override
    public Optional<Reserva> findPrimeraEnEspera(Connection conn, int videojuegoId) throws SQLException {
        return consultarUno(conn, SELECT
                        + " WHERE r.videojuego_id = ? AND r.estado_reserva = 'PENDIENTE' AND r.clave_digital_id IS NULL"
                        + ORDEN_FIFO + " LIMIT 1",
                this::mapear, videojuegoId);
    }

    @Override
    public Optional<Reserva> findApartadaDeCliente(Connection conn, int clienteId, int videojuegoId) throws SQLException {
        return consultarUno(conn, SELECT
                        + " WHERE r.cliente_id = ? AND r.videojuego_id = ? AND r.estado_reserva = 'PENDIENTE'"
                        + " AND r.clave_digital_id IS NOT NULL",
                this::mapear, clienteId, videojuegoId);
    }

    @Override
    public boolean apartarClave(Connection conn, int reservaId, int claveId) throws SQLException {
        return actualizar(conn,
                "UPDATE reservas SET clave_digital_id = ? WHERE id = ? AND clave_digital_id IS NULL AND estado_reserva = 'PENDIENTE'",
                claveId, reservaId) == 1;
    }

    @Override
    public boolean completar(Connection conn, int reservaId) throws SQLException {
        return actualizar(conn,
                "UPDATE reservas SET estado_reserva = 'COMPLETADA' WHERE id = ? AND estado_reserva = 'PENDIENTE'",
                reservaId) == 1;
    }

    @Override
    public List<Reserva> findPendientes(Connection conn) throws SQLException {
        return consultarLista(conn, SELECT + " WHERE r.estado_reserva = 'PENDIENTE' ORDER BY v.titulo, r.fecha_reserva, r.id",
                this::mapear);
    }

    @Override
    public List<Reserva> findByCliente(Connection conn, int clienteId) throws SQLException {
        return consultarLista(conn, SELECT + " WHERE r.cliente_id = ? ORDER BY r.fecha_reserva DESC", this::mapear, clienteId);
    }

    @Override
    public int contarPendientes(Connection conn) throws SQLException {
        return consultarEntero(conn, "SELECT COUNT(*) FROM reservas WHERE estado_reserva = 'PENDIENTE'");
    }

    @Override
    public int contarClavesApartadas(Connection conn) throws SQLException {
        return consultarEntero(conn,
                "SELECT COUNT(*) FROM reservas WHERE estado_reserva = 'PENDIENTE' AND clave_digital_id IS NOT NULL");
    }

    private Reserva mapear(ResultSet rs) throws SQLException {
        Reserva r = new Reserva(
                rs.getInt("id"),
                rs.getInt("cliente_id"),
                rs.getInt("videojuego_id"),
                leerFecha(rs, "fecha_reserva"),
                EstadoReserva.valueOf(rs.getString("estado_reserva")));
        r.setClaveDigitalId(leerEnteroNulo(rs, "clave_digital_id"));
        r.setUsernameCliente(rs.getString("username_cliente"));
        r.setTituloVideojuego(rs.getString("titulo_videojuego"));
        return r;
    }
}
