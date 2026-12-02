package com.pablo.gamestore.security;

import com.pablo.gamestore.model.Cliente;
import com.pablo.gamestore.model.UsuarioSistema;

/**
 * Usuario autenticado en esta ejecución de la aplicación (solo en memoria).
 * Sirve para el control de acceso por roles (RF-10).
 */
public final class SessionContext {

    private static Cliente clienteActual;
    private static UsuarioSistema adminActual;

    private SessionContext() {
    }

    public static void iniciarCliente(Cliente cliente) {
        clienteActual = cliente;
        adminActual = null;
    }

    public static void iniciarAdmin(UsuarioSistema admin) {
        adminActual = admin;
        clienteActual = null;
    }

    public static void cerrar() {
        clienteActual = null;
        adminActual = null;
    }

    public static boolean esAdmin() {
        return adminActual != null;
    }

    public static boolean esCliente() {
        return clienteActual != null;
    }

    public static Cliente getCliente() {
        return clienteActual;
    }

    public static UsuarioSistema getAdmin() {
        return adminActual;
    }

    /** RF-10: lanza AccesoDenegadoException si quien llama no es administrador. */
    public static void exigirAdmin() {
        if (!esAdmin()) {
            throw new AccesoDenegadoException("Operación reservada al administrador.");
        }
    }
}
