package com.pablo.gamestore.controller;

import com.pablo.gamestore.dao.ClienteDAO;
import com.pablo.gamestore.dao.ClienteDAOImpl;
import com.pablo.gamestore.model.Cliente;
import com.pablo.gamestore.model.Reserva;
import com.pablo.gamestore.model.Transaccion;
import com.pablo.gamestore.model.Videojuego;
import com.pablo.gamestore.service.IaService;
import com.pablo.gamestore.service.OperationResult;
import com.pablo.gamestore.service.TiendaService;
import com.pablo.gamestore.util.SessionContext;
import com.pablo.gamestore.util.ViewNavigator;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Controlador de la vista de Tienda y Catálogo interactivo (CU-03, CU-05, CU-06, CU-07).
 */
public class TiendaController {

    @FXML private Label lblUsuario;
    @FXML private Label lblPuntos;
    @FXML private TextField txtBusqueda;
    @FXML private Button btnBuscarIa;
    @FXML private ComboBox<String> cbGenero;
    @FXML private Label lblEstadoFiltro;
    @FXML private ProgressIndicator progressIa;
    @FXML private FlowPane flowCatalogo;

    private final TiendaService tiendaService = new TiendaService();
    private final IaService iaService = new IaService();
    private final ClienteDAO clienteDAO = new ClienteDAOImpl();

    private Cliente clienteActual;

    @FXML
    public void initialize() {
        refrescarUsuarioYSaldo();

        // Inicializar selector de géneros
        cbGenero.setItems(FXCollections.observableArrayList(
                "TODOS", "RPG", "Acción", "Metroidvania", "Plataformas", "Simulación", "Rol"
        ));
        cbGenero.getSelectionModel().selectFirst();

        cargarCatalogo(tiendaService.getCatalogo(true));
    }

    private void refrescarUsuarioYSaldo() {
        clienteActual = SessionContext.getCurrentCliente();
        if (clienteActual != null) {
            // Sincronizar puntos desde BBDD
            clienteDAO.findById(clienteActual.getId()).ifPresent(c -> {
                clienteActual = c;
                SessionContext.loginCliente(c);
            });
            lblUsuario.setText("Jugador: " + clienteActual.getUsername());
            lblPuntos.setText("Puntos: " + clienteActual.getPuntosFidelidad() + " pts");
        } else {
            lblUsuario.setText("Modo Invitado");
            lblPuntos.setText("Puntos: 0 pts");
        }
    }

    private void cargarCatalogo(List<Videojuego> videojuegos) {
        flowCatalogo.getChildren().clear();
        if (videojuegos.isEmpty()) {
            Label vacio = new Label("No se encontraron videojuegos que coincidan con la búsqueda.");
            vacio.setStyle("-fx-text-fill: #95a5a6; -fx-font-size: 14px; -fx-padding: 30px;");
            flowCatalogo.getChildren().add(vacio);
            return;
        }

        for (Videojuego v : videojuegos) {
            flowCatalogo.getChildren().add(crearTarjetaJuego(v));
        }
    }

