package com.pablo.gamestore.model;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Representa un videojuego dentro del catálogo nativo de la plataforma.
 */
public class Videojuego {
    private int id;
    private String titulo;
    private String genero;
    private int pegi;
    private String sinopsis;
    private BigDecimal precioVenta;
    private BigDecimal precioAlquilerSemana;
    private boolean activo;
    private int clavesDisponibles; // Atributo calculado para vistas y validaciones

    public Videojuego() {
        this.activo = true;
        this.pegi = 3;
        this.precioVenta = BigDecimal.ZERO;
        this.precioAlquilerSemana = BigDecimal.ZERO;
    }

    public Videojuego(int id, String titulo, String genero, int pegi, String sinopsis,
                      BigDecimal precioVenta, BigDecimal precioAlquilerSemana, boolean activo) {
        this.id = id;
        this.titulo = titulo;
        this.genero = genero;
        this.pegi = pegi;
        this.sinopsis = sinopsis;
        this.precioVenta = precioVenta;
        this.precioAlquilerSemana = precioAlquilerSemana;
        this.activo = activo;
    }

    // Getters y Setters
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }

    public String getGenero() { return genero; }
    public void setGenero(String genero) { this.genero = genero; }

    public int getPegi() { return pegi; }
    public void setPegi(int pegi) { this.pegi = pegi; }

    public String getSinopsis() { return sinopsis; }
    public void setSinopsis(String sinopsis) { this.sinopsis = sinopsis; }

    public BigDecimal getPrecioVenta() { return precioVenta; }
    public void setPrecioVenta(BigDecimal precioVenta) { this.precioVenta = precioVenta; }

    public BigDecimal getPrecioAlquilerSemana() { return precioAlquilerSemana; }
    public void setPrecioAlquilerSemana(BigDecimal precioAlquilerSemana) { this.precioAlquilerSemana = precioAlquilerSemana; }

    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }

    public int getClavesDisponibles() { return clavesDisponibles; }
    public void setClavesDisponibles(int clavesDisponibles) { this.clavesDisponibles = clavesDisponibles; }

    public boolean hayStock() {
        return this.clavesDisponibles > 0;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Videojuego that = (Videojuego) o;
        return id == that.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return titulo + " (" + genero + " - PEGI " + pegi + ")";
    }
}
