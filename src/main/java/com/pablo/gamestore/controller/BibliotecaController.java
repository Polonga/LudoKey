package com.pablo.gamestore.controller;

import com.pablo.gamestore.dao.ClienteDAO;
import com.pablo.gamestore.dao.ClienteDAOImpl;
import com.pablo.gamestore.model.AlquilerDetalle;
import com.pablo.gamestore.model.BibliotecaItemDTO;
import com.pablo.gamestore.model.Cliente;
import com.pablo.gamestore.service.BibliotecaService;
import com.pablo.gamestore.service.OperationResult;
import com.pablo.gamestore.util.SessionContext;
import com.pablo.gamestore.util.ViewNavigator;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;

import java.util.List;
import java.util.Optional;

/**
 * Controlador de la vista "Mi Biblioteca" (CU-04, RF-08, RNF-06, RN-02, RN-03).
 */
public class BibliotecaController {

    @FXML private Label lblUsuario;
    @FXML private Label lblPuntos;
    @FXML private VBox vboxItems;

    private final BibliotecaService bibliotecaService = new BibliotecaService();
    private final ClienteDAO clienteDAO = new ClienteDAOImpl();
    private Cliente clienteActual;

    @FXML
    public void initialize() {
        refrescarUsuario();
        cargarBiblioteca();
    }

    private void refrescarUsuario() {
        clienteActual = SessionContext.getCurrentCliente();
        if (clienteActual != null) {
            clienteDAO.findById(clienteActual.getId()).ifPresent(c -> {
                clienteActual = c;
                SessionContext.loginCliente(c);
            });
            lblUsuario.setText("Jugador: " + clienteActual.getUsername());
            lblPuntos.setText("Puntos: " + clienteActual.getPuntosFidelidad() + " pts");
        }
    }

    private void cargarBiblioteca() {
        vboxItems.getChildren().clear();
        if (clienteActual == null) return;

        List<BibliotecaItemDTO> items = bibliotecaService.getBibliotecaCliente(clienteActual.getId());
        if (items.isEmpty()) {
            Label vacio = new Label("Aún no tienes ningún videojuego en tu biblioteca. ¡Explora la tienda para comprar o alquilar!");
            vacio.setStyle("-fx-text-fill: #95a5a6; -fx-font-size: 14px; -fx-padding: 30px;");
            vboxItems.getChildren().add(vacio);
            return;
        }

        for (BibliotecaItemDTO item : items) {
            vboxItems.getChildren().add(crearFilaJuego(item));
        }
    }

    private HBox crearFilaJuego(BibliotecaItemDTO item) {
        HBox row = new HBox(16);
        row.getStyleClass().add("card-panel");
        row.setAlignment(Pos.CENTER_LEFT);
        row.setStyle("-fx-padding: 14px 20px;");

        // Datos del Videojuego
        VBox infoJuego = new VBox(4);
        HBox.setHgrow(infoJuego, Priority.ALWAYS);

        HBox titBox = new HBox(10);
        titBox.setAlignment(Pos.CENTER_LEFT);
        Label lblTitulo = new Label(item.getTitulo());
        lblTitulo.setStyle("-fx-font-size: 16px; -fx-font-weight: bold; -fx-text-fill: #ffffff;");

        Label lblGenero = new Label(item.getGenero());
        lblGenero.getStyleClass().add("genre-tag");

        titBox.getChildren().addAll(lblTitulo, lblGenero);

        Label lblClave = new Label("Código de activación: " + item.getCodigoActivacion());
        lblClave.setStyle("-fx-font-size: 12px; -fx-text-fill: #bdc3c7;");

        infoJuego.getChildren().addAll(titBox, lblClave);

        // Estado del alquiler / semáforo
        VBox estadoBox = new VBox(4);
        estadoBox.setAlignment(Pos.CENTER_RIGHT);
        estadoBox.setPrefWidth(280);

        Label lblSemaforo = new Label();
        String color = item.getSemaforoColor();

        switch (color) {
            case "VERDE" -> {
                lblSemaforo.getStyleClass().add("semaforo-verde");
                lblSemaforo.setText(item.esPermanente() ? "PROPIEDAD PERMANENTE" : "ACTIVO (" + item.getDiasRestantes() + " días)");
            }
            case "NARANJA" -> {
                lblSemaforo.getStyleClass().add("semaforo-naranja");
                lblSemaforo.setText("VENCE PRONTO (" + item.getDiasRestantes() + " días)");
            }
            case "ROJO" -> {
                lblSemaforo.getStyleClass().add("semaforo-rojo");
                lblSemaforo.setText("SUSPENDIDO POR MORA (" + item.getDiasDemora() + " días)");
            }
            default -> {
                lblSemaforo.getStyleClass().add("semaforo-gris");
                lblSemaforo.setText("EXPIRADO");
            }
        }

        Label lblDetalleVencimiento = new Label();
        if (item.esPermanente()) {
            lblDetalleVencimiento.setText("Acceso ilimitado de por vida");
            lblDetalleVencimiento.setStyle("-fx-font-size: 11px; -fx-text-fill: #2ecc71;");
        } else if (item.getFechaLimite() != null) {
            if (item.getDiasDemora() > 0) {
                lblDetalleVencimiento.setText("Recargo acumulado: " + item.getRecargoDemora() + " € (1,50 €/día)");
                lblDetalleVencimiento.setStyle("-fx-font-size: 11px; -fx-text-fill: #e74c3c; -fx-font-weight: bold;");
            } else {
                lblDetalleVencimiento.setText("Fecha límite: " + item.getFechaLimite().toLocalDate());
                lblDetalleVencimiento.setStyle("-fx-font-size: 11px; -fx-text-fill: #3498db;");
            }
        }

        estadoBox.getChildren().addAll(lblSemaforo, lblDetalleVencimiento);

        // Botones Contextuales
        VBox accionesBox = new VBox(6);
        accionesBox.setAlignment(Pos.CENTER);
        accionesBox.setPrefWidth(160);

        if (!item.esPermanente()) {
            if (item.getDiasDemora() == 0) {
                Button btnExtender = new Button("Extender Alquiler");
                btnExtender.getStyleClass().add("btn-primary");
                btnExtender.setMaxWidth(Double.MAX_VALUE);
                btnExtender.setOnAction(e -> abrirDialogoProrroga(item));
                accionesBox.getChildren().add(btnExtender);
            } else if (item.getDiasDemora() <= 3) {
                Button btnReactivar = new Button("Reactivar (+ Recargo)");
                btnReactivar.getStyleClass().add("btn-warning");
                btnReactivar.setMaxWidth(Double.MAX_VALUE);
                btnReactivar.setOnAction(e -> abrirDialogoReactivacion(item));
                accionesBox.getChildren().add(btnReactivar);
            }
        }

        row.getChildren().addAll(infoJuego, estadoBox, accionesBox);
        return row;
    }

