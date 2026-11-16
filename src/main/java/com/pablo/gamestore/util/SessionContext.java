package com.pablo.gamestore.util;

import com.pablo.gamestore.model.Cliente;
import com.pablo.gamestore.model.UsuarioSistema;

/**
 * Gestor del contexto de sesión en memoria para el usuario actualmente autenticado.
 */
public class SessionContext {
    private static Cliente currentCliente;
    private static UsuarioSistema currentAdmin;

    private SessionContext() {}

    public static void loginCliente(Cliente cliente) {
        currentCliente = cliente;
        currentAdmin = null;
    }

    public static void loginAdmin(UsuarioSistema admin) {
        currentAdmin = admin;
        currentCliente = null;
    }

    public static void logout() {
        currentCliente = null;
        currentAdmin = null;
    }

    public static boolean isLoggedIn() {
        return currentCliente != null || currentAdmin != null;
    }

    public static boolean isAdmin() {
        return currentAdmin != null;
    }

    public static boolean isCliente() {
        return currentCliente != null;
    }

    public static Cliente getCurrentCliente() {
        return currentCliente;
    }

    public static UsuarioSistema getCurrentAdmin() {
        return currentAdmin;
    }

    public static String getCurrentUsername() {
        if (currentCliente != null) return currentCliente.getUsername();
        if (currentAdmin != null) return currentAdmin.getUsername();
        return "Invitado";
    }
}
