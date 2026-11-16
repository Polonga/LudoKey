package com.pablo.gamestore.controller;

import com.pablo.gamestore.model.Cliente;
import com.pablo.gamestore.model.UsuarioSistema;
import com.pablo.gamestore.service.AuthService;
import com.pablo.gamestore.service.OperationResult;
import com.pablo.gamestore.util.ViewNavigator;
import javafx.fxml.FXML;
import javafx.scene.control.*;

/**
 * Controlador de la vista de autenticación y registro (CU-01).
 */
public class LoginController {

    @FXML private TextField txtLoginUser;
    @FXML private PasswordField txtLoginPass;
    @FXML private TextField txtRegUser;
    @FXML private TextField txtRegEmail;
    @FXML private TextField txtRegTelefono;
    @FXML private PasswordField txtRegPass;
    @FXML private Label lblMensaje;

    private final AuthService authService = new AuthService();

    @FXML
    private void handleLogin() {
        String user = txtLoginUser.getText();
        String pass = txtLoginPass.getText();

        OperationResult<Object> res = authService.login(user, pass);
        if (res.isSuccess()) {
            lblMensaje.setStyle("-fx-text-fill: #2ecc71;");
            lblMensaje.setText(res.getMessage());

            if (res.getData() instanceof UsuarioSistema) {
                // Redirigir a Panel de Administración
                ViewNavigator.loadView("/com/pablo/gamestore/views/admin-view.fxml", "Panel de Administración", 1050, 700);
            } else if (res.getData() instanceof Cliente) {
                // Redirigir a la Tienda
                ViewNavigator.loadView("/com/pablo/gamestore/views/tienda-view.fxml", "Tienda y Catálogo", 1150, 750);
            }
        } else {
            lblMensaje.setStyle("-fx-text-fill: #e74c3c;");
            lblMensaje.setText(res.getMessage());
        }
    }

    @FXML
    private void handleRegister() {
        String user = txtRegUser.getText();
        String email = txtRegEmail.getText();
        String pass = txtRegPass.getText();
        String tel = txtRegTelefono.getText();

        OperationResult<Cliente> res = authService.registrarCliente(user, email, pass, tel);
        if (res.isSuccess()) {
            ViewNavigator.showAlert(Alert.AlertType.INFORMATION, "Registro Exitoso", "¡Bienvenido a Game License Manager!",
                    "Tu cuenta se ha creado con éxito. Accediendo a la tienda...");
            ViewNavigator.loadView("/com/pablo/gamestore/views/tienda-view.fxml", "Tienda y Catálogo", 1150, 750);
        } else {
            lblMensaje.setStyle("-fx-text-fill: #e74c3c;");
            lblMensaje.setText(res.getMessage());
        }
    }

    @FXML
    private void fillPablo() {
        txtLoginUser.setText("pablo");
        txtLoginPass.setText("pablo123");
        lblMensaje.setText("");
    }

    @FXML
    private void fillAdmin() {
        txtLoginUser.setText("admin");
        txtLoginPass.setText("admin123");
        lblMensaje.setText("");
    }
}
