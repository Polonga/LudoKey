package com.pablo.gamestore.security;

import java.util.ArrayList;
import java.util.List;

/**
 * Política de contraseñas para los registros nuevos.
 * (Las cuentas de prueba ya creadas no se ven afectadas.)
 */
public final class PasswordPolicy {

    public static final int LONGITUD_MINIMA = 8;
    public static final String DESCRIPCION =
            "Mínimo 8 caracteres, con mayúscula, minúscula, número y símbolo.";

    private PasswordPolicy() {
    }

    /** Devuelve la lista de requisitos que NO cumple la contraseña (vacía si es válida). */
    public static List<String> incumplimientos(String password) {
        List<String> fallos = new ArrayList<>();
        if (password == null || password.length() < LONGITUD_MINIMA) {
            fallos.add("al menos " + LONGITUD_MINIMA + " caracteres");
        }
        String p = password == null ? "" : password;
        if (p.chars().noneMatch(Character::isUpperCase)) {
            fallos.add("una mayúscula");
        }
        if (p.chars().noneMatch(Character::isLowerCase)) {
            fallos.add("una minúscula");
        }
        if (p.chars().noneMatch(Character::isDigit)) {
            fallos.add("un número");
        }
        if (p.chars().allMatch(Character::isLetterOrDigit)) {
            fallos.add("un símbolo (p. ej. ! ? @ # .)");
        }
        if (p.chars().anyMatch(Character::isWhitespace)) {
            fallos.add("sin espacios");
        }
        return fallos;
    }
}
