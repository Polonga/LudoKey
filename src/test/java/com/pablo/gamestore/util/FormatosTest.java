package com.pablo.gamestore.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Formatos en español que se muestran al cliente (importes, fechas y tiempo restante del semáforo). */
class FormatosTest {

    @Test
    void eurosEnFormatoEspanolYNuloComoCero() {
        // NumberFormat usa un espacio duro (U+00A0) antes del símbolo €
        assertEquals("29,99 €", Formatos.euros(new BigDecimal("29.99")).replace('\u00A0', ' '));
        assertEquals("0,00 €", Formatos.euros(null).replace('\u00A0', ' '));
        assertTrue(Formatos.euros(new BigDecimal("1234.5")).startsWith("1"));
    }

    @Test
    void fechaHoraYNulo() {
        assertEquals("05/12/2026 18:30", Formatos.fechaHora(LocalDateTime.of(2026, 12, 5, 18, 30)));
        assertEquals("-", Formatos.fechaHora(null));
    }

    @ParameterizedTest(name = "{0} minutos → \"{1}\"")
    @CsvSource({
            "0, 0 h",            // Límite: ya vencido
            "-30, 0 h",          // Negativo: nunca se muestra tiempo negativo
            "59, 0 h 59 min",
            "440, 7 h 20 min",
            "1440, 1 d 0 h",     // Justo un día
            "7380, 5 d 3 h"})
    void duracionDelContador(long minutos, String esperado) {
        assertEquals(esperado, Formatos.duracion(Duration.ofMinutes(minutos)));
    }

    @Test
    void duracionNulaEsCero() {
        assertEquals("0 h", Formatos.duracion(null));
    }
}
