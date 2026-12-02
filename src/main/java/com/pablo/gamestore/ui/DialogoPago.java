package com.pablo.gamestore.ui;

import com.pablo.gamestore.dto.ImporteDTO;
import com.pablo.gamestore.model.Cliente;
import com.pablo.gamestore.model.ReglasNegocio;
import com.pablo.gamestore.util.Formatos;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;

/**
 * Diálogo modal de confirmación de pago (apartado 6.13: "panel de confirmación modal").
 *
 * Lo usan la compra, el alquiler, la prórroga y la reactivación. Muestra los datos de la
 * operación, el selector de semanas (si hace falta), la casilla de canje de puntos (RN-05)
 * y el desglose del importe, que se recalcula al cambiar cualquiera de los dos.
 * Antes cada uno de esos cuatro diálogos repetía este mismo código.
 */
public final class DialogoPago {

    /** Lo que ha elegido el cliente al confirmar. */
    public record Eleccion(int semanas, boolean canjearPuntos) {
    }

    private DialogoPago() {
    }

    /**
     * @param datos           filas informativas (precio, fechas...)
     * @param conSemanas      true para mostrar el selector de 1 a 2 semanas
     * @param cliente         para saber si puede canjear puntos
     * @param calcularResumen recibe (semanas, canjear) y devuelve el texto del desglose
     * @param aviso           nota explicativa al final (puede ser null)
     * @return la elección del cliente, o vacío si cancela (FA-01: no se toca nada)
     */
    public static Optional<Eleccion> mostrar(String titulo, String cabecera, List<Node> datos, boolean conSemanas,
                                             Cliente cliente, BiFunction<Integer, Boolean, String> calcularResumen,
                                             String aviso, String textoAceptar) {
        Spinner<Integer> semanas = new Spinner<>(1, ReglasNegocio.MAX_SEMANAS_POR_OPERACION, 1);
        semanas.setPrefWidth(90);

        CheckBox canje = new CheckBox("Canjear " + ReglasNegocio.PUNTOS_POR_CANJE + " puntos por "
                + Formatos.euros(ReglasNegocio.DESCUENTO_POR_CANJE) + " de descuento (tienes "
                + cliente.getPuntosFidelidad() + ")");
        canje.setDisable(!cliente.puedeCanjearPuntos());

        Label resumen = new Label();
        resumen.getStyleClass().add("summary");
        resumen.setMaxWidth(Double.MAX_VALUE);
        Runnable recalcular = () -> resumen.setText(calcularResumen.apply(semanas.getValue(), canje.isSelected()));
        semanas.valueProperty().addListener((o, antes, ahora) -> recalcular.run());
        canje.setOnAction(e -> recalcular.run());
        recalcular.run();

        List<Node> filas = new ArrayList<>(datos);
        if (conSemanas) {
            HBox fila = new HBox(10, Componentes.etiquetaCampo("Semanas (7 días cada una)"), semanas);
            fila.setAlignment(Pos.CENTER_LEFT);
            filas.add(fila);
        }
        filas.add(canje);
        filas.add(resumen);
        if (aviso != null) {
            filas.add(Componentes.nota(aviso));
        }

        VBox contenido = new VBox(14);
        contenido.getChildren().setAll(filas);
        if (!Dialogos.confirmar(titulo, cabecera, contenido, textoAceptar)) {
            return Optional.empty();
        }
        return Optional.of(new Eleccion(semanas.getValue(), canje.isSelected()));
    }

    /** Texto del desglose: subtotal, recargo, descuento, total y puntos que se ganan. */
    public static String desglose(ImporteDTO imp, String lineaExtra) {
        StringBuilder sb = new StringBuilder();
        sb.append("Subtotal: ").append(Formatos.euros(imp.subtotal()));
        if (imp.recargo().signum() > 0) {
            sb.append("\nRecargo por demora: +").append(Formatos.euros(imp.recargo()));
        }
        if (imp.descuento().signum() > 0) {
            sb.append("\nDescuento por puntos: −").append(Formatos.euros(imp.descuento()));
        }
        sb.append("\nTOTAL: ").append(Formatos.euros(imp.total()));
        sb.append("\nGanarás ").append(imp.puntosGanados()).append(" puntos");
        if (lineaExtra != null) {
            sb.append("\n").append(lineaExtra);
        }
        return sb.toString();
    }
}
