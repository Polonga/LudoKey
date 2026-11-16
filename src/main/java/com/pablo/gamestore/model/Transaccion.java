package com.pablo.gamestore.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Representa una transacción comercial (venta definitiva o contrato de alquiler).
 */
public class Transaccion {
    private int id;
    private int clienteId;
    private Integer usuarioSistemaId;
    private LocalDateTime fechaHora;
    private TipoTransaccion tipo;
    private BigDecimal total;

    // Relaciones asociadas
    private List<LineaTransaccion> lineas = new ArrayList<>();
    private AlquilerDetalle alquilerDetalle;

    public Transaccion() {
        this.fechaHora = LocalDateTime.now();
        this.total = BigDecimal.ZERO;
        this.tipo = TipoTransaccion.VENTA;
    }

    public Transaccion(int id, int clienteId, Integer usuarioSistemaId, LocalDateTime fechaHora, TipoTransaccion tipo, BigDecimal total) {
        this.id = id;
        this.clienteId = clienteId;
        this.usuarioSistemaId = usuarioSistemaId;
        this.fechaHora = fechaHora;
        this.tipo = tipo;
        this.total = total;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getClienteId() { return clienteId; }
    public void setClienteId(int clienteId) { this.clienteId = clienteId; }

    public Integer getUsuarioSistemaId() { return usuarioSistemaId; }
    public void setUsuarioSistemaId(Integer usuarioSistemaId) { this.usuarioSistemaId = usuarioSistemaId; }

    public LocalDateTime getFechaHora() { return fechaHora; }
    public void setFechaHora(LocalDateTime fechaHora) { this.fechaHora = fechaHora; }

    public TipoTransaccion getTipo() { return tipo; }
    public void setTipo(TipoTransaccion tipo) { this.tipo = tipo; }

    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }

    public List<LineaTransaccion> getLineas() { return lineas; }
    public void setLineas(List<LineaTransaccion> lineas) { this.lineas = lineas; }

    public AlquilerDetalle getAlquilerDetalle() { return alquilerDetalle; }
    public void setAlquilerDetalle(AlquilerDetalle alquilerDetalle) { this.alquilerDetalle = alquilerDetalle; }

    public void agregarLinea(LineaTransaccion linea) {
        this.lineas.add(linea);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Transaccion that = (Transaccion) o;
        return id == that.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
