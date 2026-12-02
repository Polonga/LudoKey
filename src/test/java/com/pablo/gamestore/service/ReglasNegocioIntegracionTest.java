package com.pablo.gamestore.service;

import com.pablo.gamestore.dao.jdbc.ClienteDAOImpl;
import com.pablo.gamestore.model.Cliente;
import com.pablo.gamestore.model.EstadoClave;
import com.pablo.gamestore.model.EstadoLicencia;
import com.pablo.gamestore.model.Transaccion;
import com.pablo.gamestore.model.Videojuego;
import com.pablo.gamestore.dto.BibliotecaItemDTO;
import com.pablo.gamestore.persistence.DatabaseConnection;
import com.pablo.gamestore.persistence.TransactionManager;
import com.pablo.gamestore.security.AccesoDenegadoException;
import com.pablo.gamestore.security.Rol;
import com.pablo.gamestore.security.SessionContext;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pruebas de integración de las reglas de negocio contra una BBDD H2 en memoria
 * (la URL la fija el pom.xml con DB_URL, así nunca se toca la base de datos real).
 * Cada test crea sus propios clientes y juegos para no depender de los demás.
 */
class ReglasNegocioIntegracionTest {

    private static final AtomicInteger SECUENCIA = new AtomicInteger();

    private static final AuthService auth = new AuthService();
    private static final AdminService admin = new AdminService();
    private static final TiendaService tienda = new TiendaService();
    private static final BibliotecaService biblioteca = new BibliotecaService();
    private static final VencimientoService vencimientos = new VencimientoService();

    @BeforeAll
    static void iniciar() {
        DatabaseConnection.inicializar();
    }

    @AfterAll
    static void cerrar() {
        SessionContext.cerrar();
    }

    // ------------------------------------------------------------------
    // CU-01 / RF-05 / RNF-01 / CL-03
    // ------------------------------------------------------------------

    @Test
    void loginDeLasCuentasDePrueba() {
        assertEquals(Rol.ADMIN, auth.login("admin", "admin").getData());
        assertEquals(Rol.CLIENTE, auth.login("pablo", "pablo123").getData());
        assertFalse(auth.login("pablo", "incorrecta").isSuccess());
        assertFalse(auth.login("noexiste", "loquesea").isSuccess());
    }

    @Test
    void registroExigeContrasenaFuerteYDatosUnicos() {
        String user = "nuevo" + SECUENCIA.incrementAndGet();
        assertFalse(auth.registrarCliente(user, user + "@test.com", "password", "").isSuccess());
        assertTrue(auth.registrarCliente(user, user + "@test.com", "Segura#2026", "600111222").isSuccess());
        assertFalse(auth.registrarCliente(user, "otro@test.com", "Segura#2026", "").isSuccess(), "Usuario repetido");
        assertFalse(auth.registrarCliente(user + "b", user + "@test.com", "Segura#2026", "").isSuccess(), "Correo repetido");
        assertFalse(auth.registrarCliente("admin", "a@test.com", "Segura#2026", "").isSuccess(), "Nombre del admin");
    }

    // ------------------------------------------------------------------
    // RF-10
    // ------------------------------------------------------------------

    @Test
    void lasFuncionesDeAdministracionExigenRolAdmin() {
        int cliente = nuevoCliente();
        SessionContext.iniciarCliente(new Cliente(cliente, "x", null, "x@x.com", null, 0, false));
        assertThrows(AccesoDenegadoException.class, admin::getClientes);
        assertFalse(admin.crearVideojuego(new Videojuego(0, "Hack", "RPG", 3, "", BigDecimal.ONE, BigDecimal.ONE, true)).isSuccess());
    }

    // ------------------------------------------------------------------
    // CU-06 / RN-05 / RN-06
    // ------------------------------------------------------------------

    @Test
    void compraAsignaClaveSumaPuntosYNoPermiteDuplicado() {
        Videojuego juego = nuevoJuego(2, "29.99", "4.50");
        int cliente = nuevoCliente();

        OperationResult<Transaccion> r = tienda.comprar(cliente, juego.getId(), false);
        assertTrue(r.isSuccess(), r.getMessage());
        assertEquals(29, puntos(cliente));
        assertEquals(1, contarClaves(juego.getId(), EstadoClave.ASIGNADA));
        Integer claveEntregada = r.getData().getLineas().get(0).getClaveDigitalId();
        assertTrue(claveEntregada != null && claveEntregada > 0, "La compra guarda qué clave se entregó");

        assertFalse(tienda.comprar(cliente, juego.getId(), false).isSuccess(), "RN-06");
        assertFalse(tienda.alquilar(cliente, juego.getId(), 1, false).isSuccess(), "RN-06");
    }

