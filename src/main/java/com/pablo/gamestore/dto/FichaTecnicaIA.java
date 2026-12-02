package com.pablo.gamestore.dto;

/**
 * Datos de la ficha técnica que devuelve la IA al autocompletar (RF-03):
 * género principal, clasificación PEGI y sinopsis comercial.
 */
public record FichaTecnicaIA(String genero, int pegi, String sinopsis) {
}
