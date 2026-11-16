package com.pablo.gamestore.controller;

import com.pablo.gamestore.model.Videojuego;
import com.pablo.gamestore.service.AdminService;
import com.pablo.gamestore.service.IaService;
import com.pablo.gamestore.service.OperationResult;
import com.pablo.gamestore.service.TiendaService;
import com.pablo.gamestore.util.SessionContext;
import com.pablo.gamestore.util.ViewNavigator;
import javafx.application.Platform;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.*;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Controlador del panel de administración (CU-02, RF-01, RF-02, RF-03, RN-04).
 */
public class AdminController {

    // Pestaña 1: Alta asistida por IA
    @FXML private TextField txtTitulo;
    @FXML private TextField txtGenero;
    @FXML private Spinner<Integer> spPegi;
    @FXML private TextArea txtSinopsis;
    @FXML private TextField txtPrecioVenta;
    @FXML private TextField txtPrecioAlquiler;
    @FXML private Button btnIaAutocompletar;
    @FXML private ProgressIndicator progressIa;

    // Pestaña 2: Inyección de Claves
    @FXML private ComboBox<Videojuego> cbJuegosClaves;
    @FXML private TextArea txtLoteClaves;

    // Pestaña 3: Tabla de Videojuegos
    @FXML private TableView<Videojuego> tableJuegos;
    @FXML private TableColumn<Videojuego, Integer> colId;
    @FXML private TableColumn<Videojuego, String> colTitulo;
    @FXML private TableColumn<Videojuego, String> colGenero;
    @FXML private TableColumn<Videojuego, Integer> colPegi;
    @FXML private TableColumn<Videojuego, BigDecimal> colPrecioVenta;
    @FXML private TableColumn<Videojuego, BigDecimal> colPrecioAlq;
    @FXML private TableColumn<Videojuego, Integer> colStock;
    @FXML private TableColumn<Videojuego, Boolean> colActivo;

    private final AdminService adminService = new AdminService();
    private final TiendaService tiendaService = new TiendaService();
    private final IaService iaService = new IaService();

    @FXML
    public void initialize() {
        // Configurar Spinner PEGI con valores oficiales
        SpinnerValueFactory<Integer> pegiFactory = new SpinnerValueFactory.IntegerSpinnerValueFactory(3, 18, 16, 1);
        spPegi.setValueFactory(pegiFactory);

        configurarTabla();
        refrescarDatos();
    }

