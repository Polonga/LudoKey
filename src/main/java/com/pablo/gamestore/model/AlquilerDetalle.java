package com.pablo.gamestore.model;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Entidad satélite de detalle para transacciones de alquiler temporal.
 * Custodia el ciclo de vida de la licencia, cómputo de mora y estado del semáforo.
 */
public class AlquilerDetalle {
    public static final BigDecimal RECARGO_POR_DIA = new BigDecimal("1.50");
    public static final int DIAS_CORTESIA = 3;

    private int id;
    private int transaccionId;
    private int claveDigitalId;
    private LocalDateTime fechaLimite;
    private BigDecimal recargoDemora;
    private EstadoLicencia estadoLicencia;

    // Campos auxiliares para UI y consultas consolidadas
    private String codigoActivacion;
    private String tituloVideojuego;
    private int videojuegoId;

    public AlquilerDetalle() {
        this.recargoDemora = BigDecimal.ZERO;
        this.estadoLicencia = EstadoLicencia.ACTIVO;
    }

    public AlquilerDetalle(int id, int transaccionId, int claveDigitalId, LocalDateTime fechaLimite,
                           BigDecimal recargoDemora, EstadoLicencia estadoLicencia) {
        this.id = id;
        this.transaccionId = transaccionId;
        this.claveDigitalId = claveDigitalId;
        this.fechaLimite = fechaLimite;
        this.recargoDemora = recargoDemora != null ? recargoDemora : BigDecimal.ZERO;
        this.estadoLicencia = estadoLicencia;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getTransaccionId() { return transaccionId; }
    public void setTransaccionId(int transaccionId) { this.transaccionId = transaccionId; }

    public int getClaveDigitalId() { return claveDigitalId; }
    public void setClaveDigitalId(int claveDigitalId) { this.claveDigitalId = claveDigitalId; }

    public LocalDateTime getFechaLimite() { return fechaLimite; }
    public void setFechaLimite(LocalDateTime fechaLimite) { this.fechaLimite = fechaLimite; }

    public BigDecimal getRecargoDemora() { return recargoDemora; }
    public void setRecargoDemora(BigDecimal recargoDemora) { this.recargoDemora = recargoDemora; }

    public EstadoLicencia getEstadoLicencia() { return estadoLicencia; }
    public void setEstadoLicencia(EstadoLicencia estadoLicencia) { this.estadoLicencia = estadoLicencia; }

    public String getCodigoActivacion() { return codigoActivacion; }
    public void setCodigoActivacion(String codigoActivacion) { this.codigoActivacion = codigoActivacion; }

    public String getTituloVideojuego() { return tituloVideojuego; }
    public void setTituloVideojuego(String tituloVideojuego) { this.tituloVideojuego = tituloVideojuego; }

    public int getVideojuegoId() { return videojuegoId; }
    public void setVideojuegoId(int videojuegoId) { this.videojuegoId = videojuegoId; }

    /**
     * Calcula los días restantes hasta la fecha límite.
     * Si es negativo, indica los días de retraso.
     */
    public long getDiasRestantes() {
        if (fechaLimite == null) return 0;
        return Duration.between(LocalDateTime.now(), fechaLimite).toDays();
    }

    /**
     * Calcula los días naturales transcurridos fuera de plazo.
     */
    public long getDiasDemora() {
        if (fechaLimite == null) return 0;
        LocalDateTime ahora = LocalDateTime.now();
        if (ahora.isAfter(fechaLimite)) {
            long dias = Duration.between(fechaLimite, ahora).toDays();
            // Si pasaron algunas horas pero no 24h, cuenta como 1 día de mora
            return Math.max(1, dias);
        }
        return 0;
    }

    /**
     * Regla RN-02: 1,50 € por cada día natural transcurrido fuera de plazo.
     */
    public BigDecimal calcularPenalizacion() {
        long dias = getDiasDemora();
        if (dias > 0) {
            return RECARGO_POR_DIA.multiply(BigDecimal.valueOf(dias));
        }
        return BigDecimal.ZERO;
    }

    /**
     * Verifica si se encuentra dentro de los 3 días de cortesía tras vencer (RN-02 y RN-03).
     */
    public boolean estaEnPeriodoCortesia() {
        long dias = getDiasDemora();
        return dias > 0 && dias <= DIAS_CORTESIA;
    }

    /**
     * Regla RN-03: Si transcurren más de 3 días de impago, debe revocarse.
     */
    public boolean debeRevocarse() {
        return getDiasDemora() > DIAS_CORTESIA;
    }

    /**
     * Regla RNF-06 / Diseño UI: Semáforo visual
     * - VERDE: > 2 días restantes
     * - NARANJA: 0 a 2 días restantes (último tramo)
     * - ROJO: Vencido / suspendido en periodo de cortesía
     */
    public String getSemaforoColor() {
        if (estadoLicencia == EstadoLicencia.REVOCADO) return "GRIS";
        if (estadoLicencia == EstadoLicencia.SUSPENDIDO || getDiasDemora() > 0) return "ROJO";
        long dias = getDiasRestantes();
        if (dias > 2) return "VERDE";
        return "NARANJA";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        AlquilerDetalle that = (AlquilerDetalle) o;
        return id == that.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
