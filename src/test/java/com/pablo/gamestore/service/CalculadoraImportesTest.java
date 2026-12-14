package com.pablo.gamestore.service;

import com.pablo.gamestore.dto.ImporteDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Pruebas unitarias (sin BBDD) de los cálculos de RN-02 y RN-05. */
class CalculadoraImportesTest {

    @Test
    void sinCanjeSumaUnPuntoPorEuroEntero() {
        ImporteDTO i = CalculadoraImportes.calcular(new BigDecimal("29.99"), BigDecimal.ZERO, false, 0);
        assertEquals(new BigDecimal("29.99"), i.total());
        assertEquals(29, i.puntosGanados());
        assertEquals(0, i.puntosCanjeados());
    }

    @Test
    void canjeDe100PuntosDescuenta5Euros() {
        ImporteDTO i = CalculadoraImportes.calcular(new BigDecimal("14.99"), BigDecimal.ZERO, true, 120);
        assertEquals(new BigDecimal("9.99"), i.total());
        assertEquals(100, i.puntosCanjeados());
        assertEquals(9, i.puntosGanados());
    }

    @Test
    void elDescuentoNuncaDejaElTotalEnNegativo() {
        ImporteDTO i = CalculadoraImportes.calcular(new BigDecimal("3.00"), BigDecimal.ZERO, true, 100);
        assertEquals(new BigDecimal("0.00"), i.total());
        assertEquals(new BigDecimal("3.00"), i.descuento());
    }

    @Test
    void noSePuedeCanjearSinPuntosSuficientes() {
        assertThrows(BusinessException.class,
                () -> CalculadoraImportes.calcular(BigDecimal.TEN, BigDecimal.ZERO, true, 99));
    }

    @Test
    void elRecargoSeSumaALaTarifa() {
        // RN-02: 1 semana a 4,50 € + 2 días de retraso × 1,50 €
        ImporteDTO i = CalculadoraImportes.calcular(new BigDecimal("4.50"), new BigDecimal("3.00"), false, 0);
        assertEquals(new BigDecimal("7.50"), i.total());
    }

    @Test
    void cadaSemanaSonSieteDiasNaturales() {
        LocalDateTime inicio = LocalDateTime.of(2026, 1, 1, 10, 0);
        assertEquals(LocalDateTime.of(2026, 1, 22, 10, 0), CalculadoraImportes.sumarSemanas(inicio, 3));
        assertEquals(new BigDecimal("13.50"), CalculadoraImportes.precioSemanas(new BigDecimal("4.50"), 3));
    }

    @Test
    void semanasFueraDeRangoSeRechazan() {
        assertThrows(BusinessException.class, () -> CalculadoraImportes.validarSemanas(0));
        assertThrows(BusinessException.class, () -> CalculadoraImportes.validarSemanas(3)); // Máximo 2 semanas
    }

    // ------------------------------------------------------------------
    // Casos límite añadidos en la entrega 3
    // ------------------------------------------------------------------

    @ParameterizedTest(name = "{0} semana(s) es un valor válido")
    @ValueSource(ints = {1, 2})
    void lasSemanasEnLosLimitesSeAceptan(int semanas) {
        assertDoesNotThrow(() -> CalculadoraImportes.validarSemanas(semanas));
    }

    @Test
    @DisplayName("Límite RN-05: con exactamente 100 puntos sí se puede canjear")
    void conExactamenteCienPuntosSePuedeCanjear() {
        ImporteDTO i = CalculadoraImportes.calcular(new BigDecimal("10.00"), BigDecimal.ZERO, true, 100);
        assertEquals(new BigDecimal("5.00"), i.total());
        assertEquals(100, i.puntosCanjeados());
    }

    @Test
    @DisplayName("Recargo y canje a la vez: el descuento se aplica sobre tarifa + recargo")
    void recargoYCanjeCombinados() {
        // 2 semanas a 4,50 € + 3 días de retraso (4,50 €) − 5 € de canje = 8,50 €
        ImporteDTO i = CalculadoraImportes.calcular(
                CalculadoraImportes.precioSemanas(new BigDecimal("4.50"), 2), new BigDecimal("4.50"), true, 250);
        assertEquals(new BigDecimal("8.50"), i.total());
        assertEquals(8, i.puntosGanados(), "Los puntos se calculan sobre lo realmente pagado");
    }

    @Test
    @DisplayName("Redondeo: el total siempre tiene 2 decimales (HALF_UP)")
    void elTotalSeRedondeaADosDecimales() {
        ImporteDTO i = CalculadoraImportes.calcular(new BigDecimal("3.335"), BigDecimal.ZERO, false, 0);
        assertEquals(new BigDecimal("3.34"), i.total());
        assertEquals(2, i.total().scale());
    }
}
