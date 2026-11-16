package com.pablo.gamestore.dao;

import com.pablo.gamestore.model.UsuarioSistema;
import java.util.Optional;

public interface UsuarioSistemaDAO {
    Optional<UsuarioSistema> findById(int id);
    Optional<UsuarioSistema> findByUsername(String username);
    int save(UsuarioSistema usuario);
}
