package com.pablo.gamestore.controller;

import com.pablo.gamestore.config.AppConfig;
import com.pablo.gamestore.dto.MetricasDTO;
import com.pablo.gamestore.model.ClaveDigital;
import com.pablo.gamestore.model.Cliente;
import com.pablo.gamestore.model.EstadoClave;
import com.pablo.gamestore.model.LineaTransaccion;
import com.pablo.gamestore.model.ReglasNegocio;
import com.pablo.gamestore.model.Reserva;
import com.pablo.gamestore.model.Transaccion;
import com.pablo.gamestore.model.Videojuego;
import com.pablo.gamestore.persistence.DatabaseConnection;
import com.pablo.gamestore.security.SessionContext;
import com.pablo.gamestore.service.AdminService;
import com.pablo.gamestore.service.IaService;
import com.pablo.gamestore.service.OperationResult;
import com.pablo.gamestore.ui.Dialogos;
import com.pablo.gamestore.ui.Notificacion;
import com.pablo.gamestore.ui.Tablas;
import com.pablo.gamestore.ui.ViewNavigator;
import com.pablo.gamestore.util.Formatos;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Panel de administración (CU-02, RF-01, RF-02, RF-03, RF-10).
 * Solo accesible con rol ADMIN (lo comprueban ViewNavigator y AdminService).
 */
public class AdminController {

    // Cabecera
    @FXML private Label lblMarca;
    @FXML private Label lblMotorBd;
    @FXML private Label lblAdmin;

    // Resumen
    @FXML private FlowPane panelMetricas;
    @FXML private TableView<Transaccion> tablaTransacciones;
    @FXML private TableColumn<Transaccion, LocalDateTime> colTFecha;
    @FXML private TableColumn<Transaccion, String> colTCliente;
    @FXML private TableColumn<Transaccion, String> colTTipo;
    @FXML private TableColumn<Transaccion, String> colTJuego;
    @FXML private TableColumn<Transaccion, BigDecimal> colTTotal;

    // Catálogo
    @FXML private TableView<Videojuego> tablaJuegos;
    @FXML private TableColumn<Videojuego, String> colTitulo;
    @FXML private TableColumn<Videojuego, String> colGenero;
    @FXML private TableColumn<Videojuego, Integer> colPegi;
    @FXML private TableColumn<Videojuego, BigDecimal> colPrecioVenta;
    @FXML private TableColumn<Videojuego, BigDecimal> colPrecioAlq;
    @FXML private TableColumn<Videojuego, Integer> colStock;
    @FXML private TableColumn<Videojuego, String> colActivo;
    @FXML private Label lblFormTitulo;
    @FXML private TextField txtTitulo;
    @FXML private TextField txtGenero;
    @FXML private ComboBox<Integer> cbPegi;
    @FXML private TextArea txtSinopsis;
    @FXML private TextField txtPrecioVenta;
    @FXML private TextField txtPrecioAlquiler;
    @FXML private CheckBox chkActivo;
    @FXML private Button btnIaAutocompletar;
    @FXML private ProgressIndicator progressIa;
    @FXML private Button btnGuardar;
    @FXML private Button btnBaja;

    // Claves
    @FXML private ComboBox<Videojuego> cbJuegosClaves;
    @FXML private ComboBox<Integer> cbCantidadClaves;
    @FXML private TextArea txtLoteClaves;
    @FXML private Button btnInyectar;
    @FXML private Label lblStock;
    @FXML private TableView<ClaveDigital> tablaClaves;
    @FXML private TableColumn<ClaveDigital, String> colClaveCodigo;
    @FXML private TableColumn<ClaveDigital, String> colClaveEstado;

    // Reservas
    @FXML private TableView<Reserva> tablaReservas;
    @FXML private TableColumn<Reserva, String> colResJuego;
    @FXML private TableColumn<Reserva, Integer> colResPosicion;
    @FXML private TableColumn<Reserva, String> colResCliente;
    @FXML private TableColumn<Reserva, LocalDateTime> colResFecha;
    @FXML private TableColumn<Reserva, String> colResEstado;