    @Test
    void canjeDePuntosDescuentaCincoEuros() {
        Videojuego juego = nuevoJuego(1, "20.00", "3.00");
        int cliente = nuevoCliente();
        darPuntos(cliente, 150);

        OperationResult<Transaccion> r = tienda.comprar(cliente, juego.getId(), true);
        assertTrue(r.isSuccess(), r.getMessage());
        assertEquals(new BigDecimal("15.00"), r.getData().getTotal());
        assertEquals(150 - 100 + 15, puntos(cliente));
    }

    // ------------------------------------------------------------------
    // RNF-03 / CL-05: si falla un paso, no queda nada a medias
    // ------------------------------------------------------------------

    @Test
    void siFallaUnPasoSeDeshaceTodaLaCompra() {
        Videojuego juego = nuevoJuego(1, "10.00", "2.00");
        int cliente = nuevoCliente();
        // DAO que falla en el último paso (actualizar puntos), después de asignar la clave y registrar la venta
        TiendaService tiendaQueFalla = new TiendaService(
                new com.pablo.gamestore.dao.jdbc.VideojuegoDAOImpl(), new com.pablo.gamestore.dao.jdbc.ClaveDigitalDAOImpl(),
                new ClienteDAOImpl() {
                    @Override
                    public boolean actualizarPuntos(Connection c, int id, int canjeados, int ganados) {
                        return false;
                    }
                },
                new com.pablo.gamestore.dao.jdbc.TransaccionDAOImpl(), new com.pablo.gamestore.dao.jdbc.AlquilerDetalleDAOImpl(),
                new com.pablo.gamestore.dao.jdbc.ReservaDAOImpl(), new com.pablo.gamestore.dao.jdbc.BibliotecaDAOImpl());

        assertFalse(tiendaQueFalla.comprar(cliente, juego.getId(), false).isSuccess());
        assertEquals(1, contarClaves(juego.getId(), EstadoClave.DISPONIBLE), "La clave vuelve a estar disponible");
        assertEquals(0, entero("SELECT COUNT(*) FROM transacciones WHERE cliente_id = ?", cliente), "Sin cargo fantasma");
    }

    // ------------------------------------------------------------------
    // CU-03 / RN-01 / RN-03
    // ------------------------------------------------------------------

    @Test
    void maximoDosAlquileresSimultaneos() {
        int cliente = nuevoCliente();
        for (int i = 0; i < 2; i++) {
            OperationResult<Transaccion> r = tienda.alquilar(cliente, nuevoJuego(1, "30.00", "5.00").getId(), 2, false);
            assertTrue(r.isSuccess(), r.getMessage());
            assertEquals(new BigDecimal("10.00"), r.getData().getTotal());
        }
        OperationResult<Transaccion> tercero = tienda.alquilar(cliente, nuevoJuego(1, "30.00", "5.00").getId(), 1, false);
        assertFalse(tercero.isSuccess());
        assertTrue(tercero.getMessage().contains("RN-01"));
    }

    @Test
    void clienteSancionadoNoPuedeAlquilar() {
        OperationResult<Rol> login = auth.login("cliente_moroso", "password");
        assertTrue(login.isSuccess());
        int moroso = SessionContext.getCliente().getId();
        OperationResult<Transaccion> r = tienda.alquilar(moroso, nuevoJuego(1, "30.00", "5.00").getId(), 1, false);
        assertFalse(r.isSuccess());
        assertTrue(r.getMessage().contains("RN-03"));
    }

    // ------------------------------------------------------------------
    // CU-04 / RN-02 / RN-03 / RN-04: vencimientos
    // ------------------------------------------------------------------

