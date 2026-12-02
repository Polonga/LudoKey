package com.pablo.gamestore.service;

/**
 * Una regla de negocio impide la operación (cupo de alquileres, sin stock, título duplicado...).
 * Si se lanza dentro de una transacción, TransactionManager hace rollback automáticamente.
 * El mensaje se muestra tal cual al usuario.
 */
public class BusinessException extends RuntimeException {

    public BusinessException(String mensaje) {
        super(mensaje);
    }
}
