package com.pablo.gamestore.controller;

import com.pablo.gamestore.config.AppConfig;
import com.pablo.gamestore.model.Cliente;
import com.pablo.gamestore.security.PasswordPolicy;
import com.pablo.gamestore.security.PerfilGuardado;
import com.pablo.gamestore.security.Rol;
import com.pablo.gamestore.service.AuthService;
import com.pablo.gamestore.service.OperationResult;
import com.pablo.gamestore.ui.Notificacion;
import com.pablo.gamestore.ui.ViewNavigator;
import com.pablo.gamestore.ui.Vista;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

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
    @FXML private CheckBox chkRecordar;
    @FXML private VBox boxPerfiles;
    @FXML private VBox listaPerfiles;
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
        mostrarPerfilesGuardados();
    }

    /** Un botón "Continuar como ..." por cada perfil guardado en este equipo, con su botón para olvidarlo. */
    private void mostrarPerfilesGuardados() {
        listaPerfiles.getChildren().clear();
        for (PerfilGuardado perfil : authService.getPerfilesGuardados()) {
            String rol = perfil.rol() == Rol.ADMIN ? "Administrador" : "Cliente";
            Button entrar = new Button("Continuar como " + perfil.username() + " · " + rol);
            entrar.getStyleClass().addAll("btn-ghost", "btn-sm");
            entrar.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(entrar, Priority.ALWAYS);
            entrar.setOnAction(e -> entrarConPerfil(perfil.username()));

            Button olvidar = new Button("✕");
            olvidar.getStyleClass().addAll("btn-ghost", "btn-sm");
            olvidar.setTooltip(new Tooltip("Olvidar este perfil en este equipo"));
            olvidar.setOnAction(e -> {
                Notificacion.resultado(authService.olvidarPerfil(perfil.username()));
                mostrarPerfilesGuardados();
            });
            listaPerfiles.getChildren().add(new HBox(8.0, entrar, olvidar));
        }
        boolean hayPerfiles = !listaPerfiles.getChildren().isEmpty();
        boxPerfiles.setVisible(hayPerfiles);
        boxPerfiles.setManaged(hayPerfiles);
    }

    private void entrarConPerfil(String username) {
        OperationResult<Rol> res = authService.entrarConPerfil(username);
        if (res.isSuccess()) {
            ViewNavigator.mostrar(res.getData() == Rol.ADMIN ? Vista.ADMIN : Vista.TIENDA);
            Notificacion.exito(res.getMessage());
        } else {
            mostrarError(res.getMessage());
            mostrarPerfilesGuardados();
        }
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
            OperationResult<Rol> res = authService.login(txtLoginUser.getText(), txtLoginPass.getText(),
                    chkRecordar.isSelected());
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
}
