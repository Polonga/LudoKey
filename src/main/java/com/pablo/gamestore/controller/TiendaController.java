package com.pablo.gamestore.controller;

import com.pablo.gamestore.config.AppConfig;
import com.pablo.gamestore.dto.ContextoClienteDTO;
import com.pablo.gamestore.model.Cliente;
import com.pablo.gamestore.model.ReglasNegocio;
import com.pablo.gamestore.model.Videojuego;
import com.pablo.gamestore.security.SessionContext;
import com.pablo.gamestore.service.CalculadoraImportes;
import com.pablo.gamestore.service.IaService;
import com.pablo.gamestore.service.TiendaService;
import com.pablo.gamestore.ui.Componentes;
import com.pablo.gamestore.ui.DialogoPago;
import com.pablo.gamestore.ui.Dialogos;
import com.pablo.gamestore.ui.Notificacion;
import com.pablo.gamestore.ui.ViewNavigator;
import com.pablo.gamestore.ui.Vista;
import com.pablo.gamestore.util.Formatos;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Tienda y catálogo (CU-03, CU-05, CU-06, CU-07).
 * Solo se ocupa de la presentación; las reglas están en TiendaService.
 */
public class TiendaController {

    /** Rangos del filtro de precio (apartado 6.13: "filtros tradicionales (género, rango de precio)"). */
    private enum RangoPrecio {
        TODOS("Cualquier precio", null, null),
        HASTA_15("Hasta 15 €", null, "15"),
        DE_15_A_30("15 € – 30 €", "15", "30"),
        DE_30_A_50("30 € – 50 €", "30", "50"),
        MAS_DE_50("Más de 50 €", "50", null);

        final String texto;
        final BigDecimal min;
        final BigDecimal max;

        RangoPrecio(String texto, String min, String max) {
            this.texto = texto;
            this.min = min == null ? null : new BigDecimal(min);
            this.max = max == null ? null : new BigDecimal(max);
        }

        @Override
        public String toString() {
            return texto;
        }
    }

    private static final String TODOS_GENEROS = "Todos los géneros";

    @FXML private Label lblMarca;
    @FXML private Label lblUsuario;
    @FXML private Label lblPuntos;
    @FXML private Label lblSancion;
    @FXML private TextField txtBusqueda;
    @FXML private Button btnBuscarIa;
    @FXML private ComboBox<String> cbGenero;
    @FXML private ComboBox<RangoPrecio> cbPrecio;
    @FXML private Label lblEstadoFiltro;
    @FXML private ProgressIndicator progressIa;
    @FXML private FlowPane flowCatalogo;

    private final TiendaService tiendaService = new TiendaService();
    private final IaService iaService = new IaService();

    private ContextoClienteDTO contexto;
    private List<Videojuego> ultimoListado = new ArrayList<>();

    @FXML
    public void initialize() {
        lblMarca.setText(AppConfig.NOMBRE_APP);
        List<String> generos = new ArrayList<>();
        generos.add(TODOS_GENEROS);
        generos.addAll(tiendaService.getGeneros()); // Géneros reales del catálogo, no una lista fija
        cbGenero.getItems().setAll(generos);
        cbGenero.getSelectionModel().selectFirst();
        cbPrecio.getItems().setAll(RangoPrecio.values());
        cbPrecio.getSelectionModel().selectFirst();

        if (!iaService.estaDisponible()) {
            btnBuscarIa.setTooltip(new Tooltip("IA no configurada (falta GEMINI_API_KEY en .env): se usará el filtro por texto."));
        }
        refrescarContexto();
        mostrarCatalogo(tiendaService.getCatalogo(), "Catálogo completo");
    }

    // ------------------------------------------------------------------
    // Cabecera y tarjetas
    // ------------------------------------------------------------------

    private void refrescarContexto() {
        Cliente sesion = SessionContext.getCliente();
        contexto = tiendaService.getContextoCliente(sesion.getId());
        SessionContext.iniciarCliente(contexto.cliente());
        Componentes.cabeceraCliente(contexto.cliente(), lblUsuario, lblPuntos, lblSancion);
    }

