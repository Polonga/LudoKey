package com.pablo.gamestore.dao;

import com.pablo.gamestore.model.TipoTransaccion;
import com.pablo.gamestore.model.Transaccion;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/** Acceso a transacciones y lineas_transaccion. */
public interface TransaccionDAO {

    /** Inserta la cabecera y todas sus líneas (dentro de la transacción del servicio). */
    int insert(Connection conn, Transaccion transaccion) throws SQLException;

    /** Historial de un cliente con sus líneas, más reciente primero. */
    List<Transaccion> findByCliente(Connection conn, int clienteId) throws SQLException;

    /** Auditoría global del administrador, más reciente primero. */
    List<Transaccion> findUltimas(Connection conn, int limite) throws SQLException;

    BigDecimal sumarTotal(Connection conn, TipoTransaccion tipo) throws SQLException;

    int contar(Connection conn, TipoTransaccion tipo) throws SQLException;
}