    // Cuentas
    @FXML private TableView<Cliente> tablaClientes;
    @FXML private TableColumn<Cliente, String> colCliUsuario;
    @FXML private TableColumn<Cliente, String> colCliEmail;
    @FXML private TableColumn<Cliente, String> colCliTelefono;
    @FXML private TableColumn<Cliente, Integer> colCliPuntos;
    @FXML private TableColumn<Cliente, String> colCliEstado;

    private final AdminService adminService = new AdminService();
    private final IaService iaService = new IaService();

    /** Juego que se está editando (null = alta nueva). */
    private Videojuego enEdicion;
    /** Posición de cada reserva dentro de la cola de su juego. */
    private final Map<Integer, Integer> posicionEnCola = new HashMap<>();

    @FXML
    public void initialize() {
        lblMarca.setText(AppConfig.NOMBRE_APP);
        lblAdmin.setText(SessionContext.getAdmin().getUsername());
        lblMotorBd.setText("BD: " + DatabaseConnection.getMotorActivo());

        configurarFormulario();
        configurarTablas();
        if (!iaService.estaDisponible()) {
            btnIaAutocompletar.setTooltip(new Tooltip("Falta GEMINI_API_KEY en el fichero .env: rellena la ficha a mano."));
        }
        handleNuevo();
        refrescarTodo();
    }

    private void refrescarTodo() {
        List<Videojuego> juegos = adminService.getCatalogoCompleto();
        tablaJuegos.getItems().setAll(juegos);
        Videojuego seleccionado = cbJuegosClaves.getValue();
        cbJuegosClaves.getItems().setAll(juegos);
        if (seleccionado != null) {
            juegos.stream().filter(j -> j.getId() == seleccionado.getId()).findFirst().ifPresent(cbJuegosClaves::setValue);
        }
        mostrarMetricas(adminService.getMetricas());
        tablaTransacciones.getItems().setAll(adminService.getUltimasTransacciones(200));
        cargarReservas();
        tablaClientes.getItems().setAll(adminService.getClientes());
        cargarClavesDelJuego();
    }

    // ------------------------------------------------------------------
    // Resumen: métricas de ingresos y auditoría
    // ------------------------------------------------------------------

    private void mostrarMetricas(MetricasDTO m) {
        panelMetricas.getChildren().setAll(
                tarjetaMetrica("Ingresos totales", Formatos.euros(m.ingresosTotales()), "Ventas + alquileres", true),
                tarjetaMetrica("Ventas definitivas", Formatos.euros(m.ingresosVentas()), m.numVentas() + " operaciones", false),
                tarjetaMetrica("Alquileres y prórrogas", Formatos.euros(m.ingresosAlquileres()), m.numAlquileres() + " operaciones", false),
                tarjetaMetrica("Clientes", String.valueOf(m.clientes()), m.clientesSancionados() + " con restricción", false),
                tarjetaMetrica("Claves libres", String.valueOf(m.clavesDisponibles()),
                        m.clavesAsignadas() + " vendidas · " + m.clavesEnAlquiler() + " en alquiler · "
                                + m.clavesApartadas() + " apartadas", false),
                tarjetaMetrica("Títulos activos", String.valueOf(m.juegosActivos()), m.reservasPendientes() + " reservas pendientes", false));
    }

    private static VBox tarjetaMetrica(String titulo, String valor, String detalle, boolean destacada) {
        Label t = new Label(titulo.toUpperCase());
        t.getStyleClass().add("overline");
        Label v = new Label(valor);
        v.getStyleClass().add("metric-value");
        Label d = new Label(detalle);
        d.getStyleClass().add("muted");
        d.setWrapText(true);
        VBox card = new VBox(4, t, v, d);
        card.getStyleClass().add("metric-card");
        if (destacada) {
            card.getStyleClass().add("metric-accent");
        }
        card.setPrefWidth(186);
        return card;
    }

    // ------------------------------------------------------------------
    // Catálogo: alta, edición y baja lógica (RF-01) con autocompletado IA (RF-03)
    // ------------------------------------------------------------------