    private void abrirDialogoProrroga(BibliotecaItemDTO item) {
        TextInputDialog dialog = new TextInputDialog("1");
        dialog.setTitle("Extender Alquiler");
        dialog.setHeaderText("Prórroga sin recargos para: " + item.getTitulo());
        dialog.setContentText("Indica la cantidad de semanas adicionales que deseas añadir:");

        Optional<String> result = dialog.showAndWait();
        result.ifPresent(semanasStr -> {
            try {
                int sem = Integer.parseInt(semanasStr.trim());
                OperationResult<AlquilerDetalle> op = bibliotecaService.prorrogarAlquiler(item.getAlquilerDetalleId(), sem);
                if (op.isSuccess()) {
                    ViewNavigator.showAlert(Alert.AlertType.INFORMATION, "Prórroga Exitosa", "Vigencia ampliada", op.getMessage());
                    cargarBiblioteca();
                } else {
                    ViewNavigator.showAlert(Alert.AlertType.ERROR, "Error", "No se pudo extender", op.getMessage());
                }
            } catch (NumberFormatException e) {
                ViewNavigator.showAlert(Alert.AlertType.ERROR, "Dato no válido", "Error", "Debes introducir un número entero de semanas.");
            }
        });
    }

    private void abrirDialogoReactivacion(BibliotecaItemDTO item) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
        confirm.setTitle("Reactivar Alquiler con Recargo");
        confirm.setHeaderText("Periodo de Cortesía (RN-02) para: " + item.getTitulo());
        confirm.setContentText(String.format("El alquiler venció hace %d días.\nRecargo por demora: %s € (1,50 €/día).\n¿Deseas reactivarlo contratando 1 semana adicional?",
                item.getDiasDemora(), item.getRecargoDemora()));

        Optional<ButtonType> res = confirm.showAndWait();
        if (res.isPresent() && res.get() == ButtonType.OK) {
            OperationResult<AlquilerDetalle> op = bibliotecaService.reactivarAlquilerConDemora(item.getAlquilerDetalleId(), 1);
            if (op.isSuccess()) {
                ViewNavigator.showAlert(Alert.AlertType.INFORMATION, "Reactivación Exitosa", "Acceso rehabilitado", op.getMessage());
                cargarBiblioteca();
            } else {
                ViewNavigator.showAlert(Alert.AlertType.ERROR, "No se pudo reactivar", "Error", op.getMessage());
            }
        }
    }

    @FXML
    private void handleActualizarVencimientos() {
        int proc = bibliotecaService.procesarVencimientosAutomatizados();
        ViewNavigator.showAlert(Alert.AlertType.INFORMATION, "Comprobación de Caducidades", "Vencimientos analizados",
                "Se han procesado " + proc + " licencias según las reglas de negocio RN-02 y RN-03.");
        refrescarUsuario();
        cargarBiblioteca();
    }

    @FXML
    private void handleVolverTienda() {
        ViewNavigator.loadView("/com/pablo/gamestore/views/tienda-view.fxml", "Tienda y Catálogo", 1150, 750);
    }

    @FXML
    private void handleLogout() {
        SessionContext.logout();
        ViewNavigator.loadView("/com/pablo/gamestore/views/login-view.fxml", "Iniciar Sesión", 480, 580);
    }
}
