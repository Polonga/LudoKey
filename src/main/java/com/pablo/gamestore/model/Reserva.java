package com.pablo.gamestore.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Representa una solicitud en lista de espera (cola FIFO) para un videojuego sin stock disponible.
 */
public class Reserva {
    private int id;
    private int clienteId;
    private int videojuegoId;
    private LocalDateTime fechaReserva;
    private EstadoReserva estadoReserva;

    // Campos informativos para vistas
    private String usernameCliente;
    private String tituloVideojuego;

    public Reserva() {
        this.fechaReserva = LocalDateTime.now();
        this.estadoReserva = EstadoReserva.PENDIENTE;
    }

    public Reserva(int id, int clienteId, int videojuegoId, LocalDateTime fechaReserva, EstadoReserva estadoReserva) {
        this.id = id;
        this.clienteId = clienteId;
        this.videojuegoId = videojuegoId;
        this.fechaReserva = fechaReserva;
        this.estadoReserva = estadoReserva;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getClienteId() { return clienteId; }
    public void setClienteId(int clienteId) { this.clienteId = clienteId; }

    public int getVideojuegoId() { return videojuegoId; }
    public void setVideojuegoId(int videojuegoId) { this.videojuegoId = videojuegoId; }

    public LocalDateTime getFechaReserva() { return fechaReserva; }
    public void setFechaReserva(LocalDateTime fechaReserva) { this.fechaReserva = fechaReserva; }

    public EstadoReserva getEstadoReserva() { return estadoReserva; }
    public void setEstadoReserva(EstadoReserva estadoReserva) { this.estadoReserva = estadoReserva; }

    public String getUsernameCliente() { return usernameCliente; }
    public void setUsernameCliente(String usernameCliente) { this.usernameCliente = usernameCliente; }

    public String getTituloVideojuego() { return tituloVideojuego; }
    public void setTituloVideojuego(String tituloVideojuego) { this.tituloVideojuego = tituloVideojuego; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Reserva reserva = (Reserva) o;
        return id == reserva.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "Reserva #" + id + " - Cliente " + clienteId + " -> Juego " + videojuegoId + " (" + estadoReserva + ")";
    }
}
