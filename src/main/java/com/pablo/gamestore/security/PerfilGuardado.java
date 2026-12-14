package com.pablo.gamestore.security;

/**
 * Cuenta recordada en este equipo para entrar con un clic, como los perfiles
 * guardados de Instagram o X ("Continuar como pablo").
 *
 * @param username nombre de la cuenta
 * @param rol      rol con el que se abrirá la sesión
 */
public record PerfilGuardado(String username, Rol rol) {
}