    private void mostrarCatalogo(List<Videojuego> juegos, String descripcion) {
        ultimoListado = juegos;
        lblEstadoFiltro.setText(descripcion + " · " + juegos.size() + (juegos.size() == 1 ? " título" : " títulos"));
        flowCatalogo.getChildren().clear();
        if (juegos.isEmpty()) {
            flowCatalogo.getChildren().add(Componentes.vacio("No hay resultados",
                    "Prueba con otras palabras o limpia los filtros."));
            return;
        }
        for (Videojuego v : juegos) {
            flowCatalogo.getChildren().add(crearTarjeta(v));
        }
    }

    private void recargar() {
        refrescarContexto();
        // Se vuelve a pedir el stock de los mismos títulos que se estaban viendo
        List<Integer> ids = ultimoListado.stream().map(Videojuego::getId).toList();
        List<Videojuego> actualizados = tiendaService.getCatalogo().stream().filter(v -> ids.contains(v.getId())).toList();
        List<Videojuego> ordenados = new ArrayList<>();
        for (Integer id : ids) {
            actualizados.stream().filter(v -> v.getId() == id).findFirst().ifPresent(ordenados::add);
        }
        mostrarCatalogo(ordenados, lblEstadoFiltro.getText().split(" · ")[0]);
    }

    private VBox crearTarjeta(Videojuego v) {
        VBox card = new VBox(10);
        card.getStyleClass().add("game-card");
        card.setPrefWidth(268);

        Label titulo = new Label(v.getTitulo());
        titulo.getStyleClass().add("game-title");
        titulo.setWrapText(true);
        titulo.setMinHeight(Region.USE_PREF_SIZE);

        HBox etiquetas = new HBox(6, Componentes.chip(v.getGenero(), "chip-genre"), Componentes.pegi(v.getPegi()));
        etiquetas.setAlignment(Pos.CENTER_LEFT);

        Label sinopsis = new Label(v.getSinopsis() == null ? "" : v.getSinopsis());
        sinopsis.getStyleClass().add("game-synopsis");
        sinopsis.setWrapText(true);
        sinopsis.setPrefHeight(54);
        sinopsis.setMinHeight(54);
        sinopsis.setMaxHeight(54);
        sinopsis.setTooltip(new Tooltip(v.getSinopsis()));

        GridPane precios = new GridPane();
        precios.setHgap(16);
        precios.add(etiquetaPequena("Compra"), 0, 0);
        precios.add(etiquetaPequena("Alquiler"), 1, 0);
        Label compra = new Label(Formatos.euros(v.getPrecioVenta()));
        compra.getStyleClass().add("price");
        Label alquiler = new Label(Formatos.euros(v.getPrecioAlquilerSemana()) + "/sem");
        alquiler.getStyleClass().add("price-rent");
        precios.add(compra, 0, 1);
        precios.add(alquiler, 1, 1);

        Region espacio = new Region();
        VBox.setVgrow(espacio, Priority.ALWAYS);

        VBox cuerpo = new VBox(8, titulo, etiquetas, sinopsis, precios, espacio, crearEstadoYAcciones(v));
        cuerpo.getStyleClass().add("game-card-body");
        VBox.setVgrow(cuerpo, Priority.ALWAYS);

        card.getChildren().addAll(Componentes.portada(v.getTitulo(), v.getGenero(), 96), cuerpo);
        return card;
    }

    /** Botones según la situación del cliente con ese juego (RN-01, RN-03, RN-04, RN-06, CL-01). */
    private VBox crearEstadoYAcciones(Videojuego v) {
        int id = v.getId();
        Label estado = new Label();
        estado.getStyleClass().add("stock");
        HBox botones = new HBox(8);

        if (contexto.juegosEnBiblioteca().contains(id)) {
            estado.setText("✔ Ya está en tu biblioteca");
            estado.getStyleClass().add("stock-owned");
            Button ver = boton("Ver en biblioteca", "btn-ghost");
            ver.setOnAction(e -> ViewNavigator.mostrar(Vista.BIBLIOTECA));
            botones.getChildren().add(ver);
        } else if (contexto.juegosApartados().contains(id)) {
            estado.setText("★ Clave reservada para ti");
            estado.getStyleClass().add("stock-reserved");
            botones.getChildren().addAll(botonComprar(v), botonAlquilar(v));
        } else if (v.hayStock()) {
            estado.setText(v.getClavesDisponibles() + (v.getClavesDisponibles() == 1 ? " clave disponible" : " claves disponibles"));
            estado.getStyleClass().add("stock-ok");
            botones.getChildren().addAll(botonComprar(v), botonAlquilar(v));
        } else if (contexto.juegosEnCola().contains(id)) {
            estado.setText("⏳ Estás en la lista de espera");
            estado.getStyleClass().add("stock-wait");
            Button enCola = boton("En lista de espera", "btn-ghost");
            enCola.setDisable(true);
            botones.getChildren().add(enCola);
        } else {
            estado.setText("Agotado");
            estado.getStyleClass().add("stock-out");
            Button reservar = boton("Apuntarme a la lista de espera", "btn-warning");
            reservar.setOnAction(e -> reservar(v, reservar));
            botones.getChildren().add(reservar);
        }
        return new VBox(8, estado, botones);
    }