    @Test
    void prorrogaSoloEnLosTresUltimosDiasRegistraCobroYSumaSemanas() {
        Videojuego juego = nuevoJuego(1, "30.00", "4.00");
        int cliente = nuevoCliente();
        tienda.alquilar(cliente, juego.getId(), 1, false);
        int alquiler = alquilerDe(cliente, juego.getId());

        assertFalse(biblioteca.prorrogar(cliente, alquiler, 1, false).isSuccess(), "Quedan 7 días: aún no se puede extender");

        moverFechaLimite(alquiler, "DATEADD('DAY', 2, CURRENT_TIMESTAMP)"); // Quedan 2 días
        OperationResult<?> r = biblioteca.prorrogar(cliente, alquiler, 2, false);
        assertTrue(r.isSuccess(), r.getMessage());
        assertEquals(2, entero("SELECT COUNT(*) FROM transacciones WHERE cliente_id = ?", cliente), "Alquiler + prórroga");
        assertEquals(4 + 8, puntos(cliente), "Puntos del alquiler y de la prórroga");
    }

    @Test
    void soloUnaExtensionDeComoMaximoDosSemanas() {
        Videojuego juego = nuevoJuego(1, "30.00", "4.00");
        int cliente = nuevoCliente();
        assertFalse(tienda.alquilar(cliente, juego.getId(), 3, false).isSuccess(), "Máximo 2 semanas al alquilar");
        tienda.alquilar(cliente, juego.getId(), 2, false);
        int alquiler = alquilerDe(cliente, juego.getId());
        moverFechaLimite(alquiler, "DATEADD('DAY', 1, CURRENT_TIMESTAMP)");

        assertFalse(biblioteca.prorrogar(cliente, alquiler, 3, false).isSuccess(), "Máximo 2 semanas al extender");
        assertTrue(biblioteca.prorrogar(cliente, alquiler, 1, false).isSuccess());
        moverFechaLimite(alquiler, "DATEADD('DAY', 1, CURRENT_TIMESTAMP)");
        assertFalse(biblioteca.prorrogar(cliente, alquiler, 1, false).isSuccess(), "Segunda extensión rechazada");

        // Tampoco se puede alargar dejándolo vencer y reactivándolo
        moverFechaLimite(alquiler, "DATEADD('HOUR', -5, CURRENT_TIMESTAMP)");
        assertFalse(biblioteca.reactivar(cliente, alquiler, 1, false).isSuccess(), "La reactivación cuenta como extensión");
    }

    @Test
    void alVencerTrasUsarLaExtensionTerminaSinSancionYLiberaLaClave() {
        Videojuego juego = nuevoJuego(1, "30.00", "4.00");
        int cliente = nuevoCliente();
        tienda.alquilar(cliente, juego.getId(), 1, false);
        int alquiler = alquilerDe(cliente, juego.getId());
        moverFechaLimite(alquiler, "DATEADD('DAY', 1, CURRENT_TIMESTAMP)");
        assertTrue(biblioteca.prorrogar(cliente, alquiler, 1, false).isSuccess());

        moverFechaLimite(alquiler, "DATEADD('MINUTE', -1, CURRENT_TIMESTAMP)");
        VencimientoService.Resumen resumen = vencimientos.procesar();
        assertTrue(resumen.terminados() >= 1);
        assertEquals(EstadoLicencia.REVOCADO.name(), estadoLicencia(alquiler));
        assertFalse(sancionado(cliente), "No se sanciona: ya no podía volver a pagar");
        assertEquals(1, contarClaves(juego.getId(), EstadoClave.DISPONIBLE), "La clave vuelve a la tienda");
    }

    @Test
    void vencidoSeSuspendeYSeReactivaConRecargo() {
        Videojuego juego = nuevoJuego(1, "30.00", "4.50");
        int cliente = nuevoCliente();
        tienda.alquilar(cliente, juego.getId(), 1, false);
        int alquiler = alquilerDe(cliente, juego.getId());
        moverFechaLimite(alquiler, "DATEADD('HOUR', -30, CURRENT_TIMESTAMP)"); // 30 h tarde = 2 días

        vencimientos.procesar();
        assertEquals(EstadoLicencia.SUSPENDIDO.name(), estadoLicencia(alquiler));
        assertFalse(biblioteca.prorrogar(cliente, alquiler, 1, false).isSuccess(), "Vencido: hay que reactivar");

        OperationResult<?> r = biblioteca.reactivar(cliente, alquiler, 1, false);
        assertTrue(r.isSuccess(), r.getMessage());
        assertEquals(EstadoLicencia.ACTIVO.name(), estadoLicencia(alquiler));
        // 4,50 € de la semana + 2 días × 1,50 €
        assertEquals(0, new BigDecimal("7.50").compareTo(decimal(
                "SELECT total FROM transacciones WHERE cliente_id = ? ORDER BY id DESC LIMIT 1", cliente)));
    }