    private void configurarTabla() {
        colId.setCellValueFactory(cell -> new SimpleIntegerProperty(cell.getValue().getId()).asObject());
        colTitulo.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getTitulo()));
        colGenero.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getGenero()));
        colPegi.setCellValueFactory(cell -> new SimpleIntegerProperty(cell.getValue().getPegi()).asObject());
        colPrecioVenta.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue().getPrecioVenta()));
        colPrecioAlq.setCellValueFactory(cell -> new SimpleObjectProperty<>(cell.getValue().getPrecioAlquilerSemana()));
        colStock.setCellValueFactory(cell -> new SimpleIntegerProperty(cell.getValue().getClavesDisponibles()).asObject());
        colActivo.setCellValueFactory(cell -> new SimpleBooleanProperty(cell.getValue().isActivo()));
    }

    private void refrescarDatos() {
        List<Videojuego> lista = tiendaService.getCatalogo(false);
        tableJuegos.setItems(FXCollections.observableArrayList(lista));
        cbJuegosClaves.setItems(FXCollections.observableArrayList(lista));
    }

    @FXML
    private void handleAutocompletarIa() {
        String titulo = txtTitulo.getText();
        if (titulo == null || titulo.trim().isEmpty()) {
            ViewNavigator.showAlert(Alert.AlertType.WARNING, "Atención", "Título requerido",
                    "Escribe el nombre del videojuego para que la IA genere su sinopsis, género y PEGI.");
            return;
        }

        progressIa.setVisible(true);
        btnIaAutocompletar.setDisable(true);

        iaService.autocompletarFichaAsync(titulo).thenAccept(ficha -> {
            Platform.runLater(() -> {
                progressIa.setVisible(false);
                btnIaAutocompletar.setDisable(false);

                if (ficha != null && !ficha.isEmpty()) {
                    txtGenero.setText(String.valueOf(ficha.getOrDefault("genero", "Acción")));
                    txtSinopsis.setText(String.valueOf(ficha.getOrDefault("sinopsis", "")));
                    try {
                        int pegi = Integer.parseInt(String.valueOf(ficha.getOrDefault("pegi", 16)));
                        spPegi.getValueFactory().setValue(pegi);
                    } catch (Exception ignored) {}

                    ViewNavigator.showAlert(Alert.AlertType.INFORMATION, "IA Generativa", "Ficha técnica completada",
                            "La IA ha completado automáticamente el género, clasificación PEGI y sinopsis para \"" + titulo + "\".");
                }
            });
        });
    }

    @FXML
    private void handleGuardarJuego() {
        try {
            String titulo = txtTitulo.getText();
            String genero = txtGenero.getText();
            int pegi = spPegi.getValue();
            String sinopsis = txtSinopsis.getText();
            BigDecimal venta = new BigDecimal(txtPrecioVenta.getText().trim());
            BigDecimal alq = new BigDecimal(txtPrecioAlquiler.getText().trim());

            Videojuego v = new Videojuego(0, titulo, genero, pegi, sinopsis, venta, alq, true);
            OperationResult<Videojuego> op = adminService.crearVideojuego(v);

            if (op.isSuccess()) {
                ViewNavigator.showAlert(Alert.AlertType.INFORMATION, "Éxito", "Videojuego añadido", op.getMessage());
                handleLimpiarFormulario();
                refrescarDatos();
            } else {
                ViewNavigator.showAlert(Alert.AlertType.ERROR, "Error", "No se pudo guardar", op.getMessage());
            }
        } catch (NumberFormatException e) {
            ViewNavigator.showAlert(Alert.AlertType.ERROR, "Datos Incorrectos", "Precios no válidos",
                    "Asegúrate de introducir números válidos en los campos de precio (ej. 29.99 o 4.50).");
        }
    }

    @FXML
    private void handleLimpiarFormulario() {
        txtTitulo.setText("");
        txtGenero.setText("");
        txtSinopsis.setText("");
        txtPrecioVenta.setText("");
        txtPrecioAlquiler.setText("");
        spPegi.getValueFactory().setValue(16);
    }

    @FXML
    private void handleInyectarClaves() {
        Videojuego sel = cbJuegosClaves.getValue();
        if (sel == null) {
            ViewNavigator.showAlert(Alert.AlertType.WARNING, "Atención", "Selecciona un juego", "Debes seleccionar a qué videojuego pertenecen los códigos.");
            return;
        }

        String raw = txtLoteClaves.getText();
        if (raw == null || raw.trim().isEmpty()) {
            ViewNavigator.showAlert(Alert.AlertType.WARNING, "Atención", "Sin códigos", "Introduce al menos un código de activación.");
            return;
        }

        List<String> codigos = Arrays.stream(raw.split("[\n,;]"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());

        OperationResult<Integer> op = adminService.cargarLoteClaves(sel.getId(), codigos);
        if (op.isSuccess()) {
            ViewNavigator.showAlert(Alert.AlertType.INFORMATION, "Lote Inyectado", "Operación completada", op.getMessage());
            txtLoteClaves.setText("");
            refrescarDatos();
        } else {
            ViewNavigator.showAlert(Alert.AlertType.ERROR, "Error", "Fallo al inyectar claves", op.getMessage());
        }
    }

    @FXML
    private void handleBajaLogica() {
        Videojuego sel = tableJuegos.getSelectionModel().getSelectedItem();
        if (sel == null) {
            ViewNavigator.showAlert(Alert.AlertType.WARNING, "Atención", "Selección requerida", "Selecciona un videojuego de la tabla.");
            return;
        }

        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Confirmar Baja Lógica");
        confirm.setHeaderText("Desactivar videojuego: " + sel.getTitulo());
        confirm.setContentText("El título ya no aparecerá en el catálogo de la tienda para nuevos clientes. ¿Deseas continuar?");

        if (confirm.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
            adminService.darDeBajaVideojuego(sel.getId());
            refrescarDatos();
        }
    }

    @FXML
    private void handleRefrescarTabla() {
        refrescarDatos();
    }

    @FXML
    private void handleLogout() {
        SessionContext.logout();
        ViewNavigator.loadView("/com/pablo/gamestore/views/login-view.fxml", "Iniciar Sesión", 480, 580);
    }
}
