package com.pablo.gamestore.controller;

import com.pablo.gamestore.config.AppConfig;
import com.pablo.gamestore.dto.BibliotecaItemDTO;
import com.pablo.gamestore.model.Cliente;
import com.pablo.gamestore.model.LineaTransaccion;
import com.pablo.gamestore.model.ReglasNegocio;
import com.pablo.gamestore.model.Reserva;
import com.pablo.gamestore.model.EstadoReserva;
import com.pablo.gamestore.model.Transaccion;
import com.pablo.gamestore.security.SessionContext;
import com.pablo.gamestore.service.BibliotecaService;
import com.pablo.gamestore.service.BibliotecaService.PresupuestoRenovacion;
import com.pablo.gamestore.ui.Componentes;
import com.pablo.gamestore.ui.DialogoPago;
import com.pablo.gamestore.ui.Notificacion;
import com.pablo.gamestore.ui.Tablas;
import com.pablo.gamestore.ui.ViewNavigator;
import com.pablo.gamestore.ui.Vista;
import com.pablo.gamestore.util.Formatos;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * "Mi Biblioteca" (CU-04, RF-08, RNF-06): licencias con semáforo, prórrogas,
 * reactivaciones con recargo, historial de compras y reservas.
 */
public class BibliotecaController {

    private static final double HORAS_SEMANA = 7 * 24.0;

    @FXML private Label lblMarca;
    @FXML private Label lblUsuario;
    @FXML private Label lblPuntos;
    @FXML private Label lblSancion;
    @FXML private Label lblResumen;
    @FXML private VBox vboxItems;

    @FXML private Label lblResumenHistorial;
    @FXML private TableView<Transaccion> tablaHistorial;
    @FXML private TableColumn<Transaccion, LocalDateTime> colHFecha;
    @FXML private TableColumn<Transaccion, String> colHTipo;
    @FXML private TableColumn<Transaccion, String> colHJuego;
    @FXML private TableColumn<Transaccion, String> colHCantidad;
    @FXML private TableColumn<Transaccion, BigDecimal> colHTotal;

    @FXML private TableView<Reserva> tablaReservas;
    @FXML private TableColumn<Reserva, LocalDateTime> colRFecha;
    @FXML private TableColumn<Reserva, String> colRJuego;
    @FXML private TableColumn<Reserva, String> colREstado;

    private final BibliotecaService bibliotecaService = new BibliotecaService();
    private Cliente cliente;

    @FXML
    public void initialize() {
        lblMarca.setText(AppConfig.NOMBRE_APP);
        configurarTablas();
        recargar();
    }

