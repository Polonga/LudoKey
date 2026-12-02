package com.pablo.gamestore.ui;

import com.pablo.gamestore.config.AppConfig;
import com.pablo.gamestore.security.Rol;
import com.pablo.gamestore.security.SessionContext;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Dialog;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Objects;

/**
 * Cambio de pantallas. Comprueba el rol antes de abrir una vista (RF-10):
 * si alguien intenta abrir el panel de administración sin serlo, vuelve al login.
 */
public final class ViewNavigator {

    private static final Logger LOG = LoggerFactory.getLogger(ViewNavigator.class);
    private static final String CSS = "/com/pablo/gamestore/css/styles.css";

    private static Stage stage;
    private static Vista vistaActual;

    private ViewNavigator() {
    }

    /**
     * Solo se redimensiona la ventana al pasar del login (pequeño) a la aplicación (grande)
     * o al revés, y nunca si el usuario la tiene maximizada o a pantalla completa.
     */
    private static boolean cambiaDeTamano(Vista destino) {
        if (stage.isMaximized() || stage.isFullScreen()) {
            return false;
        }
        boolean veniaDelLogin = vistaActual == null || vistaActual == Vista.LOGIN;
        return veniaDelLogin != (destino == Vista.LOGIN);
    }

    public static void setStage(Stage principal) {
        stage = principal;
        stage.setMinWidth(520);
        stage.setMinHeight(640);
    }

    public static Stage getStage() {
        return stage;
    }

    public static void mostrar(Vista vista) {
        if (!tienePermiso(vista.getRolRequerido())) {
            LOG.warn("Acceso denegado a {}", vista);
            SessionContext.cerrar();
            vista = Vista.LOGIN;
        }
        try {
            FXMLLoader loader = new FXMLLoader(ViewNavigator.class.getResource(vista.getRutaFxml()));
            Parent raiz = loader.load();
            stage.setTitle(vista.getTitulo() + " · " + AppConfig.NOMBRE_APP);

            Scene escena = stage.getScene();
            if (escena != null && !cambiaDeTamano(vista)) {
                // Mismo tipo de pantalla (p. ej. Tienda → Mi Biblioteca): solo se cambia el contenido
                // y la ventana conserva su tamaño, posición y si está maximizada o a pantalla completa.
                escena.setRoot(raiz);
            } else {
                escena = new Scene(raiz, vista.getAncho(), vista.getAlto());
                escena.getStylesheets().add(hojaDeEstilos());
                stage.setScene(escena);
                stage.centerOnScreen();
            }
            vistaActual = vista;
            stage.show();
        } catch (IOException e) {
            LOG.error("No se pudo cargar la vista {}", vista, e);
            Dialogos.error("No se pudo abrir la pantalla", e.getMessage());
        }
    }

    /** Cierra la sesión y vuelve al login (botón "Cerrar sesión" de todas las pantallas). */
    public static void cerrarSesion() {
        SessionContext.cerrar();
        mostrar(Vista.LOGIN);
    }

    private static boolean tienePermiso(Rol requerido) {
        if (requerido == null) {
            return true;
        }
        return requerido == Rol.ADMIN ? SessionContext.esAdmin() : SessionContext.esCliente();
    }

    /** Aplica el tema de la aplicación a un diálogo (si no, JavaFX lo muestra con el estilo por defecto). */
    public static void estilizar(Dialog<?> dialogo) {
        dialogo.getDialogPane().getStylesheets().add(hojaDeEstilos());
        dialogo.getDialogPane().getStyleClass().add("dialogo");
        if (stage != null && stage.getScene() != null) {
            dialogo.initOwner(stage);
        }
    }

    private static String hojaDeEstilos() {
        return Objects.requireNonNull(ViewNavigator.class.getResource(CSS)).toExternalForm();
    }
}
