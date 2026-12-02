package com.pablo.gamestore.dao.jdbc;

import com.pablo.gamestore.dao.ClienteDAO;
import com.pablo.gamestore.model.Cliente;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public class ClienteDAOImpl extends JdbcDAO implements ClienteDAO {

    @Override
    public Optional<Cliente> findById(Connection conn, int id) throws SQLException {
        return consultarUno(conn, "SELECT * FROM clientes WHERE id = ?", this::mapear, id);
    }

    @Override
    public Optional<Cliente> findByUsername(Connection conn, String username) throws SQLException {
        return consultarUno(conn, "SELECT * FROM clientes WHERE LOWER(username) = LOWER(?)", this::mapear, username);
    }

    @Override
    public Optional<Cliente> findByEmail(Connection conn, String email) throws SQLException {
        return consultarUno(conn, "SELECT * FROM clientes WHERE LOWER(email) = LOWER(?)", this::mapear, email);
    }

    @Override
    public List<Cliente> findAll(Connection conn) throws SQLException {
        return consultarLista(conn, "SELECT * FROM clientes ORDER BY username", this::mapear);
    }

    @Override
    public int insert(Connection conn, Cliente c) throws SQLException {
        int id = insertar(conn, """
                        INSERT INTO clientes (username, password_hash, email, telefono, puntos_fidelidad, sancionado)
                        VALUES (?, ?, ?, ?, ?, ?)""",
                c.getUsername(), c.getPasswordHash(), c.getEmail(), c.getTelefono(),
                c.getPuntosFidelidad(), c.isSancionado());
        c.setId(id);
        return id;
    }

    @Override
    public boolean actualizarPuntos(Connection conn, int clienteId, int puntosCanjeados, int puntosGanados)
            throws SQLException {
        // La condición "puntos >= canjeados" evita dejar el saldo en negativo aunque dos operaciones coincidan
        return actualizar(conn, """
                        UPDATE clientes
                           SET puntos_fidelidad = puntos_fidelidad - ? + ?
                         WHERE id = ? AND puntos_fidelidad >= ?""",
                puntosCanjeados, puntosGanados, clienteId, puntosCanjeados) == 1;
    }

    @Override
    public boolean setSancionado(Connection conn, int clienteId, boolean sancionado) throws SQLException {
        return actualizar(conn, "UPDATE clientes SET sancionado = ? WHERE id = ?", sancionado, clienteId) == 1;
    }

    private Cliente mapear(ResultSet rs) throws SQLException {
        return new Cliente(
                rs.getInt("id"),
                rs.getString("username"),
                rs.getString("password_hash"),
                rs.getString("email"),
                rs.getString("telefono"),
                rs.getInt("puntos_fidelidad"),
                rs.getBoolean("sancionado"));
    }
}