    private void recargar() {
        cliente = bibliotecaService.getCliente(SessionContext.getCliente().getId());
        SessionContext.iniciarCliente(cliente);
        Componentes.cabeceraCliente(cliente, lblUsuario, lblPuntos, lblSancion);

        cargarJuegos();
        List<Transaccion> historial = bibliotecaService.getHistorial(cliente.getId());
        tablaHistorial.getItems().setAll(historial);
        BigDecimal gastado = historial.stream().map(Transaccion::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        lblResumenHistorial.setText(historial.size() + " operaciones · Total gastado: " + Formatos.euros(gastado)
                + " · Saldo actual: " + cliente.getPuntosFidelidad() + " puntos (canjea "
                + ReglasNegocio.PUNTOS_POR_CANJE + " por " + Formatos.euros(ReglasNegocio.DESCUENTO_POR_CANJE) + ")");
        tablaReservas.getItems().setAll(bibliotecaService.getReservas(cliente.getId()));
    }

    // ------------------------------------------------------------------
    // Pestaña "Mis juegos"
    // ------------------------------------------------------------------

    private void cargarJuegos() {
        vboxItems.getChildren().clear();
        List<BibliotecaItemDTO> items = bibliotecaService.getBiblioteca(cliente.getId());
        long alquileres = items.stream().filter(i -> !i.esPermanente()).count();
        lblResumen.setText(items.size() + (items.size() == 1 ? " título · " : " títulos · ") + (items.size() - alquileres) + " en propiedad · "
                + alquileres + " de " + ReglasNegocio.MAX_ALQUILERES_SIMULTANEOS + " alquileres usados");
        if (items.isEmpty()) {
            vboxItems.getChildren().add(Componentes.vacio("Tu biblioteca está vacía",
                    "Compra o alquila un juego en la tienda y aparecerá aquí con su clave de activación."));
            return;
        }
        for (BibliotecaItemDTO item : items) {
            vboxItems.getChildren().add(crearFila(item));
        }
    }

    private HBox crearFila(BibliotecaItemDTO item) {
        // Datos del juego y su clave
        Label titulo = new Label(item.getTitulo());
        titulo.getStyleClass().add("game-title");
        HBox etiquetas = new HBox(6, Componentes.chip(item.getGenero(), "chip-genre"), Componentes.pegi(item.getPegi()),
                Componentes.chip(item.esPermanente() ? "Permanente" : "Alquiler", item.esPermanente() ? "chip-owned" : "chip-rent"));
        etiquetas.setAlignment(Pos.CENTER_LEFT);
        VBox info = new VBox(8, titulo, etiquetas, campoClave(item));
        HBox.setHgrow(info, Priority.ALWAYS);

        VBox estado = new VBox(6, crearEstado(item));
        estado.setAlignment(Pos.CENTER_LEFT);
        estado.setPrefWidth(300);
        estado.setMinWidth(260);

        VBox acciones = new VBox(8);
        acciones.setAlignment(Pos.CENTER);
        acciones.setPrefWidth(190);
        acciones.setMinWidth(170);
        if (item.puedeProrrogar()) {
            Button b = new Button("Extender alquiler");
            b.getStyleClass().add("btn-primary");
            b.setMaxWidth(Double.MAX_VALUE);
            b.setOnAction(e -> prorrogar(item, b));
            acciones.getChildren().add(b);
        } else if (item.puedeReactivar()) {
            Button b = new Button("Reactivar licencia");
            b.getStyleClass().add("btn-warning");
            b.setMaxWidth(Double.MAX_VALUE);
            b.setOnAction(e -> reactivar(item, b));
            acciones.getChildren().add(b);
        } else if (item.extensionPendienteDeAbrir()) {
            // La extensión existe pero solo se puede pedir en los 3 últimos días
            Button b = new Button("Extender alquiler");
            b.getStyleClass().add("btn-blocked");
            b.setMaxWidth(Double.MAX_VALUE);
            b.setOnAction(e -> Notificacion.info("Podrás extender este alquiler (1 o 2 semanas) a partir del "
                    + Formatos.fechaHora(item.getInicioVentanaExtension()) + ", cuando le queden "
                    + ReglasNegocio.DIAS_ANTES_PARA_EXTENDER + " días o menos."));
            acciones.getChildren().addAll(b, notaAccion("Disponible desde el "
                    + Formatos.fechaHora(item.getInicioVentanaExtension())));
        } else if (!item.esPermanente() && !item.tieneExtensionDisponible()) {
            acciones.getChildren().add(notaAccion("Extensión ya utilizada. El alquiler termina el "
                    + Formatos.fechaHora(item.getFechaLimite()) + "."));
        }

        HBox fila = new HBox(18, Componentes.portada(item.getTitulo(), item.getGenero(), 78), info, estado, acciones);
        fila.getChildren().get(0).getStyleClass().add("cover-small");
        fila.setAlignment(Pos.CENTER_LEFT);
        fila.getStyleClass().addAll("library-row", "row-" + item.getSemaforo().name().toLowerCase(Locale.ROOT));
        return fila;
    }

    private static Label notaAccion(String texto) {
        Label l = new Label(texto);
        l.getStyleClass().addAll("muted", "hint");
        l.setWrapText(true);
        l.setMaxWidth(Double.MAX_VALUE);
        return l;
    }

    /** Clave en un campo de solo lectura (se puede seleccionar) y botón para copiarla. */
    private HBox campoClave(BibliotecaItemDTO item) {
        TextField codigo = new TextField(item.getCodigoActivacion() == null ? "—" : item.getCodigoActivacion());
        codigo.setEditable(false);
        codigo.getStyleClass().add("key-field");
        codigo.setPrefColumnCount(18);
        Button copiar = new Button("Copiar");
        copiar.getStyleClass().addAll("btn-ghost", "btn-sm");
        copiar.setOnAction(e -> {
            ClipboardContent contenido = new ClipboardContent();
            contenido.putString(codigo.getText());
            Clipboard.getSystemClipboard().setContent(contenido);
            Notificacion.info("Clave copiada al portapapeles.");
        });
        boolean bloqueada = !item.esPermanente() && item.getDiasDemora() > 0;
        codigo.setDisable(bloqueada); // Suspendida: acceso bloqueado (RN-02)
        copiar.setDisable(bloqueada);
        HBox box = new HBox(8, codigo, copiar);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    /** Semáforo y contador (RNF-06). */
    private VBox crearEstado(BibliotecaItemDTO item) {
        if (item.esPermanente()) {
            Label chip = Componentes.chip("✔ Licencia permanente", "sem-verde");
            Label detalle = new Label("Acceso ilimitado");
            detalle.getStyleClass().add("muted");
            return new VBox(6, chip, detalle);
        }
        Label chip;
        Label detalle = new Label();
        detalle.getStyleClass().add("muted");
        ProgressBar barra = new ProgressBar();
        barra.setMaxWidth(Double.MAX_VALUE);

        switch (item.getSemaforo()) {
            case VERDE -> {
                chip = Componentes.chip("Activo · quedan " + Formatos.duracion(item.getTiempoRestante()), "sem-verde");
                detalle.setText("Vence el " + Formatos.fechaHora(item.getFechaLimite()));
                barra.setProgress(Math.min(1, item.getTiempoRestante().toHours() / HORAS_SEMANA));
                barra.getStyleClass().add("bar-verde");
            }
            case NARANJA -> {
                chip = Componentes.chip("Vence pronto · quedan " + Formatos.duracion(item.getTiempoRestante()), "sem-naranja");
                detalle.setText("Vence el " + Formatos.fechaHora(item.getFechaLimite()) + ". Extiéndelo para no perder el acceso.");
                barra.setProgress(Math.max(0.04, item.getTiempoRestante().toHours() / HORAS_SEMANA));
                barra.getStyleClass().add("bar-naranja");
            }
            default -> {
                chip = Componentes.chip("Suspendido · " + item.getDiasDemora() + (item.getDiasDemora() == 1 ? " día" : " días") + " de retraso", "sem-rojo");
                detalle.setText("Recargo: " + Formatos.euros(item.getRecargoDemora())
                        + ". Puedes reactivarlo hasta el "
                        + Formatos.fechaHora(item.getFechaLimite().plusDays(ReglasNegocio.DIAS_CORTESIA))
                        + "; después la licencia se revoca (RN-03).");
                barra.setProgress(1);
                barra.getStyleClass().add("bar-rojo");
            }
        }
        detalle.setWrapText(true);
        return new VBox(6, chip, barra, detalle);
    }

    // ------------------------------------------------------------------
    // CU-04: prórroga y reactivación
    // ------------------------------------------------------------------

    private void prorrogar(BibliotecaItemDTO item, Button origen) {
        int alquiler = item.getAlquilerDetalleId();
        DialogoPago.mostrar("Extender alquiler", item.getTitulo(),
                        List.of(Componentes.filaDato("Vence", Formatos.fechaHora(item.getFechaLimite()))),
                        true, cliente,
                        (semanas, canje) -> {
                            PresupuestoRenovacion p = bibliotecaService.presupuestoProrroga(cliente.getId(), alquiler, semanas, canje);
                            return DialogoPago.desglose(p.importe(), "Nueva fecha límite: " + Formatos.fechaHora(p.nuevaFechaLimite()));
                        },
                        "Solo puedes extender cada alquiler UNA vez, de 1 o 2 semanas. Se mantiene la misma clave "
                                + "y las semanas se suman a la fecha límite actual, sin recargo.",
                        "Pagar prórroga")
                .ifPresent(eleccion -> {
                    origen.setDisable(true); // CL-02: bloqueo del botón tras el primer clic
                    Notificacion.resultado(bibliotecaService.prorrogar(cliente.getId(), alquiler,
                            eleccion.semanas(), eleccion.canjearPuntos()));
                    recargar();
                });
    }

    private void reactivar(BibliotecaItemDTO item, Button origen) {
        int alquiler = item.getAlquilerDetalleId();
        DialogoPago.mostrar("Reactivar licencia", item.getTitulo(),
                        List.of(Componentes.filaDato("Venció", Formatos.fechaHora(item.getFechaLimite())),
                                Componentes.filaDato("Retraso", item.getDiasDemora() + " días × "
                                        + Formatos.euros(ReglasNegocio.RECARGO_POR_DIA) + " = "
                                        + Formatos.euros(item.getRecargoDemora()))),
                        true, cliente,
                        (semanas, canje) -> {
                            PresupuestoRenovacion p = bibliotecaService.presupuestoReactivacion(cliente.getId(), alquiler, semanas, canje);
                            return DialogoPago.desglose(p.importe(), "Acceso hasta: " + Formatos.fechaHora(p.nuevaFechaLimite()));
                        },
                        "RN-02: se cobra la tarifa semanal más 1,50 € por cada día de retraso. El nuevo periodo empieza "
                                + "ahora. Cuenta como la única extensión de este alquiler.",
                        "Pagar y reactivar")
                .ifPresent(eleccion -> {
                    origen.setDisable(true);
                    Notificacion.resultado(bibliotecaService.reactivar(cliente.getId(), alquiler,
                            eleccion.semanas(), eleccion.canjearPuntos()));
                    recargar();
                });
    }

    // ------------------------------------------------------------------
    // Tablas de historial y reservas
    // ------------------------------------------------------------------

    private void configurarTablas() {
        // Valores reales en las columnas para que ordenen por fecha e importe, no por texto
        Tablas.columna(colHFecha, Transaccion::getFechaHora, Formatos::fechaHora);
        Tablas.texto(colHTipo, Transaccion::getDescripcionTipo);
        Tablas.texto(colHJuego, t -> t.getLineas().stream()
                .map(LineaTransaccion::getTituloVideojuego).collect(Collectors.joining(", ")));
        Tablas.texto(colHCantidad, Transaccion::getDescripcionDuracion);
        Tablas.columna(colHTotal, Transaccion::getTotal, Formatos::euros);

        Tablas.columna(colRFecha, Reserva::getFechaReserva, Formatos::fechaHora);
        Tablas.texto(colRJuego, Reserva::getTituloVideojuego);
        Tablas.texto(colREstado, BibliotecaController::textoEstadoReserva);
    }

    private static String textoEstadoReserva(Reserva r) {
        if (r.getEstadoReserva() == EstadoReserva.COMPLETADA) {
            return "Completada";
        }
        return r.tieneClaveApartada() ? "★ Clave apartada para ti: ve a la tienda" : "En espera";
    }

    @FXML
    private void handleActualizar() {
        recargar();
        Notificacion.info("Biblioteca actualizada.");
    }

    @FXML
    private void handleVolverTienda() {
        ViewNavigator.mostrar(Vista.TIENDA);
    }

    @FXML
    private void handleLogout() {
        ViewNavigator.cerrarSesion();
    }
}
