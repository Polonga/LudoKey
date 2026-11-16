package com.pablo.gamestore.dao;

import com.pablo.gamestore.model.Videojuego;
import java.util.List;
import java.util.Optional;

public interface VideojuegoDAO {
    Optional<Videojuego> findById(int id);
    List<Videojuego> findAll(boolean soloActivos);
    List<Videojuego> search(String query, String genero);
    int save(Videojuego videojuego);
    boolean update(Videojuego videojuego);
    boolean deleteLogico(int id);
    int countClavesDisponibles(int videojuegoId);
}
