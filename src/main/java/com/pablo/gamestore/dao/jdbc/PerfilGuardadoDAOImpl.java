package com.pablo.gamestore.dao.jdbc;

import com.pablo.gamestore.dao.PerfilGuardadoDAO;
import com.pablo.gamestore.security.PerfilGuardado;
import com.pablo.gamestore.security.Rol;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;

public class PerfilGuardadoDAOImpl extends JdbcDAO implements PerfilGuardadoDAO {

    @Override
    public void insert(Connection conn, String username, Rol rol, String tokenHash) throws SQLException {
        insertar(conn, "INSERT INTO perfiles_guardados (username, rol, token_hash) VALUES (?, ?, ?)",
                username, rol, tokenHash);
    }

    @Override
    public Optional<PerfilGuardado> findByTokenHash(Connection conn, String tokenHash) throws SQLException {
        return consultarUno(conn, "SELECT username, rol FROM perfiles_guardados WHERE token_hash = ?",
                rs -> new PerfilGuardado(rs.getString("username"), Rol.valueOf(rs.getString("rol"))),
                tokenHash);
    }

    @Override
    public boolean delete(Connection conn, String tokenHash) throws SQLException {
        return actualizar(conn, "DELETE FROM perfiles_guardados WHERE token_hash = ?", tokenHash) > 0;
    }
}
