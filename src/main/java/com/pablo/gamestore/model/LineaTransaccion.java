package com.pablo.gamestore.model;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Representa una línea de detalle dentro de una transacción.
 */
public class LineaTransaccion {
    private int id;
    private int transaccionId;
    private int videojuegoId;
    private int cantidad;
    private BigDecimal precioUnitario;
    private String tituloVideojuego;

    public LineaTransaccion() {
        this.cantidad = 1;
        this.precioUnitario = BigDecimal.ZERO;
    }

    public LineaTransaccion(int id, int transaccionId, int videojuegoId, int cantidad, BigDecimal precioUnitario) {
        this.id = id;
        this.transaccionId = transaccionId;
        this.videojuegoId = videojuegoId;
        this.cantidad = cantidad;
        this.precioUnitario = precioUnitario;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getTransaccionId() { return transaccionId; }
    public void setTransaccionId(int transaccionId) { this.transaccionId = transaccionId; }

    public int getVideojuegoId() { return videojuegoId; }
    public void setVideojuegoId(int videojuegoId) { this.videojuegoId = videojuegoId; }

    public int getCantidad() { return cantidad; }
    public void setCantidad(int cantidad) { this.cantidad = cantidad; }

    public BigDecimal getPrecioUnitario() { return precioUnitario; }
    public void setPrecioUnitario(BigDecimal precioUnitario) { this.precioUnitario = precioUnitario; }

    public String getTituloVideojuego() { return tituloVideojuego; }
    public void setTituloVideojuego(String tituloVideojuego) { this.tituloVideojuego = tituloVideojuego; }

    public BigDecimal calcularSubtotal() {
        if (precioUnitario == null) return BigDecimal.ZERO;
        return precioUnitario.multiply(BigDecimal.valueOf(cantidad));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        LineaTransaccion that = (LineaTransaccion) o;
        return id == that.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