    @Test
    void masDeTresDiasRevocaSancionaYApartaLaClaveParaLaCola() {
        Videojuego juego = nuevoJuego(1, "30.00", "4.00");
        int moroso = nuevoCliente();
        int enEspera = nuevoCliente();
        int otro = nuevoCliente();
        tienda.alquilar(moroso, juego.getId(), 1, false);
        assertTrue(tienda.reservar(enEspera, juego.getId()).isSuccess(), "Sin stock: se puede reservar");
        int alquiler = alquilerDe(moroso, juego.getId());
        moverFechaLimite(alquiler, "DATEADD('DAY', -4, CURRENT_TIMESTAMP)");

        VencimientoService.Resumen resumen = vencimientos.procesar();
        assertTrue(resumen.revocados() >= 1);
        assertEquals(EstadoLicencia.REVOCADO.name(), estadoLicencia(alquiler));
        assertTrue(sancionado(moroso), "RN-03: cuenta restringida");
        assertFalse(biblioteca.reactivar(moroso, alquiler, 1, false).isSuccess(), "CL-02: ya no se puede reactivar");

        // RN-04: la clave liberada queda apartada para el primero de la cola, no para el público
        assertFalse(tienda.comprar(otro, juego.getId(), false).isSuccess(), "Bloqueada para el público");
        assertTrue(tienda.comprar(enEspera, juego.getId(), false).isSuccess(), "El de la cola sí puede");
        assertEquals("COMPLETADA", texto("SELECT estado_reserva FROM reservas WHERE cliente_id = ?", enEspera));

        // El administrador regulariza la cuenta
        SessionContext.iniciarAdmin(new com.pablo.gamestore.model.UsuarioSistema("admin", null, "ADMIN"));
        assertTrue(admin.levantarSancion(moroso).isSuccess());
        assertFalse(sancionado(moroso));
    }

    @Test
    void loteNuevoAtiendePrimeroALaColaEnOrdenFifo() {
        Videojuego juego = nuevoJuego(1, "25.00", "3.00");
        int comprador = nuevoCliente();
        int primero = nuevoCliente();
        int segundo = nuevoCliente();
        tienda.comprar(comprador, juego.getId(), false);
        tienda.reservar(primero, juego.getId());
        tienda.reservar(segundo, juego.getId());

        comoAdmin();
        OperationResult<Integer> r = admin.cargarLoteClaves(juego.getId(), List.of("FIFO-" + juego.getId() + "-AAAA"));
        assertTrue(r.isSuccess(), r.getMessage());

        assertTrue(tienda.getContextoCliente(primero).juegosApartados().contains(juego.getId()), "El primero recibe la clave");
        assertTrue(tienda.getContextoCliente(segundo).juegosEnCola().contains(juego.getId()), "El segundo sigue esperando");

        // El panel de administración la muestra como apartada, no como libre
        comoAdmin();
        assertTrue(admin.getClaves(juego.getId()).stream()
                .filter(c -> c.getEstado() == EstadoClave.DISPONIBLE)
                .allMatch(com.pablo.gamestore.model.ClaveDigital::isApartada));
        SessionContext.cerrar();
    }

    @Test
    void loteConCodigosRepetidosNoGuardaNada() {
        Videojuego juego = nuevoJuego(0, "25.00", "3.00");
        comoAdmin();
        String codigo = "DUP-" + juego.getId() + "-XYZW";
        assertFalse(admin.cargarLoteClaves(juego.getId(), List.of(codigo, codigo)).isSuccess());
        assertTrue(admin.cargarLoteClaves(juego.getId(), List.of(codigo)).isSuccess());
        assertFalse(admin.cargarLoteClaves(juego.getId(), List.of(codigo)).isSuccess(), "CL-03: ya existe");
        assertEquals(1, contarClaves(juego.getId(), EstadoClave.DISPONIBLE));
    }