    private void configurarFormulario() {
        cbPegi.getItems().setAll(ReglasNegocio.PEGI_VALIDOS);
        cbPegi.setConverter(new ConversorPegi());
        tablaJuegos.getSelectionModel().selectedItemProperty().addListener((o, antes, juego) -> {
            if (juego != null) {
                cargarEnFormulario(juego);
            }
        });

        cbCantidadClaves.getItems().setAll(1, 3, 5, 10, 25);
        cbCantidadClaves.setValue(5);
        cbJuegosClaves.valueProperty().addListener((o, a, b) -> cargarClavesDelJuego());
    }

    /**
     * Texto "PEGI 12" del desplegable. Clase estática en vez de anónima para no retener una
     * referencia al controlador (SpotBugs SIC_INNER_SHOULD_BE_STATIC_ANON).
     */
    private static final class ConversorPegi extends StringConverter<Integer> {
        @Override public String toString(Integer p) { return p == null ? "" : "PEGI " + p; }
        @Override public Integer fromString(String s) { return null; }
    }

    private void cargarEnFormulario(Videojuego v) {
        enEdicion = v;
        lblFormTitulo.setText("Editar: " + v.getTitulo());
        txtTitulo.setText(v.getTitulo());
        txtGenero.setText(v.getGenero());
        cbPegi.setValue(v.getPegi());
        txtSinopsis.setText(v.getSinopsis());
        txtPrecioVenta.setText(v.getPrecioVenta().toPlainString());
        txtPrecioAlquiler.setText(v.getPrecioAlquilerSemana().toPlainString());
        chkActivo.setSelected(v.isActivo());
        chkActivo.setDisable(false);
        btnBaja.setDisable(!v.isActivo());
    }

    @FXML
    private void handleNuevo() {
        enEdicion = null;
        tablaJuegos.getSelectionModel().clearSelection();
        lblFormTitulo.setText("Nuevo título");
        txtTitulo.clear();
        txtGenero.clear();
        txtSinopsis.clear();
        txtPrecioVenta.clear();
        txtPrecioAlquiler.clear();
        cbPegi.setValue(null);
        chkActivo.setSelected(true);
        chkActivo.setDisable(true);
        btnBaja.setDisable(true);
    }

    @FXML
    private void handleAutocompletarIa() {
        String titulo = txtTitulo.getText();
        if (titulo == null || titulo.isBlank()) {
            Notificacion.info("Escribe primero el título para que la IA complete la ficha.");
            return;
        }
        if (!iaService.estaDisponible()) {
            Notificacion.aviso("La IA no está configurada (GEMINI_API_KEY). Completa la ficha manualmente.");
            return;
        }
        progressIa.setVisible(true);
        btnIaAutocompletar.setDisable(true);
        iaService.autocompletarFicha(titulo).thenAccept(ficha -> Platform.runLater(() -> {
            progressIa.setVisible(false);
            btnIaAutocompletar.setDisable(false);
            if (ficha.isPresent()) {
                txtGenero.setText(ficha.get().genero());
                cbPegi.setValue(ficha.get().pegi());
                txtSinopsis.setText(ficha.get().sinopsis());
                Notificacion.exito("Ficha completada por la IA. Revísala antes de guardar.");
            } else {
                // CL-04: aviso no intrusivo y edición manual
                Notificacion.aviso("La IA no ha podido completar la ficha (sin respuesta o título desconocido). "
                        + "Rellénala manualmente.");
            }
        }));
    }

    @FXML
    private void handleGuardarJuego() {
        BigDecimal venta = leerPrecio(txtPrecioVenta, "precio de compra");
        BigDecimal alquiler = leerPrecio(txtPrecioAlquiler, "tarifa semanal");
        if (venta == null || alquiler == null) {
            return;
        }
        if (cbPegi.getValue() == null) {
            Notificacion.error("Selecciona la clasificación PEGI.");
            return;
        }
        Videojuego v = new Videojuego(enEdicion == null ? 0 : enEdicion.getId(), txtTitulo.getText(), txtGenero.getText(),
                cbPegi.getValue(), txtSinopsis.getText(), venta, alquiler, chkActivo.isSelected());

        btnGuardar.setDisable(true);
        OperationResult<Videojuego> r = enEdicion == null ? adminService.crearVideojuego(v) : adminService.actualizarVideojuego(v);
        btnGuardar.setDisable(false);
        Notificacion.resultado(r);
        if (r.isSuccess()) {
            refrescarTodo();
            handleNuevo();
        }
    }

