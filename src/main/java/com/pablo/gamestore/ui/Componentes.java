package com.pablo.gamestore.ui;

import com.pablo.gamestore.model.Cliente;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * Piezas visuales reutilizadas en varias pantallas (antes cada controlador
 * construía las suyas con estilos en línea repetidos).
 */
public final class Componentes {

    /** Paletas de las "carátulas" generadas: el color depende del género para que sea estable. */
    private static final String[] PORTADAS = {"cover-1", "cover-2", "cover-3", "cover-4", "cover-5", "cover-6"};

    private Componentes() {
    }

    public static Label chip(String texto, String... clases) {
        Label l = new Label(texto);
        l.getStyleClass().add("chip");
        l.getStyleClass().addAll(clases);
        return l;
    }

    /** Etiqueta de campo de formulario. */
    public static Label etiquetaCampo(String texto) {
        Label l = new Label(texto);
        l.getStyleClass().add("field-label");
        return l;
    }

    /** Fila "etiqueta  valor" para los diálogos de confirmación. */
    public static HBox filaDato(String etiqueta, String valor) {
        Label e = etiquetaCampo(etiqueta);
        e.setMinWidth(90);
        Label v = new Label(valor);
        v.getStyleClass().add("value");
        HBox fila = new HBox(10, e, v);
        fila.setAlignment(Pos.CENTER_LEFT);
        return fila;
    }

    /** Recuadro con un texto explicativo. */
    public static Label nota(String texto) {
        Label l = new Label(texto);
        l.getStyleClass().add("note");
        l.setWrapText(true);
        return l;
    }

    /** Chips de la barra superior: usuario, puntos y aviso de cuenta restringida (tienda y biblioteca). */
    public static void cabeceraCliente(Cliente c, Label usuario, Label puntos, Label sancion) {
        usuario.setText("👤 " + c.getUsername());
        puntos.setText("★ " + c.getPuntosFidelidad() + " puntos");
        sancion.setVisible(c.isSancionado());
        sancion.setManaged(c.isSancionado());
    }

    public static Label pegi(int pegi) {
        Label l = new Label("PEGI " + pegi);
        l.getStyleClass().addAll("pegi", "pegi-" + pegi);
        return l;
    }

    /**
     * Carátula de la tarjeta. El catálogo no guarda imágenes, así que se dibuja un
     * bloque de color con las iniciales del título (no se inventa ninguna portada).
     */
    public static StackPane portada(String titulo, String genero, double alto) {
        StackPane p = new StackPane();
        p.getStyleClass().addAll("cover", PORTADAS[Math.abs(genero.toLowerCase().hashCode()) % PORTADAS.length]);
        p.setMinHeight(alto);
        p.setPrefHeight(alto);
        Label iniciales = new Label(iniciales(titulo));
        iniciales.getStyleClass().add("cover-text");
        p.getChildren().add(iniciales);
        return p;
    }

    /** Mensaje centrado para listas vacías. */
    public static VBox vacio(String titulo, String detalle) {
        Label t = new Label(titulo);
        t.getStyleClass().add("empty-title");
        Label d = new Label(detalle);
        d.getStyleClass().add("muted");
        d.setWrapText(true);
        VBox box = new VBox(6, t, d);
        box.setAlignment(Pos.CENTER);
        box.getStyleClass().add("empty-state");
        return box;
    }

    private static String iniciales(String titulo) {
        StringBuilder sb = new StringBuilder();
        for (String palabra : titulo.replaceAll("['’]", "").replaceAll("[^\\p{L}\\p{N} ]", " ").trim().split("\\s+")) {
            if (!palabra.isEmpty() && sb.length() < 3) {
                sb.append(Character.toUpperCase(palabra.charAt(0)));
            }
        }
        return sb.toString();
    }
}
