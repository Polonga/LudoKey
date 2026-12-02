package com.pablo.gamestore.controller;

import com.pablo.gamestore.config.AppConfig;
import com.pablo.gamestore.model.Cliente;
import com.pablo.gamestore.security.PasswordPolicy;
import com.pablo.gamestore.security.Rol;
import com.pablo.gamestore.service.AuthService;
import com.pablo.gamestore.service.OperationResult;
import com.pablo.gamestore.ui.Notificacion;
import com.pablo.gamestore.ui.ViewNavigator;
import com.pablo.gamestore.ui.Vista;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

import java.util.List;

/**
 * Pantalla de inicio de sesión y registro (CU-01, RF-05).
 * Solo recoge datos y delega en AuthService; no contiene reglas de negocio.
 */
public class LoginController {

    @FXML private Label lblNombreApp;
    @FXML private TextField txtLoginUser;
    @FXML private PasswordField txtLoginPass;
    @FXML private Button btnLogin;
    @FXML private TextField txtRegUser;
    @FXML private TextField txtRegEmail;
    @FXML private TextField txtRegTelefono;
    @FXML private PasswordField txtRegPass;
    @FXML private PasswordField txtRegPass2;
    @FXML private Label lblRequisitos;
    @FXML private Button btnRegister;
    @FXML private Label lblMensaje;

    private final AuthService authService = new AuthService();

    @FXML
    public void initialize() {
        lblNombreApp.setText(AppConfig.NOMBRE_APP);
        lblRequisitos.setText(PasswordPolicy.DESCRIPCION);
        // Indicador en vivo de los requisitos de la contraseña
        txtRegPass.textProperty().addListener((obs, antes, ahora) -> actualizarRequisitos(ahora));
    }

    private void actualizarRequisitos(String password) {
        List<String> fallos = PasswordPolicy.incumplimientos(password);
        lblRequisitos.getStyleClass().removeAll("hint-ok", "hint-error");
        if (password.isEmpty()) {
            lblRequisitos.setText(PasswordPolicy.DESCRIPCION);
        } else if (fallos.isEmpty()) {
            lblRequisitos.setText("✔ Contraseña segura");
            lblRequisitos.getStyleClass().add("hint-ok");
        } else {
            lblRequisitos.setText("Falta: " + String.join(", ", fallos));
            lblRequisitos.getStyleClass().add("hint-error");
        }
    }

    @FXML
    private void handleLogin() {
        btnLogin.setDisable(true);
        try {
            OperationResult<Rol> res = authService.login(txtLoginUser.getText(), txtLoginPass.getText());
            if (!res.isSuccess()) {
                mostrarError(res.getMessage());
                txtLoginPass.clear();
                return;
            }
            ViewNavigator.mostrar(res.getData() == Rol.ADMIN ? Vista.ADMIN : Vista.TIENDA);
            Notificacion.exito(res.getMessage());
        } finally {
            btnLogin.setDisable(false);
        }
    }

    @FXML
    private void handleRegister() {
        if (!txtRegPass.getText().equals(txtRegPass2.getText())) {
            mostrarError("Las contraseñas no coinciden.");
            return;
        }
        btnRegister.setDisable(true);
        try {
            OperationResult<Cliente> res = authService.registrarCliente(
                    txtRegUser.getText(), txtRegEmail.getText(), txtRegPass.getText(), txtRegTelefono.getText());
            if (res.isSuccess()) {
                ViewNavigator.mostrar(Vista.TIENDA);
                Notificacion.exito("¡Bienvenido, " + res.getData().getUsername() + "! Tu cuenta se ha creado.");
            } else {
                mostrarError(res.getMessage());
            }
        } finally {
            btnRegister.setDisable(false);
        }
    }

    private void mostrarError(String mensaje) {
        lblMensaje.setText(mensaje);
        lblMensaje.setManaged(true);
        lblMensaje.setVisible(true);
    }

    // Modo depuración: rellenan las credenciales de las cuentas de prueba
    @FXML
    private void fillPablo() {
        txtLoginUser.setText("pablo");
        txtLoginPass.setText("pablo123");
    }

    @FXML
    private void fillAdmin() {
        txtLoginUser.setText("admin");
        txtLoginPass.setText("admin");
    }
}
