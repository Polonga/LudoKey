package com.pablo.gamestore.dto;

import java.math.BigDecimal;

/**
 * Desglose de un cobro: lo que ve el cliente en el diálogo de confirmación
 * y lo que se guarda como total de la transacción.
 *
 * @param subtotal        precio base (compra o semanas × tarifa)
 * @param recargo         recargo por demora (RN-02), 0 si no aplica
 * @param descuento       descuento por canje de puntos (RN-05), 0 si no se canjea
 * @param total           subtotal + recargo − descuento (nunca negativo)
 * @param puntosCanjeados puntos que se restan al cliente
 * @param puntosGanados   1 punto por cada euro entero pagado (RN-05)
 */
public record ImporteDTO(BigDecimal subtotal, BigDecimal recargo, BigDecimal descuento,
                         BigDecimal total, int puntosCanjeados, int puntosGanados) {
}
