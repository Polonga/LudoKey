package com.pablo.gamestore.config;

import io.github.cdimascio.dotenv.Dotenv;

/**
 * Configuración centralizada de la aplicación.
 *
 * Lee los valores en este orden de prioridad:
 *  1. Propiedad del sistema Java (-DCLAVE=valor). La usan los tests para aislar la BBDD.
 *  2. Fichero .env en la raíz del proyecto (no se sube a Git).
 *  3. Variable de entorno del sistema operativo.
 *  4. Valor por defecto indicado en el código.
 *
 * Antes cada clase (DatabaseConnection, IaService) cargaba el .env por su cuenta
 * con el mismo código duplicado; ahora todo pasa por aquí.
 */
public final class AppConfig {

    /** Nombre del programa. Cambiándolo aquí cambia en todas las ventanas. */
    public static final String NOMBRE_APP = "LudoKey";

    private static final Dotenv DOTENV = cargarDotenv();

    private AppConfig() {
    }

    private static Dotenv cargarDotenv() {
        try {
            return Dotenv.configure().ignoreIfMissing().load();
        } catch (Exception e) {
            return null;
        }
    }

    /** Devuelve el valor configurado para la clave o el valor por defecto si no existe o está vacío. */
    public static String get(String clave, String porDefecto) {
        String valor = System.getProperty(clave);
        if (esValido(valor)) {
            return valor.trim();
        }
        if (DOTENV != null) {
            valor = DOTENV.get(clave);
            if (esValido(valor)) {
                return valor.trim();
            }
        }
        valor = System.getenv(clave);
        return esValido(valor) ? valor.trim() : porDefecto;
    }

    private static boolean esValido(String valor) {
        return valor != null && !valor.isBlank();
    }
}
