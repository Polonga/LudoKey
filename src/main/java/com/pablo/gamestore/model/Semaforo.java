package com.pablo.gamestore.model;

/**
 * Código de color de las licencias en "Mi Biblioteca" (apartado 6.13 y RNF-06).
 */
public enum Semaforo {
    /** Licencia permanente o alquiler con más de 2 días restantes. */
    VERDE,
    /** Alquiler en su último tramo (2 días o menos, incluido "vence hoy"). */
    NARANJA,
    /** Alquiler vencido y suspendido dentro del periodo de cortesía. */
    ROJO
}
