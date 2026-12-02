package com.pablo.gamestore.dao;

import com.pablo.gamestore.model.ClaveDigital;
import com.pablo.gamestore.model.EstadoClave;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Acceso a la tabla claves_digitales (RF-02). */
public interface ClaveDigitalDAO {

    Optional<ClaveDigital> findById(Connection conn, int id) throws SQLException;

    /** Primera clave DISPONIBLE que no esté apartada para una reserva (venta al público). */
    Optional<ClaveDigital> findPrimeraLibre(Connection conn, int videojuegoId) throws SQLException;

    List<ClaveDigital> findByVideojuego(Connection conn, int videojuegoId) throws SQLException;

    /** Devuelve cuáles de los códigos indicados ya existen en el almacén (CL-03). */
    Set<String> findCodigosExistentes(Connection conn, Collection<String> codigos) throws SQLException;

    /** Inserta una clave DISPONIBLE y devuelve su id. */
    int insert(Connection conn, int videojuegoId, String codigo) throws SQLException;

    /**
     * Cambia el estado SOLO si la clave sigue en el estado esperado.
     * Devuelve false si otra operación la cambió antes (evita vender dos veces la misma clave).
     */
    boolean cambiarEstado(Connection conn, int claveId, EstadoClave esperado, EstadoClave nuevo) throws SQLException;

    Map<EstadoClave, Integer> contarPorEstado(Connection conn) throws SQLException;
}
