package com.pablo.gamestore.persistence;

/**
 * Error técnico de acceso a datos (fallo SQL, conexión caída...).
 *
 * Envuelve a SQLException para que la capa de servicios no dependa de JDBC
 * y para que un fallo nunca pase desapercibido: antes los DAO hacían
 * System.err.println y devolvían false, y la transacción seguía y hacía commit.
 */
public class DataAccessException extends RuntimeException {

    public DataAccessException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
