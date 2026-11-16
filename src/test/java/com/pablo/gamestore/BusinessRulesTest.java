package com.pablo.gamestore;

import com.pablo.gamestore.dao.ClienteDAO;
import com.pablo.gamestore.dao.ClienteDAOImpl;
import com.pablo.gamestore.model.*;
import com.pablo.gamestore.service.*;
import com.pablo.gamestore.util.DatabaseConnection;
import org.junit.jupiter.api.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class BusinessRulesTest {

    private static TiendaService tiendaService;
    private static BibliotecaService bibliotecaService;
    private static AuthService authService;
    private static IaService iaService;
    private static ClienteDAO clienteDAO;

    @BeforeAll
    static void setUp() {
        tiendaService = new TiendaService();
        bibliotecaService = new BibliotecaService();
        authService = new AuthService();
        iaService = new IaService();
        clienteDAO = new ClienteDAOImpl();
    }

    @AfterAll
    static void tearDown() {
        DatabaseConnection.closePool();
    }

    @Test
    @Order(1)
    void testAuthService() {
        // Login admin existente
        OperationResult<Object> loginAdmin = authService.login("admin", "admin123");
        assertTrue(loginAdmin.isSuccess(), "Login de admin debe ser exitoso");

        // Login cliente con contraseña incorrecta
        OperationResult<Object> loginFail = authService.login("pablo", "erronea");
        assertFalse(loginFail.isSuccess(), "Login con contraseña incorrecta debe fallar");

        // Registro de nuevo usuario (CL-03: unicidad)
        String testUser = "test_user_" + System.currentTimeMillis();
        OperationResult<Cliente> reg = authService.registrarCliente(testUser, testUser + "@test.com", "password123", "654321987");
        assertTrue(reg.isSuccess(), "El registro de nuevo cliente debe ser exitoso");
    }

    @Test
    @Order(2)
    void testRN06_RestriccionDuplicidadBiblioteca() {
        // Cliente pablo compra permanentemente The Witcher 3 (id 1)
        Cliente pablo = clienteDAO.findByUsername("pablo").orElseThrow();
        OperationResult<Transaccion> compra1 = tiendaService.comprarVideojuego(pablo.getId(), 1, false);
        assertTrue(compra1.isSuccess(), "Primera compra de The Witcher 3 debe completarse");

        // Intentar volver a comprar o alquilar el mismo juego debe bloquearse (RN-06)
        OperationResult<Transaccion> compraDuplicada = tiendaService.comprarVideojuego(pablo.getId(), 1, false);
        assertFalse(compraDuplicada.isSuccess(), "No debe permitirse compra duplicada de licencia activa (RN-06)");

        OperationResult<Transaccion> alquilerDuplicado = tiendaService.alquilarVideojuego(pablo.getId(), 1, 1, false);
        assertFalse(alquilerDuplicado.isSuccess(), "No debe permitirse alquilar un título ya en propiedad (RN-06)");
    }

    @Test
    @Order(3)
    void testRN01_LimiteDosAlquileresSimultaneos() {
        Cliente jugador1 = clienteDAO.findByUsername("jugador1").orElseThrow();

        // Alquiler 1: Elden Ring (id 2)
        OperationResult<Transaccion> alq1 = tiendaService.alquilarVideojuego(jugador1.getId(), 2, 1, false);
        assertTrue(alq1.isSuccess(), "Primer alquiler debe ser aceptado");

        // Alquiler 2: Hollow Knight (id 3)
        OperationResult<Transaccion> alq2 = tiendaService.alquilarVideojuego(jugador1.getId(), 3, 1, false);
        assertTrue(alq2.isSuccess(), "Segundo alquiler debe ser aceptado");

        // Alquiler 3: Cyberpunk 2077 (id 4) -> Debe bloquearse por cupo superado (RN-01)
        OperationResult<Transaccion> alq3 = tiendaService.alquilarVideojuego(jugador1.getId(), 4, 1, false);
        assertFalse(alq3.isSuccess(), "El tercer alquiler simultáneo debe bloquearse (RN-01)");
        assertTrue(alq3.getMessage().contains("RN-01"), "El mensaje debe hacer referencia a la regla RN-01");
    }

    @Test
    @Order(4)
    void testRN03_CuentaSancionadaPorMoraNoPuedeAlquilar() {
        Cliente moroso = clienteDAO.findByUsername("cliente_moroso").orElseThrow();
        assertFalse(moroso.puedeAlquilar(), "El cliente moroso debe figurar con sanciones");

        OperationResult<Transaccion> alqMoroso = tiendaService.alquilarVideojuego(moroso.getId(), 5, 1, false);
        assertFalse(alqMoroso.isSuccess(), "El cliente sancionado no debe poder tramitar alquileres (RN-03)");
    }

    @Test
    @Order(5)
    void testRN02_CalculoDemoraYRecargoMora() {
        // Validar cálculo de recargo de 1,50 €/día sobre AlquilerDetalle
        AlquilerDetalle detalle = new AlquilerDetalle();
        // Simular fecha límite hace 2 días (periodo de cortesía)
        detalle.setFechaLimite(LocalDateTime.now().minusDays(2));

        assertTrue(detalle.estaEnPeriodoCortesia(), "Debe estar en periodo de cortesía (<= 3 días)");
        assertFalse(detalle.debeRevocarse(), "No debe revocarse aún");
        assertEquals(2, detalle.getDiasDemora());

        BigDecimal penalizacionEsperada = new BigDecimal("1.50").multiply(BigDecimal.valueOf(2));
        assertEquals(0, penalizacionEsperada.compareTo(detalle.calcularPenalizacion()),
                "El recargo de mora debe ser 1,50 € por cada día de retraso (RN-02)");
        assertEquals("ROJO", detalle.getSemaforoColor(), "Debe mostrarse en semáforo ROJO");
    }

    @Test
    @Order(6)
    void testRN04_ColaReservasFIFO() {
        Cliente jugador1 = clienteDAO.findByUsername("jugador1").orElseThrow();

        // Baldur's Gate 3 (id 7): Alquilar la única clave disponible para agotar stock
        tiendaService.comprarVideojuego(pabloId(), 7, false);

        // Ahora sin stock, registrar reserva en lista de espera
        OperationResult<Reserva> reserva = tiendaService.reservarVideojuego(jugador1.getId(), 7);
        assertTrue(reserva.isSuccess(), "Debe permitir inscribirse en cola de reservas FIFO cuando no hay stock");
        assertEquals(EstadoReserva.PENDIENTE, reserva.getData().getEstadoReserva());
    }

    @Test
    @Order(7)
    void testRN05_CanjePuntosFidelidad() {
        // Pablo tiene inicialmente 120 puntos (> 100)
        Cliente pablo = clienteDAO.findByUsername("pablo").orElseThrow();
        assertTrue(pablo.getPuntosFidelidad() >= 100);

        // Comprar Celeste (19.99 €) canjeando 100 puntos (descuento de 5.00 €)
        OperationResult<Transaccion> compraPuntos = tiendaService.comprarVideojuego(pablo.getId(), 5, true);
        assertTrue(compraPuntos.isSuccess());

        BigDecimal totalEsperado = new BigDecimal("19.99").subtract(new BigDecimal("5.00"));
        assertEquals(0, totalEsperado.compareTo(compraPuntos.getData().getTotal()),
                "El total debe reflejar el descuento directo de 5,00 € por canje de 100 puntos (RN-05)");
    }

    @Test
    @Order(8)
    void testIaService_ResilienciaYFallback() throws ExecutionException, InterruptedException {
        // Autocompletado de ficha técnica con fallback local
        Map<String, Object> ficha = iaService.autocompletarFichaAsync("Super Mario Bros").get();
        assertNotNull(ficha);
        assertTrue(ficha.containsKey("genero"));
        assertTrue(ficha.containsKey("pegi"));
        assertTrue(ficha.containsKey("sinopsis"));

        // Búsqueda semántica
        List<Videojuego> recomendados = iaService.buscarSemanticoAsync("juego de rol por turnos").get();
        assertNotNull(recomendados);
        assertFalse(recomendados.isEmpty(), "La búsqueda semántica debe retornar sugerencias del catálogo");
    }

    private int pabloId() {
        return clienteDAO.findByUsername("pablo").map(Cliente::getId).orElse(1);
    }
}
