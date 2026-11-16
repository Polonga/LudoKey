package com.pablo.gamestore.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * DTO para representar un título dentro del panel "Mi Biblioteca" del cliente,
 * consolidando tanto licencias permanentes como alquileres temporales con su estado semafórico.
 */
public class BibliotecaItemDTO {
    private int videojuegoId;
    private String titulo;
    private String genero;
    private int pegi;
    private String sinopsis;
    private TipoTransaccion tipoAcceso; // VENTA (permanente) o ALQUILER (temporal)
    private String codigoActivacion;
    private int alquilerDetalleId;
    private LocalDateTime fechaLimite;
    private long diasRestantes;
    private long diasDemora;
    private BigDecimal recargoDemora;
    private EstadoLicencia estadoLicencia;
    private String semaforoColor; // "VERDE", "NARANJA", "ROJO", "GRIS"

    public BibliotecaItemDTO() {}

    // Getters y Setters
    public int getVideojuegoId() { return videojuegoId; }
    public void setVideojuegoId(int videojuegoId) { this.videojuegoId = videojuegoId; }

    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }

    public String getGenero() { return genero; }
    public void setGenero(String genero) { this.genero = genero; }

    public int getPegi() { return pegi; }
    public void setPegi(int pegi) { this.pegi = pegi; }

    public String getSinopsis() { return sinopsis; }
    public void setSinopsis(String sinopsis) { this.sinopsis = sinopsis; }

    public TipoTransaccion getTipoAcceso() { return tipoAcceso; }
    public void setTipoAcceso(TipoTransaccion tipoAcceso) { this.tipoAcceso = tipoAcceso; }

    public String getCodigoActivacion() { return codigoActivacion; }
    public void setCodigoActivacion(String codigoActivacion) { this.codigoActivacion = codigoActivacion; }

    public int getAlquilerDetalleId() { return alquilerDetalleId; }
    public void setAlquilerDetalleId(int alquilerDetalleId) { this.alquilerDetalleId = alquilerDetalleId; }

    public LocalDateTime getFechaLimite() { return fechaLimite; }
    public void setFechaLimite(LocalDateTime fechaLimite) { this.fechaLimite = fechaLimite; }

    public long getDiasRestantes() { return diasRestantes; }
    public void setDiasRestantes(long diasRestantes) { this.diasRestantes = diasRestantes; }

    public long getDiasDemora() { return diasDemora; }
    public void setDiasDemora(long diasDemora) { this.diasDemora = diasDemora; }

    public BigDecimal getRecargoDemora() { return recargoDemora; }
    public void setRecargoDemora(BigDecimal recargoDemora) { this.recargoDemora = recargoDemora; }

    public EstadoLicencia getEstadoLicencia() { return estadoLicencia; }
    public void setEstadoLicencia(EstadoLicencia estadoLicencia) { this.estadoLicencia = estadoLicencia; }

    public String getSemaforoColor() { return semaforoColor; }
    public void setSemaforoColor(String semaforoColor) { this.semaforoColor = semaforoColor; }

    public boolean esPermanente() {
        return tipoAcceso == TipoTransaccion.VENTA;
    }

    public boolean esAlquilerActivo() {
        return tipoAcceso == TipoTransaccion.ALQUILER && estadoLicencia == EstadoLicencia.ACTIVO;
    }

    public boolean esAlquilerEnDemora() {
        return tipoAcceso == TipoTransaccion.ALQUILER && (estadoLicencia == EstadoLicencia.SUSPENDIDO || diasDemora > 0);
    }
}
