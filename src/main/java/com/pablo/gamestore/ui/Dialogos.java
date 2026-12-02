package com.pablo.gamestore.ui;

import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.layout.Region;

/**
 * Diálogos modales con el tema de la aplicación. Se reservan para confirmaciones
 * (el documento pide un "panel de confirmación modal" antes de pagar) y errores graves;
 * los avisos normales usan {@link Notificacion}, que no interrumpe.
 */
public final class Dialogos {

    private Dialogos() {
    }

    /** Confirmación con un texto. */
    public static boolean confirmar(String titulo, String cabecera, String texto, String textoAceptar) {
        return confirmar(titulo, cabecera, Componentes.nota(texto), textoAceptar);
    }

    /** Confirmación con un contenido cualquiera (formularios, desgloses...). */
    public static boolean confirmar(String titulo, String cabecera, Node contenido, String textoAceptar) {
        Dialog<ButtonType> dialogo = new Dialog<>();
        dialogo.setTitle(titulo);
        dialogo.setHeaderText(cabecera);
        ButtonType aceptar = new ButtonType(textoAceptar, ButtonBar.ButtonData.OK_DONE);
        dialogo.getDialogPane().getButtonTypes().addAll(aceptar, new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE));
        if (contenido instanceof Region region) {
            region.setPrefWidth(440);
        }
        dialogo.getDialogPane().setContent(contenido);
        ViewNavigator.estilizar(dialogo);
        return dialogo.showAndWait().orElse(ButtonType.CANCEL) == aceptar;
    }

    public static void error(String cabecera, String texto) {
        Alert alerta = new Alert(Alert.AlertType.ERROR, texto, ButtonType.OK);
        alerta.setTitle("Error");
        alerta.setHeaderText(cabecera);
        ViewNavigator.estilizar(alerta);
        alerta.showAndWait();
    }
}
