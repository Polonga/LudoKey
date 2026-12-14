package com.pablo.gamestore.service;

import com.pablo.gamestore.dao.AlquilerDetalleDAO;
import com.pablo.gamestore.dao.BibliotecaDAO;
import com.pablo.gamestore.dao.ClaveDigitalDAO;
import com.pablo.gamestore.dao.ClienteDAO;
import com.pablo.gamestore.dao.ReservaDAO;
import com.pablo.gamestore.dao.TransaccionDAO;
import com.pablo.gamestore.dao.VideojuegoDAO;
import com.pablo.gamestore.model.ClaveDigital;
import com.pablo.gamestore.model.Cliente;
import com.pablo.gamestore.model.EstadoClave;
import com.pablo.gamestore.model.Transaccion;
import com.pablo.gamestore.model.Videojuego;
import com.pablo.gamestore.security.SessionContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias de compra y alquiler (CU-03, CU-06) aislando los siete DAO con Mockito.
 *
 * Interesan sobre todo los caminos de error: qué pasa si no quedan claves, si otro cliente
 * se lleva la última clave a la vez o si se piden semanas fuera de rango. En todos ellos
 * NO debe registrarse ningún cobro.
 */
@ExtendWith(MockitoExtension.class)
class TiendaServiceTest {

    private static final int CLIENTE = 5;
    private static final int JUEGO = 3;

    @Mock private VideojuegoDAO videojuegoDAO;
    @Mock private ClaveDigitalDAO claveDAO;
    @Mock private ClienteDAO clienteDAO;
    @Mock private TransaccionDAO transaccionDAO;
    @Mock private AlquilerDetalleDAO alquilerDAO;
    @Mock private ReservaDAO reservaDAO;
    @Mock private BibliotecaDAO bibliotecaDAO;

    private TransaccionesSimuladas bd;
    private TiendaService tienda;

    @BeforeEach
    void preparar() {
        bd = new TransaccionesSimuladas();
        tienda = new TiendaService(videojuegoDAO, claveDAO, clienteDAO, transaccionDAO, alquilerDAO, reservaDAO, bibliotecaDAO);
        sesionDe(CLIENTE);
    }

    @AfterEach
    void limpiar() {
        bd.close();
        SessionContext.cerrar();
    }

    private static void sesionDe(int clienteId) {
        SessionContext.iniciarCliente(new Cliente(clienteId, "ana", "h", "a@a.com", null, 0, false));
    }

    private void clienteYJuegoExisten(boolean juegoActivo) throws SQLException {
        when(clienteDAO.findById(bd.conn, CLIENTE))
                .thenReturn(Optional.of(new Cliente(CLIENTE, "ana", "h", "a@a.com", null, 40, false)));
        when(videojuegoDAO.findById(bd.conn, JUEGO)).thenReturn(Optional.of(new Videojuego(JUEGO, "Celeste", "Plataformas",
                7, "", new BigDecimal("19.99"), new BigDecimal("3.00"), juegoActivo)));
    }

    @Test
    @DisplayName("Compra correcta: asigna la clave, registra la venta y suma 1 punto por euro")
    void compraCorrecta() throws SQLException {
        clienteYJuegoExisten(true);
        when(claveDAO.findPrimeraLibre(bd.conn, JUEGO)).thenReturn(Optional.of(new ClaveDigital(80, "CE-AAAA-BBBB", EstadoClave.DISPONIBLE, false)));
        when(claveDAO.cambiarEstado(bd.conn, 80, EstadoClave.DISPONIBLE, EstadoClave.ASIGNADA)).thenReturn(true);
        when(clienteDAO.actualizarPuntos(bd.conn, CLIENTE, 0, 19)).thenReturn(true);

        OperationResult<Transaccion> r = tienda.comprar(CLIENTE, JUEGO, false);

        assertTrue(r.isSuccess(), r.getMessage());
        assertTrue(r.getMessage().contains("CE-AAAA-BBBB"), "El cliente recibe su código");
        assertEquals(new BigDecimal("19.99"), r.getData().getTotal());
        assertEquals(80, r.getData().getLineas().get(0).getClaveDigitalId());
        verify(transaccionDAO).insert(bd.conn, r.getData());
    }

    @Test
    @DisplayName("CL-01: sin claves libres la compra se rechaza y no se cobra nada")
    void sinClavesNoSeCobra() throws SQLException {
        clienteYJuegoExisten(true);
        when(claveDAO.findPrimeraLibre(bd.conn, JUEGO)).thenReturn(Optional.empty());

        OperationResult<Transaccion> r = tienda.comprar(CLIENTE, JUEGO, false);

        assertFalse(r.isSuccess());
        assertTrue(r.getMessage().contains("CL-01"));
        verify(transaccionDAO, never()).insert(any(), any());
        verify(clienteDAO, never()).actualizarPuntos(any(), anyInt(), anyInt(), anyInt());
    }

