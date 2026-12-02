package com.pablo.gamestore.security;

/** Se lanza cuando un usuario intenta usar una función que su rol no permite (RF-10). */
public class AccesoDenegadoException extends RuntimeException {

    public AccesoDenegadoException(String mensaje) {
        super(mensaje);
    }
}
