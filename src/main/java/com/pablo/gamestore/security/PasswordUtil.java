package com.pablo.gamestore.security;

import org.mindrot.jbcrypt.BCrypt;

/**
 * Hashing de contraseñas con BCrypt (RNF-01).
 * BCrypt genera un salt aleatorio por contraseña y es lento a propósito,
 * lo que dificulta los ataques de fuerza bruta si alguien roba la BBDD.
 */
public final class PasswordUtil {

    /** Coste 2^12 iteraciones: ~0,2 s por hash en un PC actual. */
    private static final int COSTE = 12;

    private PasswordUtil() {
    }

    public static String hash(String passwordPlano) {
        if (passwordPlano == null || passwordPlano.isEmpty()) {
            throw new IllegalArgumentException("La contraseña no puede estar vacía");
        }
        return BCrypt.hashpw(passwordPlano, BCrypt.gensalt(COSTE));
    }

    public static boolean coincide(String passwordPlano, String hashGuardado) {
        if (passwordPlano == null || hashGuardado == null) {
            return false;
        }
        try {
            return BCrypt.checkpw(passwordPlano, hashGuardado);
        } catch (IllegalArgumentException e) {
            return false; // Hash con formato no válido
        }
    }
}
