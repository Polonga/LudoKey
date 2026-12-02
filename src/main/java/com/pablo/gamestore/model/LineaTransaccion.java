package com.pablo.gamestore.model;

import java.math.BigDecimal;

/**
 * Detalle de una transacción (apartado 6.10): qué videojuego, cuántas unidades
 * (en los alquileres, cuántas semanas), a qué precio y con qué clave.
 */
public class LineaTransaccion {

    private final int videojuegoId;
    private Integer claveDigitalId; // Clave entregada en esta línea (RF-06)
    private final int cantidad;
    private final BigDecimal precioUnitario;
    private String tituloVideojuego; // Se carga con JOIN para los listados

    public LineaTransaccion(int videojuegoId, int cantidad, BigDecimal precioUnitario) {
        this.videojuegoId = videojuegoId;
        this.cantidad = cantidad;
        this.precioUnitario = precioUnitario;
    }

    public int getVideojuegoId() { return videojuegoId; }

    public Integer getClaveDigitalId() { return claveDigitalId; }
    public void setClaveDigitalId(Integer claveDigitalId) { this.claveDigitalId = claveDigitalId; }

    public int getCantidad() { return cantidad; }

    public BigDecimal getPrecioUnitario() { return precioUnitario; }

    public String getTituloVideojuego() { return tituloVideojuego; }
    public void setTituloVideojuego(String tituloVideojuego) { this.tituloVideojuego = tituloVideojuego; }
}
