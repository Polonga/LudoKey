package com.pablo.gamestore.ui;

import com.pablo.gamestore.service.OperationResult;
import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.animation.SequentialTransition;
import javafx.geometry.Bounds;
import javafx.scene.control.Label;
import javafx.stage.Popup;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.Locale;

/**
 * Aviso no intrusivo ("toast") en la parte inferior de la ventana que desaparece solo
 * (apartado 6.11: "muestran notificaciones no intrusivas"; CL-04 para los fallos de IA).
 */
public final class Notificacion {

    private enum Tipo { EXITO, AVISO, ERROR, INFO }

    private static Popup actual;

    private Notificacion() {
    }

    public static void exito(String mensaje) {
        mostrar(mensaje, Tipo.EXITO);
    }

    public static void aviso(String mensaje) {
        mostrar(mensaje, Tipo.AVISO);
    }

    public static void error(String mensaje) {
        mostrar(mensaje, Tipo.ERROR);
    }

    public static void info(String mensaje) {
        mostrar(mensaje, Tipo.INFO);
    }

    /** Muestra el mensaje de una operación de negocio en verde si salió bien o en rojo si no. */
    public static void resultado(OperationResult<?> r) {
        if (r.isSuccess()) {
            exito(r.getMessage());
        } else {
            error(r.getMessage());
        }
    }

    private static void mostrar(String mensaje, Tipo tipo) {
        Stage stage = ViewNavigator.getStage();
        if (stage == null || stage.getScene() == null) {
            return;
        }
        if (actual != null) {
            actual.hide();
        }
        Label etiqueta = new Label(mensaje);
        etiqueta.setWrapText(true);
        etiqueta.setMaxWidth(Math.min(620, stage.getWidth() - 80));
        etiqueta.getStylesheets().addAll(stage.getScene().getStylesheets());
        etiqueta.getStyleClass().addAll("toast", "toast-" + tipo.name().toLowerCase(Locale.ROOT));

        Popup popup = new Popup();
        popup.getContent().add(etiqueta);
        popup.setAutoFix(true);
        popup.show(stage);
        Bounds b = etiqueta.getBoundsInLocal();
        popup.setX(stage.getX() + (stage.getWidth() - b.getWidth()) / 2);
        popup.setY(stage.getY() + stage.getHeight() - b.getHeight() - 48);
        actual = popup;

        double segundos = tipo == Tipo.ERROR ? 6 : 4;
        FadeTransition salida = new FadeTransition(Duration.millis(400), etiqueta);
        salida.setFromValue(1);
        salida.setToValue(0);
        SequentialTransition animacion = new SequentialTransition(new PauseTransition(Duration.seconds(segundos)), salida);
        animacion.setOnFinished(e -> popup.hide());
        animacion.play();
    }
}