    private static BigDecimal leerPrecio(TextField campo, String nombre) {
        // SpotBugs DCN_NULLPOINTER_EXCEPTION: se comprueba el null en vez de capturar la NullPointerException
        String texto = campo.getText() == null ? "" : campo.getText().trim();
        try {
            return new BigDecimal(texto.replace(',', '.'));
        } catch (NumberFormatException e) {
            Notificacion.error("El " + nombre + " no es un número válido (ej. 29,99).");
            return null;
        }
    }

    @FXML
    private void handleBajaLogica() {
        if (enEdicion == null) {
            return;
        }
        if (Dialogos.confirmar("Baja lógica", "Dar de baja «" + enEdicion.getTitulo() + "»",
                "Dejará de aparecer en la tienda. Las licencias ya vendidas o alquiladas se conservan.", "Dar de baja")) {
            Notificacion.resultado(adminService.darDeBaja(enEdicion.getId()));
            refrescarTodo();
            handleNuevo();
        }
    }

    // ------------------------------------------------------------------
    // Claves digitales (RF-02, CU-02)
    // ------------------------------------------------------------------

    @FXML
    private void handleGenerarClavesAleatorias() {
        Videojuego juego = cbJuegosClaves.getValue();
        if (juego == null) {
            Notificacion.info("Selecciona primero el videojuego.");
            return;
        }
        List<String> codigos = adminService.generarCodigosAleatorios(juego.getTitulo(), cbCantidadClaves.getValue());
        String actual = txtLoteClaves.getText() == null ? "" : txtLoteClaves.getText().trim();
        txtLoteClaves.setText((actual.isEmpty() ? "" : actual + "\n") + String.join("\n", codigos));
    }

    @FXML
    private void handleInyectarClaves() {
        Videojuego juego = cbJuegosClaves.getValue();
        if (juego == null) {
            Notificacion.info("Selecciona a qué videojuego pertenecen las claves.");
            return;
        }
        List<String> codigos = Arrays.asList(txtLoteClaves.getText() == null ? new String[0]
                : txtLoteClaves.getText().split("[\\r\\n,;]+"));
        btnInyectar.setDisable(true);
        OperationResult<Integer> r = adminService.cargarLoteClaves(juego.getId(), codigos);
        btnInyectar.setDisable(false);
        Notificacion.resultado(r);
        if (r.isSuccess()) {
            txtLoteClaves.clear();
            refrescarTodo();
        }
    }

    private void cargarClavesDelJuego() {
        Videojuego juego = cbJuegosClaves.getValue();
        if (juego == null) {
            tablaClaves.getItems().clear();
            return;
        }
        List<ClaveDigital> claves = adminService.getClaves(juego.getId());
        tablaClaves.getItems().setAll(claves);
        Map<EstadoClave, Long> conteo = claves.stream().collect(Collectors.groupingBy(ClaveDigital::getEstado, Collectors.counting()));
        long apartadas = claves.stream().filter(ClaveDigital::isApartada).count();
        lblStock.setText(juego.getTitulo() + " · " + claves.size() + " claves ("
                + (conteo.getOrDefault(EstadoClave.DISPONIBLE, 0L) - apartadas) + " disponibles, "
                + apartadas + " apartadas, " + conteo.getOrDefault(EstadoClave.ASIGNADA, 0L) + " vendidas, "
                + conteo.getOrDefault(EstadoClave.EN_ALQUILER, 0L) + " en alquiler)");
    }

    // ------------------------------------------------------------------
    // Reservas FIFO y cuentas
    // ------------------------------------------------------------------

    private void cargarReservas() {
        List<Reserva> reservas = adminService.getReservasPendientes();
        posicionEnCola.clear();
        Map<Integer, Integer> contadorPorJuego = new HashMap<>();
        for (Reserva r : reservas) { // Vienen ordenadas por juego y orden de llegada
            posicionEnCola.put(r.getId(), contadorPorJuego.merge(r.getVideojuegoId(), 1, Integer::sum));
        }
        tablaReservas.getItems().setAll(reservas);
    }