    private Button botonComprar(Videojuego v) {
        Button b = boton("Comprar", "btn-success");
        b.setOnAction(e -> abrirCompra(v, b));
        return b;
    }

    private Button botonAlquilar(Videojuego v) {
        Button b = boton("Alquilar", "btn-primary");
        // E-01 del CU-03: si no puede alquilar se le explica el motivo en lugar de abrir el diálogo de pago
        if (contexto.cliente().isSancionado()) {
            b.getStyleClass().add("btn-blocked");
            b.setOnAction(e -> Notificacion.aviso("Tu cuenta tiene una restricción por impago (RN-03): "
                    + "no puedes contratar alquileres hasta que el administrador la regularice."));
        } else if (contexto.alquileresVigentes() >= ReglasNegocio.MAX_ALQUILERES_SIMULTANEOS) {
            b.getStyleClass().add("btn-blocked");
            b.setOnAction(e -> Notificacion.aviso("Ya tienes " + ReglasNegocio.MAX_ALQUILERES_SIMULTANEOS
                    + " alquileres activos, el máximo permitido (RN-01)."));
        } else {
            b.setOnAction(e -> abrirAlquiler(v, b));
        }
        return b;
    }

    private static Button boton(String texto, String estilo) {
        Button b = new Button(texto);
        b.getStyleClass().add(estilo);
        b.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(b, Priority.ALWAYS);
        return b;
    }

    private static Label etiquetaPequena(String texto) {
        Label l = new Label(texto.toUpperCase());
        l.getStyleClass().add("overline");
        return l;
    }

    // ------------------------------------------------------------------
    // CU-06 Compra definitiva
    // ------------------------------------------------------------------

    private void abrirCompra(Videojuego v, Button origen) {
        Cliente c = contexto.cliente();
        DialogoPago.mostrar("Compra definitiva", v.getTitulo(),
                        List.of(Componentes.filaDato("Modalidad", "Licencia permanente"),
                                Componentes.filaDato("Precio", Formatos.euros(v.getPrecioVenta()))),
                        false, c,
                        (semanas, canje) -> DialogoPago.desglose(
                                tiendaService.presupuestoCompra(v, canje, c.getPuntosFidelidad()), null),
                        null, "Pagar y obtener clave")
                .ifPresent(eleccion -> {
                    origen.setDisable(true); // CL-02: evita un segundo cobro por doble clic
                    Notificacion.resultado(tiendaService.comprar(c.getId(), v.getId(), eleccion.canjearPuntos()));
                    recargar();
                });
    }

    // ------------------------------------------------------------------
    // CU-03 Alquiler por semanas
    // ------------------------------------------------------------------

    private void abrirAlquiler(Videojuego v, Button origen) {
        Cliente c = contexto.cliente();
        DialogoPago.mostrar("Alquiler temporal", v.getTitulo(),
                        List.of(Componentes.filaDato("Tarifa", Formatos.euros(v.getPrecioAlquilerSemana()) + " por semana")),
                        true, c,
                        (semanas, canje) -> DialogoPago.desglose(
                                tiendaService.presupuestoAlquiler(v, semanas, canje, c.getPuntosFidelidad()),
                                "Acceso hasta: " + Formatos.fechaHora(
                                        CalculadoraImportes.sumarSemanas(LocalDateTime.now(), semanas))),
                        "Puedes alquilarlo 1 o 2 semanas. Cuando le queden 3 días o menos podrás extenderlo UNA vez "
                                + "(1 o 2 semanas más). Si vence sin extenderlo, tienes 3 días de cortesía para reactivarlo "
                                + "con un recargo de 1,50 €/día; después la licencia se revoca.",
                        "Pagar y activar alquiler")
                .ifPresent(eleccion -> {
                    origen.setDisable(true);
                    Notificacion.resultado(tiendaService.alquilar(c.getId(), v.getId(),
                            eleccion.semanas(), eleccion.canjearPuntos()));
                    recargar();
                });
    }

