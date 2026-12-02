package com.pablo.gamestore.dao;

import com.pablo.gamestore.model.Cliente;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Acceso a la tabla clientes (RF-05). */
public interface ClienteDAO {

    Optional<Cliente> findById(Connection conn, int id) throws SQLException;

    Optional<Cliente> findByUsername(Connection conn, String username) throws SQLException;

    Optional<Cliente> findByEmail(Connection conn, String email) throws SQLException;

    List<Cliente> findAll(Connection conn) throws SQLException;

    int insert(Connection conn, Cliente cliente) throws SQLException;

    /**
     * RN-05: resta los puntos canjeados y suma los ganados en una sola sentencia.
     * Devuelve false si el cliente ya no tiene puntos suficientes para el canje.
     */
    boolean actualizarPuntos(Connection conn, int clienteId, int puntosCanjeados, int puntosGanados) throws SQLException;

    boolean setSancionado(Connection conn, int clienteId, boolean sancionado) throws SQLException;
}
