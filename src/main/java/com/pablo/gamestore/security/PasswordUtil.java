package com.pablo.gamestore.security;

import org.mindrot.jbcrypt.BCrypt;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HexFormat;
import java.util.List;

/**
 * Hashing de contraseñas con BCrypt (RNF-01).
 * BCrypt genera un salt aleatorio por contraseña y es lento a propósito,
 * lo que dificulta los ataques de fuerza bruta si alguien roba la BBDD.
 */
public final class PasswordUtil {

    /** Coste 2^12 iteraciones: ~0,2 s por hash en un PC actual. */
    private static final int COSTE = 12;

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String MAYUSCULAS = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String MINUSCULAS = "abcdefghijkmnpqrstuvwxyz";
    private static final String NUMEROS = "23456789";
    private static final String SIMBOLOS = "#$%&*+-=?@_";

    /**
     * Hash ficticio con el que se compara cuando el usuario no existe, para que el login
     * tarde lo mismo exista o no (auditoría SEC-06: evita enumerar usuarios por tiempo).
     */
    private static final String HASH_FICTICIO = BCrypt.hashpw("usuario-inexistente", BCrypt.gensalt(COSTE));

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

    /** Gasta el mismo tiempo que una comprobación real (siempre devuelve false). */
    public static boolean comprobacionFicticia(String passwordPlano) {
        coincide(passwordPlano == null ? "" : passwordPlano, HASH_FICTICIO);
        return false;
    }

    /**
     * Contraseña aleatoria que cumple la política (mayúscula, minúscula, número y símbolo).
     * Se usa para las cuentas iniciales cuando no se configura ninguna en el .env (SEC-01).
     */
    public static String generarAleatoria(int longitud) {
        if (longitud < PasswordPolicy.LONGITUD_MINIMA || longitud > PasswordPolicy.LONGITUD_MAXIMA) {
            throw new IllegalArgumentException("Longitud fuera de la política de contraseñas");
        }
        List<Character> letras = new ArrayList<>();
        letras.add(aleatorio(MAYUSCULAS));
        letras.add(aleatorio(MINUSCULAS));
        letras.add(aleatorio(NUMEROS));
        letras.add(aleatorio(SIMBOLOS));
        String todos = MAYUSCULAS + MINUSCULAS + NUMEROS + SIMBOLOS;
        while (letras.size() < longitud) {
            letras.add(aleatorio(todos));
        }
        Collections.shuffle(letras, RANDOM);
        StringBuilder sb = new StringBuilder(longitud);
        letras.forEach(sb::append);
        return sb.toString();
    }

    /** Token aleatorio de 256 bits (perfiles guardados), en hexadecimal. */
    public static String generarToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    /**
     * SHA-256 de un token. Para tokens aleatorios de 256 bits basta un hash rápido
     * (no se pueden adivinar por fuerza bruta); en la BBDD nunca se guarda el token en claro.
     */
    public static String sha256(String texto) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible en esta JVM", e);
        }
    }

    private static char aleatorio(String alfabeto) {
        return alfabeto.charAt(RANDOM.nextInt(alfabeto.length()));
    }
}
