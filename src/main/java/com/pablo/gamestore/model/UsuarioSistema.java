package com.pablo.gamestore.model;

import java.util.Objects;

/**
 * Representa a un usuario con perfil de gestión o administración en la plataforma.
 */
public class UsuarioSistema {
    private int id;
    private String username;
    private String passwordHash;
    private String rol;

    public UsuarioSistema() {
        this.rol = "ADMIN";
    }

    public UsuarioSistema(int id, String username, String passwordHash, String rol) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.rol = rol;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public String getRol() { return rol; }
    public void setRol(String rol) { this.rol = rol; }

    public boolean esAdmin() {
        return "ADMIN".equalsIgnoreCase(this.rol);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        UsuarioSistema that = (UsuarioSistema) o;
        return id == that.id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return username + " [" + rol + "]";
    }
}
