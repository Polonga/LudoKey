package com.pablo.gamestore.util;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Formato en español de importes y fechas (29,99 € · 05/12/2026 18:30).
 */
public final class Formatos {

    private static final Locale ES = Locale.of("es", "ES");
    private static final DateTimeFormatter FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private Formatos() {
    }

    public static String euros(BigDecimal importe) {
        NumberFormat nf = NumberFormat.getCurrencyInstance(ES);
        return nf.format(importe == null ? BigDecimal.ZERO : importe);
    }

    public static String fechaHora(LocalDateTime fecha) {
        return fecha == null ? "-" : fecha.format(FECHA_HORA);
    }

    /** "5 d 3 h", "7 h 20 min"... para el contador de tiempo restante. */
    public static String duracion(Duration d) {
        if (d == null || d.isNegative() || d.isZero()) {
            return "0 h";
        }
        long dias = d.toDays();
        long horas = d.minusDays(dias).toHours();
        if (dias > 0) {
            return dias + " d " + horas + " h";
        }
        long minutos = d.minusHours(d.toHours()).toMinutes();
        return d.toHours() + " h " + minutos + " min";
    }
}
