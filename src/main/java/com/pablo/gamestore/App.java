package com.pablo.gamestore;

import com.pablo.gamestore.util.DatabaseConnection;
import com.pablo.gamestore.util.ViewNavigator;
import javafx.application.Application;
import javafx.stage.Stage;

/**
 * Punto de entrada principal de la aplicación JavaFX.
 * Inicializa la conexión resiliente a la base de datos y arranca en la pantalla de Login.
 */
public class App extends Application {

    @Override
    public void start(Stage primaryStage) {
        // Inicializar esquema de base de datos
        DatabaseConnection.initSchemaIfEmpty();

        // Configurar el navegador de vistas
        ViewNavigator.setPrimaryStage(primaryStage);

        // Cargar vista inicial de Login
        ViewNavigator.loadView("/com/pablo/gamestore/views/login-view.fxml", "Iniciar Sesión", 480, 580);
    }

    @Override
    public void stop() {
        // Cierre ordenado de conexiones al cerrar la ventana
        DatabaseConnection.closePool();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
