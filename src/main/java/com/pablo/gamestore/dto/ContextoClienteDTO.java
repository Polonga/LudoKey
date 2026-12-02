package com.pablo.gamestore.dto;

import com.pablo.gamestore.model.Cliente;

import java.util.Set;

/**
 * Lo que la tienda necesita saber del cliente para pintar los botones de cada tarjeta
 * sin hacer consultas por cada juego.
 *
 * @param cliente             datos actualizados del cliente (puntos, sanción)
 * @param juegosEnBiblioteca  ids de juegos con licencia vigente (RN-06: no se pueden volver a adquirir)
 * @param juegosEnCola        ids de juegos en los que espera turno (sin clave aún)
 * @param juegosApartados     ids de juegos con una clave apartada para él (RN-04)
 * @param alquileresVigentes  alquileres que ocupan cupo (RN-01)
 */
public record ContextoClienteDTO(Cliente cliente,
                                 Set<Integer> juegosEnBiblioteca,
                                 Set<Integer> juegosEnCola,
                                 Set<Integer> juegosApartados,
                                 int alquileresVigentes) {
}
