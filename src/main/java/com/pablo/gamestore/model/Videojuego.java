package com.pablo.gamestore.model;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Título del catálogo nativo de la plataforma (apartado 6.10).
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
    private int clavesDisponibles; // Stock público, calculado en la consulta SQL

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

    /** CL-01: hay alguna clave a la venta para el público. */
    public boolean hayStock() {
        return clavesDisponibles > 0;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }

    public String getGenero() { return genero; }
    public void setGenero(String genero) { this.genero = genero; }

    public int getPegi() { return pegi; }

    public String getSinopsis() { return sinopsis; }
    public void setSinopsis(String sinopsis) { this.sinopsis = sinopsis; }

    public BigDecimal getPrecioVenta() { return precioVenta; }

    public BigDecimal getPrecioAlquilerSemana() { return precioAlquilerSemana; }

    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }

    public int getClavesDisponibles() { return clavesDisponibles; }
    public void setClavesDisponibles(int clavesDisponibles) { this.clavesDisponibles = clavesDisponibles; }

    /** Dos objetos son el mismo juego si tienen el mismo id (lo usan las listas y el ComboBox de claves). */
    @Override
    public boolean equals(Object o) {
        return this == o || (o instanceof Videojuego v && id == v.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    /** Texto que muestra el ComboBox de la pestaña "Claves digitales". */
    @Override
    public String toString() {
        return titulo + " (" + genero + " - PEGI " + pegi + ")";
    }
}
