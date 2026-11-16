package com.pablo.gamestore.model;

import java.util.Objects;

/**
 * Representa a un usuario cliente de la plataforma.
 */
public class Cliente {
    private int id;
    private String username;
    private String passwordHash;
    private String email;
    private String telefono;
    private int puntosFidelidad;
    private boolean sancionado;

    public Cliente() {
        this.puntosFidelidad = 0;
        this.sancionado = false;
    }

    public Cliente(int id, String username, String passwordHash, String email, String telefono, int puntosFidelidad, boolean sancionado) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.email = email;
        this.telefono = telefono;
        this.puntosFidelidad = puntosFidelidad;
        this.sancionado = sancionado;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }

    public int getPuntosFidelidad() { return puntosFidelidad; }
    public void setPuntosFidelidad(int puntosFidelidad) { this.puntosFidelidad = puntosFidelidad; }

    public boolean isSancionado() { return sancionado; }
    public void setSancionado(boolean sancionado) { this.sancionado = sancionado; }

    /**
     * Valida si el cliente está habilitado para tramitar nuevos alquileres.
     * Si la cuenta está sancionada por impagos prolongados (RN-03), no puede alquilar.
     */
    public boolean puedeAlquilar() {
        return !sancionado;
    }

    public void agregarPuntos(int puntos) {
        if (puntos > 0) {
            this.puntosFidelidad += puntos;
        }
    }

    public boolean canjearPuntos(int puntos) {
        if (puntos > 0 && this.puntosFidelidad >= puntos) {
            this.puntosFidelidad -= puntos;
            return true;
        }
        return false;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Cliente cliente = (Cliente) o;
        return id == cliente.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return username + " (" + email + ")";
    }
}
