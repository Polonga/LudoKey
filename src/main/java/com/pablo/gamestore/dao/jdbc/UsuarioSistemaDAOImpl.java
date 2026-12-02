package com.pablo.gamestore.dao.jdbc;

import com.pablo.gamestore.dao.UsuarioSistemaDAO;
import com.pablo.gamestore.model.UsuarioSistema;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;

public class UsuarioSistemaDAOImpl extends JdbcDAO implements UsuarioSistemaDAO {

    @Override
    public Optional<UsuarioSistema> findByUsername(Connection conn, String username) throws SQLException {
        return consultarUno(conn, "SELECT * FROM usuarios_sistema WHERE LOWER(username) = LOWER(?)",
                rs -> new UsuarioSistema(
                        rs.getString("username"),
                        rs.getString("password_hash"),
                        rs.getString("rol")),
                username);
    }
}
