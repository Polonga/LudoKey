package com.pablo.gamestore.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pruebas unitarias de RN-02, RN-03 y del semáforo (RNF-06) con fechas fijas. */
class AlquilerDetalleTest {

    private static final LocalDateTime LIMITE = LocalDateTime.of(2026, 3, 10, 12, 0);

    private static AlquilerDetalle alquiler() {
        return new AlquilerDetalle(1, 1, LIMITE);
    }

    @Test
    void enPlazoNoHayDemoraNiRecargo() {
        AlquilerDetalle a = alquiler();
        LocalDateTime ahora = LIMITE.minusDays(5);
        assertEquals(0, a.diasDemora(ahora));
        assertEquals(0, BigDecimal.ZERO.compareTo(a.calcularPenalizacion(ahora)));
        assertEquals(Semaforo.VERDE, a.semaforo(ahora));
    }

    @Test
    void conDosDiasOMenosElSemaforoEsNaranja() {
        assertEquals(Semaforo.NARANJA, alquiler().semaforo(LIMITE.minusHours(30)));
        assertEquals(Semaforo.NARANJA, alquiler().semaforo(LIMITE.minusMinutes(10)));
    }

    @Test
    void cadaDiaEmpezadoDeRetrasoCuentaComoUnDia() {
        AlquilerDetalle a = alquiler();
        assertEquals(1, a.diasDemora(LIMITE.plusHours(1)));
        assertEquals(2, a.diasDemora(LIMITE.plusHours(25)));
        assertEquals(new BigDecimal("3.00"), a.calcularPenalizacion(LIMITE.plusHours(25)));
        assertEquals(Semaforo.ROJO, a.semaforo(LIMITE.plusHours(1)));
    }

    @Test
    void cortesiaDeTresDiasYRevocacionDespues() {
        AlquilerDetalle a = alquiler();
        assertTrue(a.estaVencido(LIMITE.plusDays(3)));
        assertFalse(a.superaPeriodoCortesia(LIMITE.plusDays(3)));    // Justo 72 h: aún se puede reactivar
        assertTrue(a.superaPeriodoCortesia(LIMITE.plusDays(3).plusMinutes(1))); // Más de 3 días: RN-03
    }

    @Test
    void semaforoVerdeNaranjaYRojo() {
        AlquilerDetalle a = alquiler();
        assertEquals(Semaforo.VERDE, a.semaforo(LIMITE.minusDays(3)));
        assertEquals(Semaforo.NARANJA, a.semaforo(LIMITE.minusDays(2)));  // 48 h justas: ya es "vence pronto"
        assertEquals(Semaforo.ROJO, a.semaforo(LIMITE.plusHours(1)));
    }

    // ------------------------------------------------------------------
    // Casos límite añadidos en la entrega 3
    // ------------------------------------------------------------------

    @Test
    void laVentanaDeExtensionSeAbreJustoTresDiasAntes() {
        AlquilerDetalle a = alquiler();
        assertFalse(a.estaEnVentanaExtension(LIMITE.minusDays(3).minusSeconds(1)), "Un segundo antes: todavía no");
        assertTrue(a.estaEnVentanaExtension(LIMITE.minusDays(3)), "Justo 3 días antes: ya se puede");
        assertTrue(a.estaEnVentanaExtension(LIMITE), "En el último instante del plazo también");
        assertFalse(a.estaEnVentanaExtension(LIMITE.plusSeconds(1)), "Vencido: hay que reactivar, no extender");
    }

    @Test
    void soloSePermiteUnaExtension() {
        AlquilerDetalle a = alquiler();
        assertTrue(a.puedeRenovarse());
        a.setRenovaciones(1);
        assertFalse(a.puedeRenovarse());
    }

    @Test
    void justoEnLaFechaLimiteNoEstaVencido() {
        AlquilerDetalle a = alquiler();
        assertFalse(a.estaVencido(LIMITE));
        assertEquals(0, a.diasDemora(LIMITE));
        assertTrue(a.estaVencido(LIMITE.plusSeconds(1)));
        assertEquals(1, a.diasDemora(LIMITE.plusSeconds(1)), "Cualquier retraso cuenta ya como un día");
    }

    @Test
    void sinFechaLimiteNoHayDemoraNiTiempoRestante() {
        AlquilerDetalle a = new AlquilerDetalle(1, 1, null);
        assertFalse(a.estaVencido(LIMITE));
        assertEquals(java.time.Duration.ZERO, a.tiempoRestante(LIMITE));
    }

    @Test
    void unaLicenciaSuspendidaSeVeEnRojoAunqueLeQuedeTiempo() {
        AlquilerDetalle a = alquiler();
        a.setEstadoLicencia(EstadoLicencia.SUSPENDIDO);
        assertEquals(Semaforo.ROJO, a.semaforo(LIMITE.minusDays(5)));
    }
}
