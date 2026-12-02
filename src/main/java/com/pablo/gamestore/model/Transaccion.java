package com.pablo.gamestore.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Cabecera de una operación comercial: compra definitiva, alquiler o extensión (apartado 6.10).
 */
public class Transaccion {

    private int id;
    private final int clienteId;
    private final Integer usuarioSistemaId; // Columna del modelo v1; la app no la rellena (operaciones de clientes)
    private final LocalDateTime fechaHora;
    private final TipoTransaccion tipo;
    private final BigDecimal total;
    private final List<LineaTransaccion> lineas = new ArrayList<>();

    // Datos para listados (auditoría del administrador e historial del cliente)
    private String usernameCliente;
    private boolean renovacion; // ALQUILER sin AlquilerDetalle propio = extensión (prórroga o reactivación)

    public Transaccion(int id, int clienteId, Integer usuarioSistemaId, LocalDateTime fechaHora,
                       TipoTransaccion tipo, BigDecimal total) {
        this.id = id;
        this.clienteId = clienteId;
        this.usuarioSistemaId = usuarioSistemaId;
        this.fechaHora = fechaHora;
        this.tipo = tipo;
        this.total = total;
    }

    public void agregarLinea(LineaTransaccion linea) {
        lineas.add(linea);
    }

    /** Texto del tipo de operación para mostrar en tablas. */
    public String getDescripcionTipo() {
        if (tipo == TipoTransaccion.VENTA) return "Compra definitiva";
        return renovacion ? "Extensión de alquiler" : "Alquiler";
    }

    /** Duración contratada en lenguaje natural: "Para siempre", "2 semanas", "+1 semana". */
    public String getDescripcionDuracion() {
        if (tipo == TipoTransaccion.VENTA) {
            return "Para siempre";
        }
        int semanas = lineas.isEmpty() ? 0 : lineas.get(0).getCantidad(); // En alquileres, cantidad = semanas
        String texto = semanas + (semanas == 1 ? " semana" : " semanas");
        return renovacion ? "+" + texto : texto;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getClienteId() { return clienteId; }
    public Integer getUsuarioSistemaId() { return usuarioSistemaId; }
    public LocalDateTime getFechaHora() { return fechaHora; }
    public TipoTransaccion getTipo() { return tipo; }
    public BigDecimal getTotal() { return total; }
    public List<LineaTransaccion> getLineas() { return lineas; }

    public String getUsernameCliente() { return usernameCliente; }
    public void setUsernameCliente(String usernameCliente) { this.usernameCliente = usernameCliente; }

    public void setRenovacion(boolean renovacion) { this.renovacion = renovacion; }
}
