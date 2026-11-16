package com.pablo.gamestore.dao;

import com.pablo.gamestore.model.ClaveDigital;
import com.pablo.gamestore.model.EstadoClave;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;

public interface ClaveDigitalDAO {
    Optional<ClaveDigital> findById(int id);
    Optional<ClaveDigital> findPrimeraDisponible(int videojuegoId, Connection conn);
    List<ClaveDigital> findByVideojuego(int videojuegoId);
    int saveBatch(int videojuegoId, List<String> codigos);
    boolean updateEstado(int claveId, EstadoClave nuevoEstado, Connection conn);
}
