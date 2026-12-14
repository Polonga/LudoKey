package com.pablo.gamestore.dao;

import com.pablo.gamestore.security.PerfilGuardado;
import com.pablo.gamestore.security.Rol;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;

/** Acceso a perfiles_guardados: hashes de los tokens de "entrar con un clic" (SEC-01). */
public interface PerfilGuardadoDAO {

    void insert(Connection conn, String username, Rol rol, String tokenHash) throws SQLException;

    Optional<PerfilGuardado> findByTokenHash(Connection conn, String tokenHash) throws SQLException;

    boolean delete(Connection conn, String tokenHash) throws SQLException;
}
