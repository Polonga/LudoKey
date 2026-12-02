package com.pablo.gamestore.model;

/**
 * Código de activación individual de un videojuego (apartado 6.10).
 * El cambio de estado se hace en la base de datos con un UPDATE condicional
 * (ClaveDigitalDAO.cambiarEstado) para que dos clientes no reciban la misma clave.
 */
public class ClaveDigital {

    private final int id;
    private final String codigoActivacion;
    private final EstadoClave estado;
    /** Disponible pero reservada para el primer cliente de la lista de espera (RN-04). */
    private final boolean apartada;

    public ClaveDigital(int id, String codigoActivacion, EstadoClave estado, boolean apartada) {
        this.id = id;
        this.codigoActivacion = codigoActivacion;
        this.estado = estado;
        this.apartada = apartada;
    }

    public int getId() { return id; }
    public String getCodigoActivacion() { return codigoActivacion; }
    public EstadoClave getEstado() { return estado; }
    public boolean isApartada() { return apartada; }
}