    // ------------------------------------------------------------------
    // CU-05 Reserva
    // ------------------------------------------------------------------

    private void reservar(Videojuego v, Button origen) {
        if (Dialogos.confirmar("Lista de espera", v.getTitulo(), "No quedan claves de este título. Al apuntarte, "
                + "la primera clave que quede libre (por un alquiler vencido o un lote nuevo) se apartará para ti por "
                + "orden de llegada. Después podrás comprarla o alquilarla desde la tienda. Apuntarse es gratis.",
                "Apuntarme")) {
            origen.setDisable(true);
            Notificacion.resultado(tiendaService.reservar(contexto.cliente().getId(), v.getId()));
            recargar();
        }
    }

    // ------------------------------------------------------------------
    // Búsqueda (CU-07 con IA y filtros tradicionales)
    // ------------------------------------------------------------------

    @FXML
    private void handleBuscarIA() {
        String consulta = txtBusqueda.getText() == null ? "" : txtBusqueda.getText().trim();
        if (consulta.isEmpty()) {
            Notificacion.info("Escribe qué tipo de juego buscas para que la IA te recomiende.");
            return;
        }
        if (!iaService.estaDisponible()) {
            Notificacion.aviso("La IA no está configurada. Te mostramos la búsqueda por texto y filtros.");
            handleBuscarTexto();
            return;
        }
        progressIa.setVisible(true);
        btnBuscarIa.setDisable(true);
        lblEstadoFiltro.setText("Consultando a la IA…");

        iaService.recomendar(consulta, tiendaService.getCatalogo()).thenAccept(resultado -> Platform.runLater(() -> {
            progressIa.setVisible(false);
            btnBuscarIa.setDisable(false);
            if (resultado.isPresent()) {
                mostrarCatalogo(resultado.get(), "Recomendaciones de la IA para «" + consulta + "»");
            } else {
                // CL-04: sin respuesta en 4 s → aviso no intrusivo y búsqueda tradicional
                Notificacion.aviso("La IA no ha respondido a tiempo. Mostrando resultados por texto y filtros.");
                handleBuscarTexto();
            }
        }));
    }

    @FXML
    private void handleBuscarTexto() {
        aplicarFiltros();
    }

    @FXML
    private void handleFiltros() {
        aplicarFiltros();
    }

    private void aplicarFiltros() {
        String texto = txtBusqueda.getText();
        String genero = TODOS_GENEROS.equals(cbGenero.getValue()) ? null : cbGenero.getValue();
        RangoPrecio rango = cbPrecio.getValue() == null ? RangoPrecio.TODOS : cbPrecio.getValue();
        List<Videojuego> lista = tiendaService.buscar(texto, genero, rango.min, rango.max);

        List<String> partes = new ArrayList<>();
        if (texto != null && !texto.isBlank()) partes.add("«" + texto.trim() + "»");
        if (genero != null) partes.add(genero);
        if (rango != RangoPrecio.TODOS) partes.add(rango.texto);
        mostrarCatalogo(lista, partes.isEmpty() ? "Catálogo completo" : "Filtro: " + String.join(" · ", partes));
    }

    @FXML
    private void handleResetCatalogo() {
        txtBusqueda.clear();
        cbGenero.getSelectionModel().selectFirst();
        cbPrecio.getSelectionModel().selectFirst();
        mostrarCatalogo(tiendaService.getCatalogo(), "Catálogo completo");
    }

    @FXML
    private void handleIrBiblioteca() {
        ViewNavigator.mostrar(Vista.BIBLIOTECA);
    }

    @FXML
    private void handleLogout() {
        ViewNavigator.cerrarSesion();
    }
}
