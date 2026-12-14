package com.pablo.gamestore;

import com.pablo.gamestore.config.AppConfig;
import com.pablo.gamestore.persistence.DatabaseConnection;
import com.pablo.gamestore.service.VencimientoService;
import com.pablo.gamestore.ui.Dialogos;
import com.pablo.gamestore.ui.ViewNavigator;
import com.pablo.gamestore.ui.Vista;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.stage.Stage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Punto de entrada JavaFX.
 *  1. Abre la base de datos (MySQL o, si no está, H2 local) y crea el esquema si hace falta.
 *  2. Lanza en segundo plano el control de caducidades cada 15 minutos (revocación desatendida).
 *  3. Muestra la pantalla de inicio de sesión.
 */
public class App extends Application {

    private static final Logger LOG = LoggerFactory.getLogger(App.class);
    private static final long MINUTOS_ENTRE_COMPROBACIONES = 15;

    private ScheduledExecutorService planificador;

    @Override
    public void start(Stage stage) {
        ViewNavigator.setStage(stage);
        try {
            DatabaseConnection.inicializar();
        } catch (RuntimeException e) {
            LOG.error("No se pudo abrir la base de datos", e);
            // SEC-07: el detalle técnico (usuario, host, SQL...) va solo al log, no a la pantalla
            Dialogos.error("No se pudo abrir la base de datos",
                    "Revisa la configuración de la base de datos en el fichero .env. El detalle está en el registro (log).");
            Platform.exit();
            return;
        }
        iniciarControlDeCaducidades();
        ViewNavigator.mostrar(Vista.LOGIN);
    }

    private void iniciarControlDeCaducidades() {
        VencimientoService vencimientos = new VencimientoService();
        planificador = Executors.newSingleThreadScheduledExecutor(tarea -> {
            Thread hilo = new Thread(tarea, "control-caducidades");
            hilo.setDaemon(true); // No impide cerrar la aplicación
            return hilo;
        });
        planificador.scheduleAtFixedRate(() -> {
            try {
                vencimientos.procesar();
            } catch (RuntimeException e) {
                LOG.error("Error en el control de caducidades", e);
            }
        }, 0, MINUTOS_ENTRE_COMPROBACIONES, TimeUnit.MINUTES);
    }

    @Override
    public void stop() {
        if (planificador != null) {
            planificador.shutdownNow();
        }
        DatabaseConnection.cerrarPool();
        LOG.info("{} cerrado correctamente", AppConfig.NOMBRE_APP);
    }

    public static void main(String[] args) {
        launch(args);
    }
}
