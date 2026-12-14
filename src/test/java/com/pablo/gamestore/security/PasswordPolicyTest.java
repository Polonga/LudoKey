package com.pablo.gamestore.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Casos límite de la política de contraseñas (registro, CL-03) y de PasswordUtil. */
class PasswordPolicyTest {

    @Test
    @DisplayName("Límite de longitud: 7 caracteres no bastan, 8 sí")
    void limiteDeLongitud() {
        assertEquals(List.of("al menos 8 caracteres"), PasswordPolicy.incumplimientos("Ab1#xyz"));
        assertTrue(PasswordPolicy.incumplimientos("Ab1#xyzw").isEmpty());
    }

    @ParameterizedTest(name = "\"{0}\" incumple: {1}")
    @CsvSource(delimiter = '|', value = {
            "abcdefg1#   | una mayúscula",
            "ABCDEFG1#   | una minúscula",
            "Abcdefgh#   | un número",
            "Abcdefgh1   | un símbolo (p. ej. ! ? @ # .)",
            "'Abc def1#' | sin espacios"})
    void cadaRequisitoSeInformaPorSeparado(String password, String requisito) {
        List<String> fallos = PasswordPolicy.incumplimientos(password);
        assertEquals(List.of(requisito), fallos);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void contrasenaNulaOVaciaIncumpleTodo(String password) {
        assertEquals(5, PasswordPolicy.incumplimientos(password).size());
    }

    @Test
    void noSePuedeHashearUnaContrasenaVacia() {
        assertThrows(IllegalArgumentException.class, () -> PasswordUtil.hash(""));
        assertThrows(IllegalArgumentException.class, () -> PasswordUtil.hash(null));
    }

    @Test
    void unHashManipuladoONuloNoValidaNiLanzaExcepcion() {
        assertFalse(PasswordUtil.coincide("Segura#2026", "no-es-un-hash-bcrypt"));
        assertFalse(PasswordUtil.coincide("Segura#2026", null));
        assertFalse(PasswordUtil.coincide(null, PasswordUtil.hash("Segura#2026")));
    }
}
