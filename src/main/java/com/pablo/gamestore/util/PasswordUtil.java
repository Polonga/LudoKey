package com.pablo.gamestore.util;

import org.mindrot.jbcrypt.BCrypt;

/**
 * Utilidad criptográfica para el almacenamiento seguro de contraseñas
 * mediante algoritmo unidireccional BCrypt con salting automático (RNF-01).
 */
public class PasswordUtil {

    private PasswordUtil() {
    }

    /**
     * Genera un hash seguro con salting a partir de una contraseña en texto plano.
     */
    public static String hashPassword(String plainPassword) {
        if (plainPassword == null || plainPassword.isEmpty()) {
            throw new IllegalArgumentException("La contraseña no puede ser nula o vacía");
        }
        return BCrypt.hashpw(plainPassword, BCrypt.gensalt(10));
    }

    /**
     * Verifica si una contraseña en texto plano coincide con el hash almacenado.
     */
    public static boolean checkPassword(String plainPassword, String hashedPassword) {
        if (plainPassword == null || hashedPassword == null) {
            return false;
        }
        try {
            return BCrypt.checkpw(plainPassword, hashedPassword);
        } catch (IllegalArgumentException e) {
            System.err.println("[PasswordUtil] Formato de hash no válido: " + e.getMessage());
            return false;
        }
    }
}
