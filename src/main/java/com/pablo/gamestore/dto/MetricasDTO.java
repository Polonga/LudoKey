package com.pablo.gamestore.dto;

import java.math.BigDecimal;

/**
 * Métricas globales del panel de administración (apartado 6.2.4: "supervisar métricas de ingresos").
 */
public record MetricasDTO(
        BigDecimal ingresosTotales,
        BigDecimal ingresosVentas,
        BigDecimal ingresosAlquileres,
        int numVentas,
        int numAlquileres,
        int juegosActivos,
        int clientes,
        int clientesSancionados,
        int clavesDisponibles,
        int clavesApartadas,
        int clavesAsignadas,
        int clavesEnAlquiler,
        int reservasPendientes) {
}
