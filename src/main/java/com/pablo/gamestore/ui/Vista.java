package com.pablo.gamestore.ui;

import com.pablo.gamestore.security.Rol;

/**
 * Pantallas de la aplicación (apartado 6.13). Cada una indica su FXML, título,
 * tamaño inicial y qué rol puede abrirla (RF-10). Antes las rutas y tamaños
 * estaban escritos a mano y repetidos en cada controlador.
 */
public enum Vista {

    LOGIN("login-view.fxml", "Iniciar sesión", 560, 720, null),
    TIENDA("tienda-view.fxml", "Tienda", 1240, 800, Rol.CLIENTE),
    BIBLIOTECA("biblioteca-view.fxml", "Mi Biblioteca", 1240, 800, Rol.CLIENTE),
    ADMIN("admin-view.fxml", "Administración", 1280, 820, Rol.ADMIN);

    private final String fxml;
    private final String titulo;
    private final int ancho;
    private final int alto;
    private final Rol rolRequerido;

    Vista(String fxml, String titulo, int ancho, int alto, Rol rolRequerido) {
        this.fxml = fxml;
        this.titulo = titulo;
        this.ancho = ancho;
        this.alto = alto;
        this.rolRequerido = rolRequerido;
    }

    public String getRutaFxml() {
        return "/com/pablo/gamestore/views/" + fxml;
    }

    public String getTitulo() { return titulo; }
    public int getAncho() { return ancho; }
    public int getAlto() { return alto; }
    public Rol getRolRequerido() { return rolRequerido; }
}
