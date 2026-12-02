package com.pablo.gamestore.service;

/**
 * Resultado de una operación de negocio: éxito o error, mensaje para el usuario
 * y, opcionalmente, el dato producido. Así la interfaz nunca recibe excepciones.
 */
public final class OperationResult<T> {

    private final boolean exito;
    private final String mensaje;
    private final T dato;

    private OperationResult(boolean exito, String mensaje, T dato) {
        this.exito = exito;
        this.mensaje = mensaje;
        this.dato = dato;
    }

    public static <T> OperationResult<T> ok(String mensaje, T dato) {
        return new OperationResult<>(true, mensaje, dato);
    }

    public static <T> OperationResult<T> ok(String mensaje) {
        return new OperationResult<>(true, mensaje, null);
    }

    public static <T> OperationResult<T> error(String mensaje) {
        return new OperationResult<>(false, mensaje, null);
    }

    public boolean isSuccess() {
        return exito;
    }

    public String getMessage() {
        return mensaje;
    }

    public T getData() {
        return dato;
    }
}
