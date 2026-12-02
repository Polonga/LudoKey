package com.pablo.gamestore.dao;

import com.pablo.gamestore.dto.BibliotecaItemDTO;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/** Consulta de lectura del panel "Mi Biblioteca" (RF-08). */
public interface BibliotecaDAO {

    /** Compras definitivas y alquileres no revocados del cliente, en una sola consulta. */
    List<BibliotecaItemDTO> findItemsCliente(Connection conn, int clienteId) throws SQLException;
}
