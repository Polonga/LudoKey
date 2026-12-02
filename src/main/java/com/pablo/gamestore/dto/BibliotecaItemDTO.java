package com.pablo.gamestore.dto;

import com.pablo.gamestore.model.EstadoLicencia;
import com.pablo.gamestore.model.ReglasNegocio;
import com.pablo.gamestore.model.Semaforo;
import com.pablo.gamestore.model.TipoTransaccion;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Una fila del panel "Mi Biblioteca" (RF-08): reúne en un solo objeto los datos
 * del videojuego, de la clave y, si es un alquiler, de su vigencia.
 * Se rellena con UNA sola consulta SQL (ver BibliotecaDAO).
 */
public class BibliotecaItemDTO {

    private int videojuegoId;
    private String titulo;
    private String genero;
    private int pegi;
    private TipoTransaccion tipoAcceso;
    private String codigoActivacion;

    // Solo para alquileres
    private int alquilerDetalleId;
    private LocalDateTime fechaLimite;
    private EstadoLicencia estadoLicencia;
    private Duration tiempoRestante = Duration.ZERO;
    private long diasDemora;
    private BigDecimal recargoDemora = BigDecimal.ZERO;
    private boolean superaCortesia;
    private int renovaciones;                 // Extensiones ya usadas
    private LocalDateTime inicioVentanaExtension; // Desde cuándo se puede extender
    private Semaforo semaforo = Semaforo.VERDE;

    public boolean esPermanente() {
        return tipoAcceso == TipoTransaccion.VENTA;
    }

    /** Le queda la única extensión permitida (prórroga o reactivación). */
    public boolean tieneExtensionDisponible() {
        return !esPermanente() && renovaciones < ReglasNegocio.MAX_RENOVACIONES;
    }

    /** Alquiler en plazo, en sus 3 últimos días y sin la extensión usada: se puede extender sin recargo. */
    public boolean puedeProrrogar() {
        return tieneExtensionDisponible() && estadoLicencia == EstadoLicencia.ACTIVO && diasDemora == 0
                && inicioVentanaExtension != null && !LocalDateTime.now().isBefore(inicioVentanaExtension);
    }

    /** En plazo pero aún no han llegado los 3 últimos días: la extensión se podrá pedir más adelante. */
    public boolean extensionPendienteDeAbrir() {
        return tieneExtensionDisponible() && diasDemora == 0 && !puedeProrrogar();
    }

    /** Alquiler vencido dentro de los 3 días de cortesía y sin la extensión usada: se puede reactivar con recargo. */
    public boolean puedeReactivar() {
        return tieneExtensionDisponible() && diasDemora > 0 && !superaCortesia;
    }

    public int getVideojuegoId() { return videojuegoId; }
    public void setVideojuegoId(int videojuegoId) { this.videojuegoId = videojuegoId; }

    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }

    public String getGenero() { return genero; }
    public void setGenero(String genero) { this.genero = genero; }

    public int getPegi() { return pegi; }
    public void setPegi(int pegi) { this.pegi = pegi; }

    public void setTipoAcceso(TipoTransaccion tipoAcceso) { this.tipoAcceso = tipoAcceso; }

    public String getCodigoActivacion() { return codigoActivacion; }
    public void setCodigoActivacion(String codigoActivacion) { this.codigoActivacion = codigoActivacion; }

    public int getAlquilerDetalleId() { return alquilerDetalleId; }
    public void setAlquilerDetalleId(int alquilerDetalleId) { this.alquilerDetalleId = alquilerDetalleId; }

    public LocalDateTime getFechaLimite() { return fechaLimite; }
    public void setFechaLimite(LocalDateTime fechaLimite) { this.fechaLimite = fechaLimite; }

    public EstadoLicencia getEstadoLicencia() { return estadoLicencia; }
    public void setEstadoLicencia(EstadoLicencia estadoLicencia) { this.estadoLicencia = estadoLicencia; }

    public Duration getTiempoRestante() { return tiempoRestante; }
    public void setTiempoRestante(Duration tiempoRestante) { this.tiempoRestante = tiempoRestante; }

    public long getDiasDemora() { return diasDemora; }
    public void setDiasDemora(long diasDemora) { this.diasDemora = diasDemora; }

    public BigDecimal getRecargoDemora() { return recargoDemora; }
    public void setRecargoDemora(BigDecimal recargoDemora) { this.recargoDemora = recargoDemora; }

    public void setSuperaCortesia(boolean superaCortesia) { this.superaCortesia = superaCortesia; }

    public void setRenovaciones(int renovaciones) { this.renovaciones = renovaciones; }

    public LocalDateTime getInicioVentanaExtension() { return inicioVentanaExtension; }
    public void setInicioVentanaExtension(LocalDateTime inicio) { this.inicioVentanaExtension = inicio; }

    public Semaforo getSemaforo() { return semaforo; }
    public void setSemaforo(Semaforo semaforo) { this.semaforo = semaforo; }
}
