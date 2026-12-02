package com.pablo.gamestore.dao;

import com.pablo.gamestore.model.AlquilerDetalle;
import com.pablo.gamestore.model.EstadoLicencia;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** Acceso a alquiler_detalles (RF-07, RN-01, RN-02, RN-03, RN-06). */
public interface AlquilerDetalleDAO {

    int insert(Connection conn, AlquilerDetalle detalle) throws SQLException;

    /** Incluye cliente, videojuego, tarifa semanal y código de la clave (JOIN). */
    Optional<AlquilerDetalle> findById(Connection conn, int id) throws SQLException;

    /** RN-01: alquileres que ocupan cupo (ACTIVO o SUSPENDIDO). */
    int contarAlquileresVigentes(Connection conn, int clienteId) throws SQLException;

    /** RN-06: ya tiene una compra o un alquiler vigente de ese título. */
    boolean tieneLicenciaVigente(Connection conn, int clienteId, int videojuegoId) throws SQLException;

    /**
     * Extensión (prórroga o reactivación): cambia fecha, recargo y estado y suma 1 a
     * "renovaciones", SOLO si la licencia sigue en el estado esperado y aún le queda
     * extensión (CL-02: evita aplicar dos veces el mismo pago).
     */
    boolean aplicarExtension(Connection conn, int id, EstadoLicencia estadoEsperado,
                               LocalDateTime nuevaFecha, BigDecimal recargo, EstadoLicencia nuevoEstado) throws SQLException;

    /** RN-02: pasa a SUSPENDIDO los alquileres ACTIVO vencidos que aún podían extenderse (una sola sentencia). */
    int suspenderVencidos(Connection conn, LocalDateTime ahora) throws SQLException;

    /** RN-03: alquileres con extensión disponible cuyo vencimiento es anterior a la fecha dada (ahora - 3 días). */
    List<AlquilerDetalle> findParaRevocar(Connection conn, LocalDateTime vencidosAntesDe) throws SQLException;

    /** Alquileres vencidos que ya usaron su extensión: terminan al caducar (sin cortesía ni sanción). */
    List<AlquilerDetalle> findTerminados(Connection conn, LocalDateTime ahora) throws SQLException;

    boolean revocar(Connection conn, int id) throws SQLException;
}