    @FXML
    private void handleLevantarSancion() {
        Cliente c = tablaClientes.getSelectionModel().getSelectedItem();
        if (c == null) {
            Notificacion.info("Selecciona un cliente de la tabla.");
            return;
        }
        if (!c.isSancionado()) {
            Notificacion.info(c.getUsername() + " no tiene ninguna restricción.");
            return;
        }
        if (Dialogos.confirmar("Regularizar cuenta", "Levantar la restricción de " + c.getUsername(),
                "El cliente podrá volver a contratar alquileres.", "Levantar restricción")) {
            Notificacion.resultado(adminService.levantarSancion(c.getId()));
            refrescarTodo();
        }
    }

    // ------------------------------------------------------------------

    private void configurarTablas() {
        // Cada columna guarda el valor real (número, importe, fecha) para ordenar correctamente
        Tablas.columna(colTFecha, Transaccion::getFechaHora, Formatos::fechaHora);
        Tablas.texto(colTCliente, Transaccion::getUsernameCliente);
        Tablas.texto(colTTipo, Transaccion::getDescripcionTipo);
        Tablas.texto(colTJuego, t -> t.getLineas().stream()
                .map(LineaTransaccion::getTituloVideojuego).collect(Collectors.joining(", ")));
        Tablas.columna(colTTotal, Transaccion::getTotal, Formatos::euros);
        colTFecha.setSortType(TableColumn.SortType.DESCENDING);

        Tablas.texto(colTitulo, Videojuego::getTitulo);
        Tablas.texto(colGenero, Videojuego::getGenero);
        Tablas.columna(colPegi, Videojuego::getPegi, String::valueOf);
        Tablas.columna(colPrecioVenta, Videojuego::getPrecioVenta, Formatos::euros);
        Tablas.columna(colPrecioAlq, Videojuego::getPrecioAlquilerSemana, Formatos::euros);
        Tablas.columna(colStock, Videojuego::getClavesDisponibles, String::valueOf, n -> n == 0, "cell-warning");
        Tablas.columna(colActivo, v -> v.isActivo() ? "Activo" : "De baja", t -> t, "De baja"::equals, "cell-danger");

        Tablas.texto(colClaveCodigo, ClaveDigital::getCodigoActivacion);
        Tablas.texto(colClaveEstado, c -> switch (c.getEstado()) {
            case DISPONIBLE -> c.isApartada() ? "Apartada para una reserva" : "Disponible";
            case ASIGNADA -> "Vendida (permanente)";
            case EN_ALQUILER -> "En alquiler";
        });

        Tablas.texto(colResJuego, Reserva::getTituloVideojuego);
        Tablas.columna(colResPosicion, r -> posicionEnCola.getOrDefault(r.getId(), 0), n -> "#" + n);
        Tablas.texto(colResCliente, Reserva::getUsernameCliente);
        Tablas.columna(colResFecha, Reserva::getFechaReserva, Formatos::fechaHora);
        Tablas.texto(colResEstado, r -> r.tieneClaveApartada()
                ? "Clave apartada · pendiente de que compre/alquile" : "Esperando clave");

        Tablas.texto(colCliUsuario, Cliente::getUsername);
        Tablas.texto(colCliEmail, Cliente::getEmail);
        Tablas.texto(colCliTelefono, c -> c.getTelefono() == null ? "—" : c.getTelefono());
        Tablas.columna(colCliPuntos, Cliente::getPuntosFidelidad, String::valueOf);
        Tablas.columna(colCliEstado, c -> c.isSancionado() ? "Restringida (impago)" : "Activa", t -> t,
                "Restringida (impago)"::equals, "cell-danger");
    }

    @FXML
    private void handleRefrescar() {
        refrescarTodo();
        Notificacion.info("Datos actualizados.");
    }

    @FXML
    private void handleLogout() {
        ViewNavigator.cerrarSesion();
    }
}
