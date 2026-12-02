package com.pablo.gamestore.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** RNF-01 (BCrypt) y política de contraseñas fuertes en el registro. */
class PasswordTest {

    @Test
    void bcryptNoGuardaTextoClaroYUsaSaltDistinto() {
        String h1 = PasswordUtil.hash("Secreta#2026");
        String h2 = PasswordUtil.hash("Secreta#2026");
        assertFalse(h1.contains("Secreta"));
        assertNotEquals(h1, h2); // Salt aleatorio
        assertTrue(PasswordUtil.coincide("Secreta#2026", h1));
        assertFalse(PasswordUtil.coincide("secreta#2026", h1));
    }

    @Test
    void politicaExigeMayusculaMinusculaNumeroYSimbolo() {
        assertFalse(PasswordPolicy.incumplimientos("password").isEmpty());
        assertFalse(PasswordPolicy.incumplimientos("Password1").isEmpty()); // Falta símbolo
        assertFalse(PasswordPolicy.incumplimientos("P@1a").isEmpty());      // Demasiado corta
        assertTrue(PasswordPolicy.incumplimientos("Jugador#2026").isEmpty());
    }
}
