package com.pablo.gamestore;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Punto de entrada principal de la aplicación JavaFX.
 */
public class App extends Application {

    @Override
    public void start(Stage primaryStage) {
        Label label = new Label("Game License Manager - Inicializado correctamente");
        StackPane root = new StackPane(label);
        Scene scene = new Scene(root, 800, 600);

        primaryStage.setTitle("Game License Manager");
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
