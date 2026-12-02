package com.pablo.gamestore.dao;

import com.pablo.gamestore.model.Videojuego;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Acceso a la tabla videojuegos (RF-01). */
public interface VideojuegoDAO {

    Optional<Videojuego> findById(Connection conn, int id) throws SQLException;

    List<Videojuego> findAll(Connection conn, boolean soloActivos) throws SQLException;

    /**
     * Filtros tradicionales de la tienda (apartado 6.13): texto en título/sinopsis,
     * género y rango de precio de compra. Cualquier filtro null se ignora.
     */
    List<Videojuego> buscar(Connection conn, String texto, String genero,
                            BigDecimal precioMin, BigDecimal precioMax) throws SQLException;

    List<String> findGeneros(Connection conn) throws SQLException;

    boolean existeTitulo(Connection conn, String titulo, int excluirId) throws SQLException;

    int insert(Connection conn, Videojuego videojuego) throws SQLException;

    boolean update(Connection conn, Videojuego videojuego) throws SQLException;

    boolean bajaLogica(Connection conn, int id) throws SQLException;
}