    @Test
    void unClienteNoPuedeTocarElAlquilerDeOtro() {
        Videojuego juego = nuevoJuego(1, "30.00", "4.00");
        int duenyo = nuevoCliente();
        int intruso = nuevoCliente();
        tienda.alquilar(duenyo, juego.getId(), 1, false);
        int alquiler = alquilerDe(duenyo, juego.getId());
        assertFalse(biblioteca.prorrogar(intruso, alquiler, 1, false).isSuccess());
    }

    // ------------------------------------------------------------------
    // Utilidades de los tests
    // ------------------------------------------------------------------

    private static void comoAdmin() {
        SessionContext.iniciarAdmin(new com.pablo.gamestore.model.UsuarioSistema("admin", null, "ADMIN"));
    }

    private static int nuevoCliente() {
        String user = "cli" + SECUENCIA.incrementAndGet() + "_" + System.nanoTime() % 100000;
        OperationResult<Cliente> r = auth.registrarCliente(user, user + "@test.com", "Segura#2026", "");
        assertTrue(r.isSuccess(), r.getMessage());
        return r.getData().getId();
    }

    private static Videojuego nuevoJuego(int claves, String venta, String alquiler) {
        comoAdmin();
        int n = SECUENCIA.incrementAndGet();
        Videojuego v = new Videojuego(0, "Juego de prueba " + n + " " + System.nanoTime(), "Prueba", 12, "Sinopsis",
                new BigDecimal(venta), new BigDecimal(alquiler), true);
        OperationResult<Videojuego> r = admin.crearVideojuego(v);
        assertTrue(r.isSuccess(), r.getMessage());
        if (claves > 0) {
            assertTrue(admin.cargarLoteClaves(v.getId(), admin.generarCodigosAleatorios(v.getTitulo(), claves)).isSuccess());
        }
        SessionContext.cerrar();
        return v;
    }

    private static int alquilerDe(int clienteId, int videojuegoId) {
        return biblioteca.getBiblioteca(clienteId).stream()
                .filter(i -> i.getVideojuegoId() == videojuegoId && !i.esPermanente())
                .mapToInt(BibliotecaItemDTO::getAlquilerDetalleId).findFirst().orElseThrow();
    }

    private static void moverFechaLimite(int alquilerId, String expresionSql) {
        TransactionManager.enTransaccion(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE alquiler_detalles SET fecha_limite = " + expresionSql + " WHERE id = ?")) {
                ps.setInt(1, alquilerId);
                return ps.executeUpdate();
            }
        });
    }

    private static void darPuntos(int clienteId, int puntos) {
        TransactionManager.enTransaccion(conn -> new ClienteDAOImpl().actualizarPuntos(conn, clienteId, 0, puntos));
    }

    private static int puntos(int clienteId) {
        return entero("SELECT puntos_fidelidad FROM clientes WHERE id = ?", clienteId);
    }

    private static boolean sancionado(int clienteId) {
        return entero("SELECT CASE WHEN sancionado THEN 1 ELSE 0 END FROM clientes WHERE id = ?", clienteId) == 1;
    }

    private static String estadoLicencia(int alquilerId) {
        return texto("SELECT estado_licencia FROM alquiler_detalles WHERE id = ?", alquilerId);
    }

    private static int contarClaves(int videojuegoId, EstadoClave estado) {
        return TransactionManager.lectura(conn -> {
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT COUNT(*) FROM claves_digitales WHERE videojuego_id = ? AND estado = ?")) {
                ps.setInt(1, videojuegoId);
                ps.setString(2, estado.name());
                return primero(ps).getInt(1);
            }
        });
    }

    private static int entero(String sql, int param) {
        return TransactionManager.lectura(conn -> consulta(conn, sql, param).getInt(1));
    }

    private static String texto(String sql, int param) {
        return TransactionManager.lectura(conn -> consulta(conn, sql, param).getString(1));
    }

    private static BigDecimal decimal(String sql, int param) {
        return TransactionManager.lectura(conn -> consulta(conn, sql, param).getBigDecimal(1));
    }

    private static ResultSet consulta(Connection conn, String sql, int param) throws SQLException {
        PreparedStatement ps = conn.prepareStatement(sql);
        ps.setInt(1, param);
        return primero(ps);
    }

    private static ResultSet primero(PreparedStatement ps) throws SQLException {
        ResultSet rs = ps.executeQuery();
        rs.next();
        return rs;
    }
}
