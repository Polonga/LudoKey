package com.pablo.gamestore.model;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Registro satélite (1:1) de una transacción de alquiler: fecha límite,
 * estado de la licencia y recargo por demora (apartado 6.10 y 6.12).
 *
 * Los cálculos reciben el instante "ahora" como parámetro para poder probarlos
 * con fechas concretas; las versiones sin parámetro usan la hora actual.
 */
public class AlquilerDetalle {

    private static final long MINUTOS_DIA = 24L * 60L;

    private int id;
    private final int transaccionId;
    private final int claveDigitalId;
    private LocalDateTime fechaLimite;
    private BigDecimal recargoDemora = BigDecimal.ZERO;
    private EstadoLicencia estadoLicencia = EstadoLicencia.ACTIVO;
    private int renovaciones; // Extensiones ya usadas (prórroga o reactivación)

    // Datos de otras tablas que se cargan con JOIN para no hacer consultas extra
    private int clienteId;
    private int videojuegoId;
    private BigDecimal precioAlquilerSemana;

    public AlquilerDetalle(int transaccionId, int claveDigitalId, LocalDateTime fechaLimite) {
        this.transaccionId = transaccionId;
        this.claveDigitalId = claveDigitalId;
        this.fechaLimite = fechaLimite;
    }

    // ------------------------------------------------------------------
    // Reglas RN-02 / RN-03
    // ------------------------------------------------------------------

    public boolean estaVencido(LocalDateTime ahora) {
        return fechaLimite != null && ahora.isAfter(fechaLimite);
    }

    /**
     * Días naturales de retraso (RN-02). Cada día empezado cuenta como uno:
     * 1 hora tarde = 1 día; 25 horas tarde = 2 días.
     */
    public long diasDemora(LocalDateTime ahora) {
        if (!estaVencido(ahora)) {
            return 0;
        }
        long minutos = Duration.between(fechaLimite, ahora).toMinutes();
        return Math.max(1, (minutos + MINUTOS_DIA - 1) / MINUTOS_DIA);
    }

    /** RN-02: 1,50 € por cada día natural de retraso. */
    public BigDecimal calcularPenalizacion(LocalDateTime ahora) {
        return ReglasNegocio.RECARGO_POR_DIA.multiply(BigDecimal.valueOf(diasDemora(ahora)));
    }

    /** RN-03: han pasado MÁS de 3 días (72 h) desde el vencimiento. */
    public boolean superaPeriodoCortesia(LocalDateTime ahora) {
        return estaVencido(ahora)
                && Duration.between(fechaLimite, ahora).compareTo(Duration.ofDays(ReglasNegocio.DIAS_CORTESIA)) > 0;
    }

    /** Le queda una extensión por usar (máximo 1 por alquiler). */
    public boolean puedeRenovarse() {
        return renovaciones < ReglasNegocio.MAX_RENOVACIONES;
    }

    /** Momento a partir del cual se puede pedir la extensión (3 días antes de caducar). */
    public LocalDateTime inicioVentanaExtension() {
        return fechaLimite.minusDays(ReglasNegocio.DIAS_ANTES_PARA_EXTENDER);
    }

    /** En plazo y con 3 días o menos restantes: se puede extender sin recargo. */
    public boolean estaEnVentanaExtension(LocalDateTime ahora) {
        return !estaVencido(ahora) && !ahora.isBefore(inicioVentanaExtension());
    }

    /** Tiempo que queda hasta la fecha límite (cero si ya ha vencido). */
    public Duration tiempoRestante(LocalDateTime ahora) {
        if (fechaLimite == null || estaVencido(ahora)) {
            return Duration.ZERO;
        }
        return Duration.between(ahora, fechaLimite);
    }

    /**
     * Color del semáforo de "Mi Biblioteca" (RNF-06). Las licencias revocadas no se
     * muestran en la biblioteca, así que no necesitan color propio.
     */
    public Semaforo semaforo(LocalDateTime ahora) {
        if (estadoLicencia == EstadoLicencia.SUSPENDIDO || estaVencido(ahora)) {
            return Semaforo.ROJO;
        }
        return tiempoRestante(ahora).toHours() > 48 ? Semaforo.VERDE : Semaforo.NARANJA;
    }

    // ------------------------------------------------------------------
    // Getters y setters
    // ------------------------------------------------------------------

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getTransaccionId() { return transaccionId; }

    public int getClaveDigitalId() { return claveDigitalId; }

    public LocalDateTime getFechaLimite() { return fechaLimite; }
    public void setFechaLimite(LocalDateTime fechaLimite) { this.fechaLimite = fechaLimite; }

    public BigDecimal getRecargoDemora() { return recargoDemora; }
    public void setRecargoDemora(BigDecimal recargoDemora) {
        this.recargoDemora = recargoDemora != null ? recargoDemora : BigDecimal.ZERO;
    }

    public EstadoLicencia getEstadoLicencia() { return estadoLicencia; }
    public void setEstadoLicencia(EstadoLicencia estadoLicencia) { this.estadoLicencia = estadoLicencia; }

    public void setRenovaciones(int renovaciones) { this.renovaciones = renovaciones; }

    public int getClienteId() { return clienteId; }
    public void setClienteId(int clienteId) { this.clienteId = clienteId; }

    public int getVideojuegoId() { return videojuegoId; }
    public void setVideojuegoId(int videojuegoId) { this.videojuegoId = videojuegoId; }

    public BigDecimal getPrecioAlquilerSemana() { return precioAlquilerSemana; }
    public void setPrecioAlquilerSemana(BigDecimal precioAlquilerSemana) { this.precioAlquilerSemana = precioAlquilerSemana; }

}
