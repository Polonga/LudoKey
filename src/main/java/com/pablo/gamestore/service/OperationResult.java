package com.pablo.gamestore.service;

/**
 * Encapsula el resultado de cualquier operación de negocio,
 * permitiendo devolver estado de éxito, mensaje descriptivo y datos asociados.
 */
public class OperationResult<T> {
    private final boolean success;
    private final String message;
    private final T data;

    private OperationResult(boolean success, String message, T data) {
        this.success = success;
        this.message = message;
        this.data = data;
    }

    public static <T> OperationResult<T> ok(String message, T data) {
        return new OperationResult<>(true, message, data);
    }

    public static <T> OperationResult<T> ok(String message) {
        return new OperationResult<>(true, message, null);
    }

    public static <T> OperationResult<T> error(String message) {
        return new OperationResult<>(false, message, null);
    }

    public boolean isSuccess() {
        return success;
    }

    public String getMessage() {
        return message;
    }

    public T getData() {
        return data;
    }
}