    @Test
    @DisplayName("Concurrencia: si otro cliente se lleva la clave a la vez, no se registra el cobro")
    void claveAsignadaAOtroALaVez() throws SQLException {
        clienteYJuegoExisten(true);
        when(claveDAO.findPrimeraLibre(bd.conn, JUEGO)).thenReturn(Optional.of(new ClaveDigital(80, "X-1", EstadoClave.DISPONIBLE, false)));
        when(claveDAO.cambiarEstado(bd.conn, 80, EstadoClave.DISPONIBLE, EstadoClave.ASIGNADA)).thenReturn(false);

        OperationResult<Transaccion> r = tienda.comprar(CLIENTE, JUEGO, false);

        assertFalse(r.isSuccess());
        assertEquals("La clave acaba de asignarse a otro cliente. Vuelve a intentarlo.", r.getMessage());
        verify(transaccionDAO, never()).insert(any(), any());
    }

    @Test
    @DisplayName("Un juego dado de baja no se puede comprar aunque exista")
    void juegoDadoDeBajaNoSeVende() throws SQLException {
        clienteYJuegoExisten(false);

        OperationResult<Transaccion> r = tienda.comprar(CLIENTE, JUEGO, false);

        assertFalse(r.isSuccess());
        assertEquals("El videojuego no está disponible en el catálogo.", r.getMessage());
        verifyNoInteractions(claveDAO, transaccionDAO);
    }

    @Test
    @DisplayName("CP08 · Cliente inexistente: se gestiona con un mensaje, sin excepción")
    void clienteInexistente() throws SQLException {
        sesionDe(404);
        when(clienteDAO.findById(bd.conn, 404)).thenReturn(Optional.empty());

        OperationResult<Transaccion> r = tienda.comprar(404, JUEGO, false);

        assertFalse(r.isSuccess());
        assertEquals("El cliente no existe.", r.getMessage());
    }

    @ParameterizedTest(name = "Alquiler de {0} semanas rechazado antes de tocar la BBDD")
    @ValueSource(ints = {-1, 0, 3, 52})
    void semanasFueraDeRangoNoLleganALaBaseDeDatos(int semanas) {
        OperationResult<Transaccion> r = tienda.alquilar(CLIENTE, JUEGO, semanas, false);

        assertFalse(r.isSuccess());
        assertEquals("El número de semanas debe estar entre 1 y 2.", r.getMessage());
        verifyNoInteractions(videojuegoDAO, claveDAO, clienteDAO, transaccionDAO, alquilerDAO);
    }

    @ParameterizedTest(name = "SEC-08: presupuesto de {0} semanas rechazado")
    @ValueSource(ints = {0, 3})
    @DisplayName("SEC-08: el presupuesto también valida las semanas, no solo la interfaz")
    void presupuestoConSemanasFueraDeRango(int semanas) {
        Videojuego juego = new Videojuego(JUEGO, "Celeste", "Plataformas", 7, "",
                new BigDecimal("19.99"), new BigDecimal("3.00"), true);

        BusinessException e = assertThrows(BusinessException.class,
                () -> tienda.presupuestoAlquiler(juego, semanas, false, 0));
        assertEquals("El número de semanas debe estar entre 1 y 2.", e.getMessage());
    }

    @Test
    @DisplayName("RN-01: con 2 alquileres vigentes no se puede contratar un tercero")
    void maximoDosAlquileres() throws SQLException {
        when(clienteDAO.findById(bd.conn, CLIENTE))
                .thenReturn(Optional.of(new Cliente(CLIENTE, "ana", "h", "a@a.com", null, 0, false)));
        when(alquilerDAO.contarAlquileresVigentes(bd.conn, CLIENTE)).thenReturn(2);

        OperationResult<Transaccion> r = tienda.alquilar(CLIENTE, JUEGO, 1, false);

        assertFalse(r.isSuccess());
        assertTrue(r.getMessage().contains("RN-01"));
        verify(claveDAO, never()).cambiarEstado(eq(bd.conn), anyInt(), any(), any());
    }

    // ------------------------------------------------------------------
    // Auditoría de seguridad SEC-02
    // ------------------------------------------------------------------

    @Test
    @DisplayName("SEC-02: con la sesión de un cliente no se puede comprar a cargo de otro (ni se llega a la BBDD)")
    void noSePuedeComprarEnNombreDeOtroCliente() {
        OperationResult<Transaccion> r = tienda.comprar(99, JUEGO, true);

        assertFalse(r.isSuccess());
        assertEquals("No puedes consultar ni modificar la cuenta de otro cliente.", r.getMessage());
        verifyNoInteractions(clienteDAO, claveDAO, transaccionDAO);
    }

    @Test
    @DisplayName("SEC-02: sin sesión iniciada no se puede alquilar ni reservar")
    void sinSesionNoHayOperacionesDeCliente() {
        SessionContext.cerrar();

        assertFalse(tienda.alquilar(CLIENTE, JUEGO, 1, false).isSuccess());
        assertFalse(tienda.reservar(CLIENTE, JUEGO).isSuccess());
        verifyNoInteractions(clienteDAO, alquilerDAO, reservaDAO);
    }
}
