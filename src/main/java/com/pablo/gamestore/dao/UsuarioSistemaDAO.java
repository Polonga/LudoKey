package com.pablo.gamestore.dao;

import com.pablo.gamestore.model.UsuarioSistema;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;

/** Acceso a la tabla usuarios_sistema (administradores). */
public interface UsuarioSistemaDAO {

    Optional<UsuarioSistema> findByUsername(Connection conn, String username) throws SQLException;
}
