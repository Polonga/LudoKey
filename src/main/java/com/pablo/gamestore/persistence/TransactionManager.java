package com.pablo.gamestore.persistence;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Punto único donde se abren conexiones y se controlan las transacciones JDBC
 * (RNF-03 Integridad ACID, CL-05 Cierre inesperado).
 *
 * Reparto de responsabilidades:
 *  - El SERVICIO decide qué operaciones forman una unidad atómica y llama a
 *    {@link #enTransaccion(OperacionSql)}.
 *  - El DAO solo ejecuta SQL sobre la conexión que recibe; nunca hace commit ni rollback.
 *
 * Si cualquier paso lanza una excepción (SQL o de negocio) se hace rollback de TODO,
 * de modo que no quedan claves bloqueadas ni cobros sin licencia.
 */
public final class TransactionManager {

    /** Trabajo que se ejecuta con una conexión abierta. */
    @FunctionalInterface
    public interface OperacionSql<T> {
        T ejecutar(Connection conn) throws SQLException;
    }

    private TransactionManager() {
    }

    /** Ejecuta consultas de solo lectura (auto-commit activado). */
    public static <T> T lectura(OperacionSql<T> operacion) {
        try (Connection conn = DatabaseConnection.getConnection()) {
            return operacion.ejecutar(conn);
        } catch (SQLException e) {
            throw new DataAccessException("Error de base de datos: " + e.getMessage(), e);
        }
    }

    /**
     * Ejecuta varias operaciones como una única transacción atómica:
     * setAutoCommit(false) → operaciones → commit(); ante cualquier error → rollback().
     */
    public static <T> T enTransaccion(OperacionSql<T> operacion) {
        Connection conn = null;
        try {
            conn = DatabaseConnection.getConnection();
            conn.setAutoCommit(false);
            T resultado = operacion.ejecutar(conn);
            conn.commit();
            return resultado;
        } catch (SQLException e) {
            rollback(conn);
            throw new DataAccessException("Error de base de datos: " + e.getMessage(), e);
        } catch (RuntimeException e) {
            // Incluye BusinessException: una regla de negocio incumplida también deshace la transacción
            rollback(conn);
            throw e;
        } finally {
            cerrar(conn);
        }
    }

    private static void rollback(Connection conn) {
        if (conn == null) {
            return;
        }
        try {
            conn.rollback();
        } catch (SQLException ignored) {
            // La conexión ya está rota; el pool la descartará
        }
    }

    private static void cerrar(Connection conn) {
        if (conn == null) {
            return;
        }
        try {
            conn.setAutoCommit(true); // Se devuelve al pool en su estado normal
            conn.close();
        } catch (SQLException ignored) {
            // Nada más que hacer
        }
    }
}
