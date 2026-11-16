package com.pablo.gamestore.dao;

import com.pablo.gamestore.model.EstadoReserva;
import com.pablo.gamestore.model.Reserva;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;

public interface ReservaDAO {
    int save(Reserva reserva);
    Optional<Reserva> findPrimeraPendienteFIFO(int videojuegoId, Connection conn);
    boolean actualizarEstado(int reservaId, EstadoReserva nuevoEstado, Connection conn);
    List<Reserva> findPendientesByVideojuego(int videojuegoId);
    List<Reserva> findByCliente(int clienteId);
    boolean tieneReservaPendiente(int clienteId, int videojuegoId);
}