    private VBox crearTarjetaJuego(Videojuego v) {
        VBox card = new VBox(10);
        card.getStyleClass().add("game-card");
        card.setPrefWidth(340);
        card.setMaxWidth(340);

        // Cabecera de la tarjeta: Título y Badges
        HBox top = new HBox(8);
        top.setAlignment(Pos.CENTER_LEFT);

        Label lblTitulo = new Label(v.getTitulo());
        lblTitulo.getStyleClass().add("game-title");
        lblTitulo.setWrapText(true);
        HBox.setHgrow(lblTitulo, Priority.ALWAYS);

        Label lblPegi = new Label("+" + v.getPegi());
        lblPegi.getStyleClass().add("pegi-badge");

        top.getChildren().addAll(lblTitulo, lblPegi);

        // Tag de Género
        Label lblGenero = new Label(v.getGenero());
        lblGenero.getStyleClass().add("genre-tag");

        // Sinopsis
        Label lblSinopsis = new Label(v.getSinopsis());
        lblSinopsis.getStyleClass().add("game-synopsis");
        lblSinopsis.setMaxHeight(45);

        // Precios
        HBox precios = new HBox(12);
        precios.setAlignment(Pos.CENTER_LEFT);
        Label lblCompra = new Label(v.getPrecioVenta() + " € (Compra)");
        lblCompra.getStyleClass().add("price-tag");

        Label lblAlquiler = new Label(v.getPrecioAlquilerSemana() + " € / semana");
        lblAlquiler.getStyleClass().add("rent-tag");

        precios.getChildren().addAll(lblCompra, lblAlquiler);

        // Disponibilidad de Claves
        int stock = v.getClavesDisponibles();
        Label lblStock = new Label(stock > 0 ? "Stock: " + stock + " claves libres" : "¡AGOTADO! Disponible para reserva");
        lblStock.setStyle(stock > 0 ? "-fx-text-fill: #2ecc71; -fx-font-size: 11px;"
                                    : "-fx-text-fill: #e74c3c; -fx-font-size: 11px; -fx-font-weight: bold;");

        // Botones de Acción
        HBox botones = new HBox(8);
        botones.setAlignment(Pos.CENTER);

        if (stock > 0) {
            Button btnComprar = new Button("Comprar");
            btnComprar.getStyleClass().add("btn-success");
            btnComprar.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(btnComprar, Priority.ALWAYS);
            btnComprar.setOnAction(e -> abrirDialogoCompra(v));

            Button btnAlquilar = new Button("Alquilar");
            btnAlquilar.getStyleClass().add("btn-primary");
            btnAlquilar.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(btnAlquilar, Priority.ALWAYS);
            btnAlquilar.setOnAction(e -> abrirDialogoAlquiler(v));

            botones.getChildren().addAll(btnComprar, btnAlquilar);
        } else {
            Button btnReservar = new Button("Unirse a Lista de Espera (FIFO)");
            btnReservar.getStyleClass().add("btn-warning");
            btnReservar.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(btnReservar, Priority.ALWAYS);
            btnReservar.setOnAction(e -> abrirDialogoReserva(v));

            botones.getChildren().add(btnReservar);
        }

        card.getChildren().addAll(top, lblGenero, lblSinopsis, precios, lblStock, new Separator(), botones);
        return card;
    }

