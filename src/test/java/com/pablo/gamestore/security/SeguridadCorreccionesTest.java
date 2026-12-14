package com.pablo.gamestore.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.RepeatedTest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pruebas de las utilidades de seguridad añadidas tras la auditoría (SEC-01, SEC-02, SEC-08). */
class SeguridadCorreccionesTest {

    @Test
    @DisplayName("SEC-08: más de 64 caracteres se rechaza (BCrypt ignoraría a partir del byte 72)")
    void longitudMaximaDeLaContrasena() {
        String base = "Ab1#";
        assertTrue(PasswordPolicy.incumplimientos(base + "x".repeat(60)).isEmpty(), "64 justos");
        assertEquals(List.of("como máximo 64 caracteres"), PasswordPolicy.incumplimientos(base + "x".repeat(61)));
    }

    @RepeatedTest(20)
    @DisplayName("SEC-01: las contraseñas iniciales aleatorias siempre cumplen la política")
    void contrasenaAleatoriaCumpleLaPolitica() {
        String p = PasswordUtil.generarAleatoria(20);
        assertEquals(20, p.length());
        assertTrue(PasswordPolicy.incumplimientos(p).isEmpty(), p);
    }

    @Test
    void tokensAleatoriosDe256Bits() {
        String t1 = PasswordUtil.generarToken();
        assertEquals(64, t1.length());
        assertNotEquals(t1, PasswordUtil.generarToken());
    }

    @Test
    @DisplayName("SHA-256: vector de prueba conocido")
    void sha256() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", PasswordUtil.sha256("abc"));
    }

    @Test
    @DisplayName("SEC-06: la comprobación ficticia nunca da acceso")
    void comprobacionFicticiaSiempreFalla() {
        assertFalse(PasswordUtil.comprobacionFicticia("usuario-inexistente"));
        assertFalse(PasswordUtil.comprobacionFicticia(null));
    }

    @Test
    @DisplayName("Perfiles guardados: se guardan, se listan (admin primero) y se olvidan")
    void perfilesGuardadosEnFichero(@TempDir Path carpeta) {
        PerfilesGuardados equipo = new PerfilesGuardados(carpeta.resolve("sub/perfiles.properties"));
        assertTrue(equipo.listar().isEmpty(), "Sin fichero: ningún perfil");

        equipo.guardar("pablo", Rol.CLIENTE, "t1");
        equipo.guardar("admin", Rol.ADMIN, "t2");
        assertEquals(List.of(new PerfilGuardado("admin", Rol.ADMIN), new PerfilGuardado("pablo", Rol.CLIENTE)), equipo.listar());
        assertEquals(Optional.of("t1"), equipo.token("pablo"));

        equipo.olvidar("pablo");
        assertEquals(Optional.empty(), equipo.token("pablo"));
        assertEquals(1, equipo.listar().size());
    }

    @Test
    @DisplayName("Perfiles guardados: una línea manipulada (rol inventado) se ignora")
    void perfilManipuladoSeIgnora(@TempDir Path carpeta) throws Exception {
        Path fichero = carpeta.resolve("perfiles.properties");
        Files.writeString(fichero, "perfil.hacker=SUPERADMIN:abc\nperfil.ana=CLIENTE:def\notra=cosa\n");
        assertEquals(List.of(new PerfilGuardado("ana", Rol.CLIENTE)), new PerfilesGuardados(fichero).listar());
    }

    @Test
    @DisplayName("SEC-02: exigirCliente solo deja pasar al cliente de la sesión")
    void exigirClienteCompruebaElId() {
        SessionContext.cerrar();
        org.junit.jupiter.api.Assertions.assertThrows(AccesoDenegadoException.class, () -> SessionContext.exigirCliente(1));
        SessionContext.iniciarCliente(new com.pablo.gamestore.model.Cliente(1, "a", null, "a@a.com", null, 0, false));
        SessionContext.exigirCliente(1);
        org.junit.jupiter.api.Assertions.assertThrows(AccesoDenegadoException.class, () -> SessionContext.exigirCliente(2));
        SessionContext.iniciarAdmin(new com.pablo.gamestore.model.UsuarioSistema("admin", null, "ADMIN"));
        org.junit.jupiter.api.Assertions.assertThrows(AccesoDenegadoException.class, () -> SessionContext.exigirCliente(1),
                "El admin tampoco opera como cliente");
        SessionContext.cerrar();
    }
}
