package com.pablo.gamestore.security;

import com.pablo.gamestore.config.AppConfig;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Properties;

/**
 * Perfiles guardados EN ESTE EQUIPO (fichero local, nunca en el repositorio).
 *
 * Cómo funciona (igual que "recordar sesión" en una red social):
 *  - Al recordar un perfil se genera un token aleatorio de 256 bits.
 *  - El equipo guarda el token en claro en este fichero (por defecto data/perfiles-guardados.properties,
 *    carpeta excluida de Git); la BBDD solo guarda su hash SHA-256 (tabla perfiles_guardados).
 *  - Para entrar con el perfil, AuthService comprueba que el hash del token existe en la BBDD.
 *  - "Olvidar" borra el token del equipo y de la BBDD, así que deja de servir aunque alguien lo haya copiado.
 *
 * Sustituye a los antiguos botones de depuración, que rellenaban admin/admin en el formulario
 * (auditoría de seguridad SEC-01).
 */
public class PerfilesGuardados {

    private static final String PREFIJO = "perfil.";

    private final Path fichero;

    public PerfilesGuardados() {
        this(Path.of(AppConfig.get("PERFILES_FILE", "data/perfiles-guardados.properties")));
    }

    public PerfilesGuardados(Path fichero) {
        this.fichero = fichero;
    }

    /** Perfiles guardados: primero los administradores y después por nombre. */
    public synchronized List<PerfilGuardado> listar() {
        List<PerfilGuardado> perfiles = new ArrayList<>();
        Properties p = leer();
        for (String clave : p.stringPropertyNames()) {
            if (clave.startsWith(PREFIJO)) {
                leerRol(p.getProperty(clave)).ifPresent(rol ->
                        perfiles.add(new PerfilGuardado(clave.substring(PREFIJO.length()), rol)));
            }
        }
        perfiles.sort(Comparator.comparing((PerfilGuardado g) -> g.rol() != Rol.ADMIN)
                .thenComparing(PerfilGuardado::username));
        return perfiles;
    }

    /** Token guardado para ese usuario, si el perfil existe en este equipo. */
    public synchronized Optional<String> token(String username) {
        String valor = leer().getProperty(PREFIJO + username);
        if (valor == null || valor.indexOf(':') < 0) {
            return Optional.empty();
        }
        return Optional.of(valor.substring(valor.indexOf(':') + 1));
    }

    public synchronized void guardar(String username, Rol rol, String token) {
        Properties p = leer();
        p.setProperty(PREFIJO + username, rol.name() + ":" + token);
        escribir(p);
    }

    public synchronized void olvidar(String username) {
        Properties p = leer();
        if (p.remove(PREFIJO + username) != null) {
            escribir(p);
        }
    }

    private static Optional<Rol> leerRol(String valor) {
        if (valor == null || valor.indexOf(':') < 0) {
            return Optional.empty();
        }
        try {
            return Optional.of(Rol.valueOf(valor.substring(0, valor.indexOf(':'))));
        } catch (IllegalArgumentException e) {
            return Optional.empty(); // Fichero manipulado: se ignora esa línea
        }
    }

    private Properties leer() {
        Properties p = new Properties();
        if (Files.isRegularFile(fichero)) {
            try (InputStream in = Files.newInputStream(fichero)) {
                p.load(in);
            } catch (IOException e) {
                throw new UncheckedIOException("No se pudieron leer los perfiles guardados", e);
            }
        }
        return p;
    }

    private void escribir(Properties p) {
        try {
            Path carpeta = fichero.toAbsolutePath().getParent();
            if (carpeta != null) {
                Files.createDirectories(carpeta);
            }
            try (OutputStream out = Files.newOutputStream(fichero)) {
                p.store(out, "Perfiles guardados de LudoKey en este equipo. NO compartas ni subas este fichero.");
            }
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudieron guardar los perfiles", e);
        }
    }
}
