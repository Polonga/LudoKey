package com.pablo.gamestore.dao;

import com.pablo.gamestore.model.Transaccion;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;

public interface TransaccionDAO {
    int save(Transaccion transaccion, Connection conn);
    Optional<Transaccion> findById(int id);
    List<Transaccion> findByCliente(int clienteId);
}
