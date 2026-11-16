package com.pablo.gamestore.dao;

import com.pablo.gamestore.model.Cliente;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;

public interface ClienteDAO {
    Optional<Cliente> findById(int id);
    Optional<Cliente> findByUsername(String username);
    Optional<Cliente> findByEmail(String email);
    List<Cliente> findAll();
    int save(Cliente cliente);
    boolean update(Cliente cliente);
    boolean updatePuntos(int clienteId, int nuevosPuntos, Connection conn);
    boolean setSancionado(int clienteId, boolean sancionado, Connection conn);
}
