package com.pablo.gamestore.model;

import java.util.Objects;

/**
 * Representa un código individual de activación vinculado a un videojuego.
 */
public class ClaveDigital {
    private int id;
    private int videojuegoId;
    private String codigoActivacion;
    private EstadoClave estado;
    private String tituloVideojuego; // Campo descriptivo para vistas

    public ClaveDigital() {
        this.estado = EstadoClave.DISPONIBLE;
    }

    public ClaveDigital(int id, int videojuegoId, String codigoActivacion, EstadoClave estado) {
        this.id = id;
        this.videojuegoId = videojuegoId;
        this.codigoActivacion = codigoActivacion;
        this.estado = estado;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getVideojuegoId() { return videojuegoId; }
    public void setVideojuegoId(int videojuegoId) { this.videojuegoId = videojuegoId; }

    public String getCodigoActivacion() { return codigoActivacion; }
    public void setCodigoActivacion(String codigoActivacion) { this.codigoActivacion = codigoActivacion; }

    public EstadoClave getEstado() { return estado; }
    public void setEstado(EstadoClave estado) { this.estado = estado; }

    public String getTituloVideojuego() { return tituloVideojuego; }
    public void setTituloVideojuego(String tituloVideojuego) { this.tituloVideojuego = tituloVideojuego; }

    public void cambiarEstado(EstadoClave nuevoEstado) {
        this.estado = nuevoEstado;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ClaveDigital that = (ClaveDigital) o;
        return id == that.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return codigoActivacion + " [" + estado + "]";
    }
}
