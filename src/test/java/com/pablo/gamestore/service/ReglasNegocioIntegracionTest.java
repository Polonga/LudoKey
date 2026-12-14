package com.pablo.gamestore.service;

import com.pablo.gamestore.config.AppConfig;
import com.pablo.gamestore.dao.jdbc.ClienteDAOImpl;
import com.pablo.gamestore.model.Cliente;
import com.pablo.gamestore.model.EstadoClave;
import com.pablo.gamestore.model.EstadoLicencia;
import com.pablo.gamestore.model.TipoTransaccion;
import com.pablo.gamestore.model.Transaccion;
import com.pablo.gamestore.model.Videojuego;
import com.pablo.gamestore.dto.BibliotecaItemDTO;
import com.pablo.gamestore.dto.MetricasDTO;
import com.pablo.gamestore.persistence.DatabaseConnection;
import com.pablo.gamestore.persistence.TransactionManager;
import com.pablo.gamestore.security.AccesoDenegadoException;
import com.pablo.gamestore.security.PasswordUtil;
import com.pablo.gamestore.security.PerfilGuardado;
import com.pablo.gamestore.security.PerfilesGuardados;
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
    private static final String ADMIN_PASSWORD = AppConfig.get("ADMIN_PASSWORD", "");
    private static final String DEMO_PASSWORD = AppConfig.get("DEMO_PASSWORD", "");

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
        // Las contraseñas iniciales salen de la configuración (en los tests, del pom.xml)
        assertEquals(Rol.ADMIN, auth.login("admin", ADMIN_PASSWORD).getData());
        assertEquals(Rol.CLIENTE, auth.login("pablo", DEMO_PASSWORD).getData());
        assertFalse(auth.login("pablo", "incorrecta").isSuccess());
        assertFalse(auth.login("noexiste", "loquesea").isSuccess());
    }

    // ------------------------------------------------------------------
    // Auditoría de seguridad SEC-01: sin credenciales por defecto + perfiles guardados
    // ------------------------------------------------------------------

    @Test
    void lasContrasenasAntiguasPorDefectoYaNoFuncionan() {
        assertFalse(auth.login("admin", "admin").isSuccess(), "SEC-01: admin/admin ya no existe");
        assertFalse(auth.login("pablo", "pablo123").isSuccess());
        assertFalse(auth.login("jugador1", "password").isSuccess());
    }

    @Test
    void losPerfilesIniciales_permitenEntrarConUnClicSinConocerLaContrasena() {
        List<String> perfiles = auth.getPerfilesGuardados().stream().map(PerfilGuardado::username).toList();
        assertTrue(perfiles.containsAll(List.of("admin", "pablo")), "Botones de acceso rápido: " + perfiles);

        assertEquals(Rol.ADMIN, auth.entrarConPerfil("admin").getData());
        assertTrue(SessionContext.esAdmin());
        assertEquals(Rol.CLIENTE, auth.entrarConPerfil("pablo").getData());
        assertEquals("pablo", SessionContext.getCliente().getUsername());
    }

    @Test
    void unPerfilRecordadoSePuedeOlvidarYSuTokenDejaDeServir() {
        String user = "recuerda" + SECUENCIA.incrementAndGet();
        assertTrue(auth.registrarCliente(user, user + "@test.com", "Segura#2026", "").isSuccess());
        assertTrue(auth.login(user, "Segura#2026", true).isSuccess());
        PerfilesGuardados equipo = new PerfilesGuardados();
        String token = equipo.token(user).orElseThrow();
        assertEquals(1, entero("SELECT COUNT(*) FROM perfiles_guardados WHERE token_hash = ?", 0,
                PasswordUtil.sha256(token)), "En la BBDD solo está el hash del token");
        assertEquals(0, entero("SELECT COUNT(*) FROM perfiles_guardados WHERE token_hash = ?", 0, token),
                "El token en claro nunca se guarda en la BBDD");
        assertTrue(auth.entrarConPerfil(user).isSuccess());

        assertTrue(auth.olvidarPerfil(user).isSuccess());
        assertTrue(equipo.token(user).isEmpty());
        // Aunque alguien hubiera copiado el token, ya no vale: se ha borrado de la BBDD
        equipo.guardar(user, Rol.CLIENTE, token);
        SessionContext.cerrar();
        assertFalse(auth.entrarConPerfil(user).isSuccess());
        assertFalse(SessionContext.esCliente());
        assertTrue(equipo.token(user).isEmpty(), "Un perfil no válido se borra del equipo");
    }

    @Test
    void unTokenManipuladoNoAbreSesion() {
        new PerfilesGuardados().guardar("admin2", Rol.ADMIN, "0".repeat(64));
        SessionContext.cerrar();
        assertFalse(auth.entrarConPerfil("admin2").isSuccess());
        assertFalse(SessionContext.esAdmin());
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

        OperationResult<Transaccion> r = comprar(cliente, juego.getId(), false);
        assertTrue(r.isSuccess(), r.getMessage());
        assertEquals(29, puntos(cliente));
        assertEquals(1, contarClaves(juego.getId(), EstadoClave.ASIGNADA));
        Integer claveEntregada = r.getData().getLineas().get(0).getClaveDigitalId();
        assertTrue(claveEntregada != null && claveEntregada > 0, "La compra guarda qué clave se entregó");

        assertFalse(comprar(cliente, juego.getId(), false).isSuccess(), "RN-06");
        assertFalse(alquilar(cliente, juego.getId(), 1, false).isSuccess(), "RN-06");
    }

    @Test
    void canjeDePuntosDescuentaCincoEuros() {
        Videojuego juego = nuevoJuego(1, "20.00", "3.00");
        int cliente = nuevoCliente();
        darPuntos(cliente, 150);

        OperationResult<Transaccion> r = comprar(cliente, juego.getId(), true);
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
            OperationResult<Transaccion> r = alquilar(cliente, nuevoJuego(1, "30.00", "5.00").getId(), 2, false);
            assertTrue(r.isSuccess(), r.getMessage());
            assertEquals(new BigDecimal("10.00"), r.getData().getTotal());
        }
        OperationResult<Transaccion> tercero = alquilar(cliente, nuevoJuego(1, "30.00", "5.00").getId(), 1, false);
        assertFalse(tercero.isSuccess());
        assertTrue(tercero.getMessage().contains("RN-01"));
    }

    @Test
    void clienteSancionadoNoPuedeAlquilar() {
        OperationResult<Rol> login = auth.login("cliente_moroso", DEMO_PASSWORD);
        assertTrue(login.isSuccess());
        int moroso = SessionContext.getCliente().getId();
        OperationResult<Transaccion> r = alquilar(moroso, nuevoJuego(1, "30.00", "5.00").getId(), 1, false);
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
        alquilar(cliente, juego.getId(), 1, false);
        int alquiler = alquilerDe(cliente, juego.getId());

        assertFalse(prorrogar(cliente, alquiler, 1, false).isSuccess(), "Quedan 7 días: aún no se puede extender");

        moverFechaLimite(alquiler, "DATEADD('DAY', 2, CURRENT_TIMESTAMP)"); // Quedan 2 días
        OperationResult<?> r = prorrogar(cliente, alquiler, 2, false);
        assertTrue(r.isSuccess(), r.getMessage());
        assertEquals(2, entero("SELECT COUNT(*) FROM transacciones WHERE cliente_id = ?", cliente), "Alquiler + prórroga");
        assertEquals(4 + 8, puntos(cliente), "Puntos del alquiler y de la prórroga");
    }

    @Test
    void soloUnaExtensionDeComoMaximoDosSemanas() {
        Videojuego juego = nuevoJuego(1, "30.00", "4.00");
        int cliente = nuevoCliente();
        assertFalse(alquilar(cliente, juego.getId(), 3, false).isSuccess(), "Máximo 2 semanas al alquilar");
        alquilar(cliente, juego.getId(), 2, false);
        int alquiler = alquilerDe(cliente, juego.getId());
        moverFechaLimite(alquiler, "DATEADD('DAY', 1, CURRENT_TIMESTAMP)");

        assertFalse(prorrogar(cliente, alquiler, 3, false).isSuccess(), "Máximo 2 semanas al extender");
        assertTrue(prorrogar(cliente, alquiler, 1, false).isSuccess());
        moverFechaLimite(alquiler, "DATEADD('DAY', 1, CURRENT_TIMESTAMP)");
        assertFalse(prorrogar(cliente, alquiler, 1, false).isSuccess(), "Segunda extensión rechazada");

        // Tampoco se puede alargar dejándolo vencer y reactivándolo
        moverFechaLimite(alquiler, "DATEADD('HOUR', -5, CURRENT_TIMESTAMP)");
        assertFalse(reactivar(cliente, alquiler, 1, false).isSuccess(), "La reactivación cuenta como extensión");
    }

    @Test
    void alVencerTrasUsarLaExtensionTerminaSinSancionYLiberaLaClave() {
        Videojuego juego = nuevoJuego(1, "30.00", "4.00");
        int cliente = nuevoCliente();
        alquilar(cliente, juego.getId(), 1, false);
        int alquiler = alquilerDe(cliente, juego.getId());
        moverFechaLimite(alquiler, "DATEADD('DAY', 1, CURRENT_TIMESTAMP)");
        assertTrue(prorrogar(cliente, alquiler, 1, false).isSuccess());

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
        alquilar(cliente, juego.getId(), 1, false);
        int alquiler = alquilerDe(cliente, juego.getId());
        moverFechaLimite(alquiler, "DATEADD('HOUR', -30, CURRENT_TIMESTAMP)"); // 30 h tarde = 2 días

        vencimientos.procesar();
        assertEquals(EstadoLicencia.SUSPENDIDO.name(), estadoLicencia(alquiler));
        assertFalse(prorrogar(cliente, alquiler, 1, false).isSuccess(), "Vencido: hay que reactivar");

        OperationResult<?> r = reactivar(cliente, alquiler, 1, false);
        assertTrue(r.isSuccess(), r.getMessage());
        assertEquals(EstadoLicencia.ACTIVO.name(), estadoLicencia(alquiler));
        // 4,50 € de la semana + 2 días × 1,50 €
        assertEquals(0, new BigDecimal("7.50").compareTo(decimal(
                "SELECT total FROM transacciones WHERE cliente_id = ? ORDER BY id DESC LIMIT 1", cliente)));
    }

    // Añadido tras el análisis de JaCoCo: presupuestoProrroga y presupuestoReactivacion
    // (el importe que ve el cliente ANTES de pagar) tenían un 0 % de cobertura.
    @Test
    void elPresupuestoQueVeElClienteCoincideConLoQueSeCobra() {
        int cliente = nuevoCliente();

        // Prórroga de 2 semanas a 4,50 € canjeando 100 puntos: 9,00 € − 5,00 € = 4,00 €
        Videojuego juego = nuevoJuego(1, "30.00", "4.50");
        alquilar(cliente, juego.getId(), 1, false);                  // 4,50 € → +4 puntos
        darPuntos(cliente, 100);                                      // 104 puntos
        int alquiler = alquilerDe(cliente, juego.getId());
        moverFechaLimite(alquiler, "DATEADD('DAY', 2, CURRENT_TIMESTAMP)");
        comoCliente(cliente);
        BibliotecaService.PresupuestoRenovacion p = biblioteca.presupuestoProrroga(cliente, alquiler, 2, true);
        assertEquals(new BigDecimal("9.00"), p.importe().subtotal());
        assertEquals(new BigDecimal("4.00"), p.importe().total());
        assertEquals(100, p.importe().puntosCanjeados());
        assertEquals(0, p.diasDemora());

        assertTrue(prorrogar(cliente, alquiler, 2, true).isSuccess());
        assertEquals(0, p.importe().total().compareTo(ultimoCobro(cliente)), "Se cobra lo presupuestado");
        assertEquals(p.nuevaFechaLimite(), fechaLimite(alquiler), "La nueva fecha es la anunciada");
        assertEquals(104 - 100 + 4, puntos(cliente));

        // Reactivación de 1 semana con 30 h de retraso: 4,50 € + 2 días × 1,50 € = 7,50 €
        Videojuego otro = nuevoJuego(1, "30.00", "4.50");
        alquilar(cliente, otro.getId(), 1, false);
        int vencido = alquilerDe(cliente, otro.getId());
        moverFechaLimite(vencido, "DATEADD('HOUR', -30, CURRENT_TIMESTAMP)");
        comoCliente(cliente);
        BibliotecaService.PresupuestoRenovacion r = biblioteca.presupuestoReactivacion(cliente, vencido, 1, false);
        assertEquals(new BigDecimal("3.00"), r.importe().recargo());
        assertEquals(new BigDecimal("7.50"), r.importe().total());
        assertEquals(2, r.diasDemora());

        assertTrue(reactivar(cliente, vencido, 1, false).isSuccess());
        assertEquals(0, r.importe().total().compareTo(ultimoCobro(cliente)), "Se cobra lo presupuestado");

        // SEC-02: nadie puede pedir el presupuesto del alquiler de otro cliente
        comoCliente(nuevoCliente());
        assertThrows(AccesoDenegadoException.class, () -> biblioteca.presupuestoProrroga(cliente, alquiler, 1, false));
        SessionContext.cerrar();
    }

    @Test
    void masDeTresDiasRevocaSancionaYApartaLaClaveParaLaCola() {
        Videojuego juego = nuevoJuego(1, "30.00", "4.00");
        int moroso = nuevoCliente();
        int enEspera = nuevoCliente();
        int otro = nuevoCliente();
        alquilar(moroso, juego.getId(), 1, false);
        assertTrue(reservar(enEspera, juego.getId()).isSuccess(), "Sin stock: se puede reservar");
        int alquiler = alquilerDe(moroso, juego.getId());
        moverFechaLimite(alquiler, "DATEADD('DAY', -4, CURRENT_TIMESTAMP)");

        VencimientoService.Resumen resumen = vencimientos.procesar();
        assertTrue(resumen.revocados() >= 1);
        assertEquals(EstadoLicencia.REVOCADO.name(), estadoLicencia(alquiler));
        assertTrue(sancionado(moroso), "RN-03: cuenta restringida");
        assertFalse(reactivar(moroso, alquiler, 1, false).isSuccess(), "CL-02: ya no se puede reactivar");

        // RN-04: la clave liberada queda apartada para el primero de la cola, no para el público
        assertFalse(comprar(otro, juego.getId(), false).isSuccess(), "Bloqueada para el público");
        assertTrue(comprar(enEspera, juego.getId(), false).isSuccess(), "El de la cola sí puede");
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
        comprar(comprador, juego.getId(), false);
        reservar(primero, juego.getId());
        reservar(segundo, juego.getId());

        comoAdmin();
        OperationResult<Integer> r = admin.cargarLoteClaves(juego.getId(), List.of("FIFO-" + juego.getId() + "-AAAA"));
        assertTrue(r.isSuccess(), r.getMessage());

        assertTrue(contexto(primero).juegosApartados().contains(juego.getId()), "El primero recibe la clave");
        assertTrue(contexto(segundo).juegosEnCola().contains(juego.getId()), "El segundo sigue esperando");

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

    // ------------------------------------------------------------------
    // Auditoría de seguridad SEC-02: cada cliente solo opera sobre su cuenta
    // ------------------------------------------------------------------

    @Test
    void unClienteConSesionNoPuedeComprarNiVerLaBibliotecaDeOtro() {
        Videojuego juego = nuevoJuego(1, "30.00", "4.00");
        int victima = nuevoCliente();
        int atacante = nuevoCliente();
        comoCliente(atacante);

        OperationResult<Transaccion> r = tienda.comprar(victima, juego.getId(), false);
        assertFalse(r.isSuccess());
        assertEquals("No puedes consultar ni modificar la cuenta de otro cliente.", r.getMessage());
        assertEquals(0, entero("SELECT COUNT(*) FROM transacciones WHERE cliente_id = ?", victima), "Sin cargo a la víctima");
        assertThrows(AccesoDenegadoException.class, () -> biblioteca.getBiblioteca(victima));
        assertThrows(AccesoDenegadoException.class, () -> biblioteca.getHistorial(victima));

        SessionContext.cerrar();
        assertFalse(tienda.alquilar(victima, juego.getId(), 1, false).isSuccess(), "Sin sesión tampoco");
    }

    @Test
    void unClienteNoPuedeTocarElAlquilerDeOtro() {
        Videojuego juego = nuevoJuego(1, "30.00", "4.00");
        int duenyo = nuevoCliente();
        int intruso = nuevoCliente();
        alquilar(duenyo, juego.getId(), 1, false);
        int alquiler = alquilerDe(duenyo, juego.getId());
        assertFalse(prorrogar(intruso, alquiler, 1, false).isSuccess());
    }

    // ------------------------------------------------------------------
    // Historial del cliente y métricas del administrador (TransaccionDAO)
    // Añadido tras el análisis de JaCoCo: TransaccionDAOImpl solo tenía un 22 % de cobertura.
    // ------------------------------------------------------------------

    @Test
    void historialYMetricasReflejanCompraYAlquiler() {
        Videojuego compra = nuevoJuego(1, "20.00", "3.00");
        Videojuego alquiler = nuevoJuego(1, "30.00", "4.50");
        int cliente = nuevoCliente();
        comoAdmin();
        MetricasDTO antes = admin.getMetricas();

        assertTrue(comprar(cliente, compra.getId(), false).isSuccess());
        assertTrue(alquilar(cliente, alquiler.getId(), 2, false).isSuccess());

        comoCliente(cliente);
        List<Transaccion> historial = biblioteca.getHistorial(cliente);
        assertEquals(2, historial.size());
        assertEquals(List.of(TipoTransaccion.ALQUILER, TipoTransaccion.VENTA),
                historial.stream().map(Transaccion::getTipo).toList(), "Más reciente primero");
        assertEquals(alquiler.getId(), historial.get(0).getLineas().get(0).getVideojuegoId());

        comoAdmin();
        MetricasDTO despues = admin.getMetricas();
        assertEquals(antes.numVentas() + 1, despues.numVentas());
        assertEquals(antes.numAlquileres() + 1, despues.numAlquileres());
        assertEquals(0, antes.ingresosTotales().add(new BigDecimal("29.00")).compareTo(despues.ingresosTotales()),
                "20,00 € de la compra + 2 semanas × 4,50 €");
        assertEquals(antes.clavesAsignadas() + 1, despues.clavesAsignadas());
        assertEquals(antes.clavesEnAlquiler() + 1, despues.clavesEnAlquiler());
        List<Transaccion> ultimas = admin.getUltimasTransacciones(2);
        assertEquals(2, ultimas.size());
        assertTrue(ultimas.stream().allMatch(t -> t.getClienteId() == cliente));
        assertEquals(1, admin.getUltimasTransacciones(-5).size(), "Límite no válido: se ajusta a 1 (SEC-08)");
        SessionContext.cerrar();
    }

    // ------------------------------------------------------------------
    // Utilidades de los tests
    // ------------------------------------------------------------------

    // Envoltorios: abren la sesión del cliente que hace cada operación, como haría la interfaz
    private static void comoCliente(int clienteId) {
        SessionContext.iniciarCliente(new Cliente(clienteId, "cliente" + clienteId, null, "c@test.com", null, 0, false));
    }

    private static OperationResult<Transaccion> comprar(int cliente, int juego, boolean canjear) {
        comoCliente(cliente);
        return tienda.comprar(cliente, juego, canjear);
    }

    private static OperationResult<Transaccion> alquilar(int cliente, int juego, int semanas, boolean canjear) {
        comoCliente(cliente);
        return tienda.alquilar(cliente, juego, semanas, canjear);
    }

    private static OperationResult<com.pablo.gamestore.model.Reserva> reservar(int cliente, int juego) {
        comoCliente(cliente);
        return tienda.reservar(cliente, juego);
    }

    private static OperationResult<com.pablo.gamestore.model.AlquilerDetalle> prorrogar(int cliente, int alquiler, int semanas, boolean canjear) {
        comoCliente(cliente);
        return biblioteca.prorrogar(cliente, alquiler, semanas, canjear);
    }

    private static OperationResult<com.pablo.gamestore.model.AlquilerDetalle> reactivar(int cliente, int alquiler, int semanas, boolean canjear) {
        comoCliente(cliente);
        return biblioteca.reactivar(cliente, alquiler, semanas, canjear);
    }

    private static com.pablo.gamestore.dto.ContextoClienteDTO contexto(int cliente) {
        comoCliente(cliente);
        return tienda.getContextoCliente(cliente);
    }

    private static List<BibliotecaItemDTO> bibliotecaDe(int cliente) {
        comoCliente(cliente);
        return biblioteca.getBiblioteca(cliente);
    }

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
        return bibliotecaDe(clienteId).stream()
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

    private static BigDecimal ultimoCobro(int clienteId) {
        return decimal("SELECT total FROM transacciones WHERE cliente_id = ? ORDER BY id DESC LIMIT 1", clienteId);
    }

    private static java.time.LocalDateTime fechaLimite(int alquilerId) {
        return TransactionManager.lectura(conn -> consulta(conn,
                "SELECT fecha_limite FROM alquiler_detalles WHERE id = ?", alquilerId).getTimestamp(1).toLocalDateTime());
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

    private static int entero(String sql, int ignorado, String param) {
        return TransactionManager.lectura(conn -> {
            PreparedStatement ps = conn.prepareStatement(sql);
            ps.setString(1, param);
            return primero(ps).getInt(1);
        });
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
