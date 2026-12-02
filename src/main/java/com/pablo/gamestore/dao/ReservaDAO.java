package com.pablo.gamestore.dao;

import com.pablo.gamestore.model.Reserva;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Acceso a la cola de reservas FIFO (RF-09, RN-04). */
public interface ReservaDAO {

    int insert(Connection conn, Reserva reserva) throws SQLException;

    boolean tieneReservaPendiente(Connection conn, int clienteId, int videojuegoId) throws SQLException;

    /** Primer cliente de la cola que todavía no tiene clave apartada (orden FIFO). */
    Optional<Reserva> findPrimeraEnEspera(Connection conn, int videojuegoId) throws SQLException;

    /** Reserva pendiente del cliente con una clave ya apartada para él, si existe. */
    Optional<Reserva> findApartadaDeCliente(Connection conn, int clienteId, int videojuegoId) throws SQLException;

    boolean apartarClave(Connection conn, int reservaId, int claveId) throws SQLException;

    boolean completar(Connection conn, int reservaId) throws SQLException;

    /** Todas las reservas pendientes, ordenadas por juego y por orden de llegada. */
    List<Reserva> findPendientes(Connection conn) throws SQLException;

    List<Reserva> findByCliente(Connection conn, int clienteId) throws SQLException;

    int contarPendientes(Connection conn) throws SQLException;

    /** Reservas pendientes que ya tienen una clave apartada (siguen en estado DISPONIBLE pero no son públicas). */
    int contarClavesApartadas(Connection conn) throws SQLException;
}
