package com.pablo.gamestore.service;

import com.pablo.gamestore.dto.ImporteDTO;
import com.pablo.gamestore.model.ReglasNegocio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * Cálculos de importes, puntos y fechas (RN-02 y RN-05).
 *
 * Refactorización: antes este cálculo estaba copiado en comprarVideojuego(),
 * alquilarVideojuego() y otra vez en los diálogos del controlador. Ahora hay
 * una sola implementación, sin acceso a BBDD, fácil de probar con tests.
 */
public final class CalculadoraImportes {

    private CalculadoraImportes() {
    }

    /**
     * @param subtotal          precio base
     * @param recargo           recargo por demora (0 si no aplica)
     * @param canjearPuntos     el cliente quiere canjear 100 puntos
     * @param puntosDisponibles saldo actual del cliente
     */
    public static ImporteDTO calcular(BigDecimal subtotal, BigDecimal recargo,
                                      boolean canjearPuntos, int puntosDisponibles) {
        BigDecimal bruto = subtotal.add(recargo);
        BigDecimal descuento = BigDecimal.ZERO;
        int puntosCanjeados = 0;

        if (canjearPuntos) {
            if (puntosDisponibles < ReglasNegocio.PUNTOS_POR_CANJE) {
                throw new BusinessException("Necesitas " + ReglasNegocio.PUNTOS_POR_CANJE
                        + " puntos para canjear el descuento (tienes " + puntosDisponibles + ").");
            }
            descuento = ReglasNegocio.DESCUENTO_POR_CANJE.min(bruto); // El total nunca es negativo
            puntosCanjeados = ReglasNegocio.PUNTOS_POR_CANJE;
        }

        BigDecimal total = bruto.subtract(descuento).setScale(2, RoundingMode.HALF_UP);
        int puntosGanados = total.setScale(0, RoundingMode.FLOOR).intValue(); // 1 punto por euro gastado
        return new ImporteDTO(subtotal.setScale(2, RoundingMode.HALF_UP), recargo.setScale(2, RoundingMode.HALF_UP),
                descuento.setScale(2, RoundingMode.HALF_UP), total, puntosCanjeados, puntosGanados);
    }

    /** Subtotal de un alquiler: tarifa semanal × semanas. */
    public static BigDecimal precioSemanas(BigDecimal tarifaSemanal, int semanas) {
        return tarifaSemanal.multiply(BigDecimal.valueOf(semanas));
    }

    /** RN-02: cada semana son 7 días naturales exactos. */
    public static LocalDateTime sumarSemanas(LocalDateTime desde, int semanas) {
        return desde.plusDays((long) semanas * ReglasNegocio.DIAS_POR_SEMANA);
    }

    public static void validarSemanas(int semanas) {
        if (semanas < 1 || semanas > ReglasNegocio.MAX_SEMANAS_POR_OPERACION) {
            throw new BusinessException("El número de semanas debe estar entre 1 y "
                    + ReglasNegocio.MAX_SEMANAS_POR_OPERACION + ".");
        }
    }
}
