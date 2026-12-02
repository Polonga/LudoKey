package com.pablo.gamestore.model;

import java.time.LocalDateTime;

/**
 * Solicitud en la lista de espera FIFO de un título agotado (apartado 6.10, RN-04).
 */
public class Reserva {

    private int id;
    private final int clienteId;
    private final int videojuegoId;
    private Integer claveDigitalId; // Clave apartada para este cliente (RN-04); null mientras espera
    private final LocalDateTime fechaReserva;
    private final EstadoReserva estadoReserva;

    // Datos de otras tablas que se cargan con JOIN para los listados
    private String usernameCliente;
    private String tituloVideojuego;

    public Reserva(int id, int clienteId, int videojuegoId, LocalDateTime fechaReserva, EstadoReserva estadoReserva) {
        this.id = id;
        this.clienteId = clienteId;
        this.videojuegoId = videojuegoId;
        this.fechaReserva = fechaReserva;
        this.estadoReserva = estadoReserva;
    }

    /** RN-04: ya tiene una clave apartada esperando a que la compre o alquile. */
    public boolean tieneClaveApartada() {
        return estadoReserva == EstadoReserva.PENDIENTE && claveDigitalId != null;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getClienteId() { return clienteId; }

    public int getVideojuegoId() { return videojuegoId; }

    public Integer getClaveDigitalId() { return claveDigitalId; }
    public void setClaveDigitalId(Integer claveDigitalId) { this.claveDigitalId = claveDigitalId; }

    public LocalDateTime getFechaReserva() { return fechaReserva; }

    public EstadoReserva getEstadoReserva() { return estadoReserva; }

    public String getUsernameCliente() { return usernameCliente; }
    public void setUsernameCliente(String usernameCliente) { this.usernameCliente = usernameCliente; }

    public String getTituloVideojuego() { return tituloVideojuego; }
    public void setTituloVideojuego(String tituloVideojuego) { this.tituloVideojuego = tituloVideojuego; }
}
