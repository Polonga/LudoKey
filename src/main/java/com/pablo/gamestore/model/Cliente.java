package com.pablo.gamestore.model;

/**
 * Jugador registrado (apartado 6.10).
 * Los puntos y la sanción se modifican en la base de datos (ClienteDAO), nunca aquí,
 * para que dos operaciones simultáneas no se pisen.
 */
public class Cliente {

    private int id;
    private final String username;
    private final String passwordHash;
    private final String email;
    private final String telefono;
    private final int puntosFidelidad;
    private final boolean sancionado;

    public Cliente(int id, String username, String passwordHash, String email, String telefono,
                   int puntosFidelidad, boolean sancionado) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.email = email;
        this.telefono = telefono;
        this.puntosFidelidad = puntosFidelidad;
        this.sancionado = sancionado;
    }

    /** RN-03: una cuenta restringida por impago no puede contratar alquileres. */
    public boolean puedeAlquilar() {
        return !sancionado;
    }

    /** RN-05: tiene puntos suficientes para un canje. */
    public boolean puedeCanjearPuntos() {
        return puntosFidelidad >= ReglasNegocio.PUNTOS_POR_CANJE;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public String getEmail() { return email; }
    public String getTelefono() { return telefono; }
    public int getPuntosFidelidad() { return puntosFidelidad; }
    public boolean isSancionado() { return sancionado; }
}
