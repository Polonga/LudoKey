package com.pablo.gamestore.model;

/**
 * Credenciales del rol Administrador (apartado 6.10).
 */
public class UsuarioSistema {

    private final String username;
    private final String passwordHash;
    private final String rol;

    public UsuarioSistema(String username, String passwordHash, String rol) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.rol = rol;
    }

    /** RF-10: solo se abre una sesión de administrador si la fila tiene el rol ADMIN. */
    public boolean esAdmin() {
        return "ADMIN".equalsIgnoreCase(rol);
    }

    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
}