    private void abrirDialogoCompra(Videojuego v) {
        if (clienteActual == null) {
            ViewNavigator.showAlert(Alert.AlertType.WARNING, "Atención", "Inicia sesión", "Debes iniciar sesión para comprar.");
            return;
        }

        Dialog<Boolean> dialog = new Dialog<>();
        dialog.setTitle("Confirmar Compra Definitiva");
        dialog.setHeaderText("Adquisición permanente de: " + v.getTitulo());

        VBox content = new VBox(12);
        content.setPadding(new Insets(10));

        Label lblPrecio = new Label("Precio normal: " + v.getPrecioVenta() + " €");
        lblPrecio.setStyle("-fx-font-size: 14px; -fx-font-weight: bold;");

        CheckBox chkPuntos = new CheckBox("Canjear 100 puntos por 5,00 € de descuento directo (RN-05)");
        chkPuntos.setDisable(clienteActual.getPuntosFidelidad() < 100);
        if (clienteActual.getPuntosFidelidad() < 100) {
            chkPuntos.setText(chkPuntos.getText() + " (Tienes " + clienteActual.getPuntosFidelidad() + " pts)");
        }

        Label lblTotal = new Label("Total a pagar: " + v.getPrecioVenta() + " €");
        lblTotal.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2ecc71;");

        chkPuntos.setOnAction(e -> {
            if (chkPuntos.isSelected()) {
                BigDecimal tot = v.getPrecioVenta().subtract(new BigDecimal("5.00"));
                if (tot.compareTo(BigDecimal.ZERO) < 0) tot = BigDecimal.ZERO;
                lblTotal.setText("Total con descuento: " + tot + " €");
            } else {
                lblTotal.setText("Total a pagar: " + v.getPrecioVenta() + " €");
            }
        });

        content.getChildren().addAll(lblPrecio, chkPuntos, new Separator(), lblTotal);
        dialog.getDialogPane().setContent(content);

        ButtonType btnConfirmar = new ButtonType("Confirmar Compra", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(btnConfirmar, ButtonType.CANCEL);

        dialog.setResultConverter(btnType -> btnType == btnConfirmar ? chkPuntos.isSelected() : null);

        Optional<Boolean> result = dialog.showAndWait();
        result.ifPresent(canje -> {
            OperationResult<Transaccion> op = tiendaService.comprarVideojuego(clienteActual.getId(), v.getId(), canje);
            if (op.isSuccess()) {
                ViewNavigator.showAlert(Alert.AlertType.INFORMATION, "¡Compra Exitosa!", "Título añadido a tu biblioteca", op.getMessage());
                refrescarUsuarioYSaldo();
                cargarCatalogo(tiendaService.getCatalogo(true));
            } else {
                ViewNavigator.showAlert(Alert.AlertType.ERROR, "Error en la compra", "No se pudo completar la operación", op.getMessage());
            }
        });
    }

    private void abrirDialogoAlquiler(Videojuego v) {
        if (clienteActual == null) {
            ViewNavigator.showAlert(Alert.AlertType.WARNING, "Atención", "Inicia sesión", "Debes iniciar sesión para alquilar.");
            return;
        }

        Dialog<Boolean> dialog = new Dialog<>();
        dialog.setTitle("Contratar Alquiler Temporal");
        dialog.setHeaderText("Alquiler semanal de: " + v.getTitulo());

        VBox content = new VBox(12);
        content.setPadding(new Insets(10));

        HBox semBox = new HBox(10);
        semBox.setAlignment(Pos.CENTER_LEFT);
        Label lblSem = new Label("Número de semanas:");
        Spinner<Integer> spSemanas = new Spinner<>(1, 12, 1);
        semBox.getChildren().addAll(lblSem, spSemanas);

        Label lblVencimiento = new Label("Fecha límite de acceso: " + LocalDate.now().plusDays(7));
        lblVencimiento.setStyle("-fx-text-fill: #3498db; -fx-font-weight: bold;");

        CheckBox chkPuntos = new CheckBox("Canjear 100 puntos por 5,00 € de descuento (RN-05)");
        chkPuntos.setDisable(clienteActual.getPuntosFidelidad() < 100);

        Label lblTotal = new Label("Importe total: " + v.getPrecioAlquilerSemana() + " €");
        lblTotal.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #2ecc71;");

        Runnable recalculate = () -> {
            int sem = spSemanas.getValue();
            lblVencimiento.setText("Fecha límite de acceso: " + LocalDate.now().plusDays(sem * 7L));
            BigDecimal subtotal = v.getPrecioAlquilerSemana().multiply(BigDecimal.valueOf(sem));
            BigDecimal tot = subtotal;
            if (chkPuntos.isSelected()) {
                tot = tot.subtract(new BigDecimal("5.00"));
                if (tot.compareTo(BigDecimal.ZERO) < 0) tot = BigDecimal.ZERO;
            }
            lblTotal.setText("Importe total: " + tot + " €");
        };

        spSemanas.valueProperty().addListener((obs, oldV, newV) -> recalculate.run());
        chkPuntos.setOnAction(e -> recalculate.run());

        content.getChildren().addAll(semBox, lblVencimiento, chkPuntos, new Separator(), lblTotal);
        dialog.getDialogPane().setContent(content);

        ButtonType btnConfirmar = new ButtonType("Confirmar Alquiler", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(btnConfirmar, ButtonType.CANCEL);

        dialog.setResultConverter(btnType -> btnType == btnConfirmar ? chkPuntos.isSelected() : null);

        Optional<Boolean> result = dialog.showAndWait();
        result.ifPresent(canje -> {
            int semanas = spSemanas.getValue();
            OperationResult<Transaccion> op = tiendaService.alquilarVideojuego(clienteActual.getId(), v.getId(), semanas, canje);
            if (op.isSuccess()) {
                ViewNavigator.showAlert(Alert.AlertType.INFORMATION, "¡Alquiler Confirmado!", "Licencia temporal activada", op.getMessage());
                refrescarUsuarioYSaldo();
                cargarCatalogo(tiendaService.getCatalogo(true));
            } else {
                ViewNavigator.showAlert(Alert.AlertType.ERROR, "Restricción de Negocio", "No se pudo tramitar el alquiler", op.getMessage());
            }
        });
    }

    private void abrirDialogoReserva(Videojuego v) {
        if (clienteActual == null) return;
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Inscribirse en Lista de Espera");
        confirm.setHeaderText("Rotura de stock para: " + v.getTitulo());
        confirm.setContentText("¿Deseas inscribirte en la cola de reservas FIFO (RN-04)? Se te asignará la primera clave libre que devuelva un alquiler o ingrese el administrador.");

        Optional<ButtonType> res = confirm.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            OperationResult<Reserva> op = tiendaService.reservarVideojuego(clienteActual.getId(), v.getId());
            if (op.isSuccess()) {
                ViewNavigator.showAlert(Alert.AlertType.INFORMATION, "Reserva Registrada", "En cola de espera", op.getMessage());
            } else {
                ViewNavigator.showAlert(Alert.AlertType.WARNING, "Aviso", "No se pudo registrar la reserva", op.getMessage());
            }
        }
    }

    @FXML
    private void handleBuscarIA() {
        String query = txtBusqueda.getText();
        if (query == null || query.trim().isEmpty()) {
            lblEstadoFiltro.setText("Por favor, introduce una descripción para la búsqueda con IA.");
            return;
        }

        progressIa.setVisible(true);
        btnBuscarIa.setDisable(true);
        lblEstadoFiltro.setText("Consultando a la IA recomendaciones para: \"" + query + "\"...");

        iaService.buscarSemanticoAsync(query).thenAccept(recomendados -> {
            Platform.runLater(() -> {
                progressIa.setVisible(false);
                btnBuscarIa.setDisable(false);
                lblEstadoFiltro.setText("Recomendaciones de IA para: \"" + query + "\" (" + recomendados.size() + " títulos encontrados)");
                cargarCatalogo(recomendados);
            });
        });
    }

    @FXML
    private void handleBuscarTexto() {
        String q = txtBusqueda.getText();
        String gen = cbGenero.getValue();
        List<Videojuego> lista = tiendaService.buscarVideojuegos(q, gen);
        lblEstadoFiltro.setText("Filtro por texto: \"" + q + "\" (" + lista.size() + " resultados)");
        cargarCatalogo(lista);
    }

    @FXML
    private void handleFiltrarGenero() {
        String gen = cbGenero.getValue();
        String q = txtBusqueda.getText();
        List<Videojuego> lista = tiendaService.buscarVideojuegos(q, gen);
        lblEstadoFiltro.setText("Filtrado por género: " + gen + " (" + lista.size() + " resultados)");
        cargarCatalogo(lista);
    }

    @FXML
    private void handleResetCatalogo() {
        txtBusqueda.setText("");
        cbGenero.getSelectionModel().selectFirst();
        lblEstadoFiltro.setText("Mostrando catálogo completo disponible");
        cargarCatalogo(tiendaService.getCatalogo(true));
    }

    @FXML
    private void handleIrBiblioteca() {
        ViewNavigator.loadView("/com/pablo/gamestore/views/biblioteca-view.fxml", "Mi Biblioteca", 1150, 750);
    }

    @FXML
    private void handleLogout() {
        SessionContext.logout();
        ViewNavigator.loadView("/com/pablo/gamestore/views/login-view.fxml", "Iniciar Sesión", 480, 580);
    }
}
