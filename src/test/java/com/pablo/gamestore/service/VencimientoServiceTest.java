package com.pablo.gamestore.service;

import com.pablo.gamestore.dao.AlquilerDetalleDAO;
import com.pablo.gamestore.dao.ClaveDigitalDAO;
import com.pablo.gamestore.dao.ClienteDAO;
import com.pablo.gamestore.dao.ReservaDAO;
import com.pablo.gamestore.model.AlquilerDetalle;
import com.pablo.gamestore.model.EstadoClave;
import com.pablo.gamestore.model.EstadoReserva;
import com.pablo.gamestore.model.Reserva;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias del control de caducidades (RN-02, RN-03, RN-04) con Mockito.
 *
 * Aquí el mock aporta lo que una BBDD real no da fácilmente: forzar que una revocación
 * falle a mitad del proceso y comprobar que las demás licencias se siguen procesando.
 */
@ExtendWith(MockitoExtension.class)
class VencimientoServiceTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 14, 12, 0);

    @Mock private AlquilerDetalleDAO alquilerDAO;
    @Mock private ClaveDigitalDAO claveDAO;
    @Mock private ClienteDAO clienteDAO;
    @Mock private ReservaDAO reservaDAO;

    private TransaccionesSimuladas bd;
    private VencimientoService servicio;

    @BeforeEach
    void preparar() {
        bd = new TransaccionesSimuladas();
        servicio = new VencimientoService(alquilerDAO, claveDAO, clienteDAO, reservaDAO);
    }

    @AfterEach
    void limpiar() {
        bd.close();
    }

    private static AlquilerDetalle alquiler(int id, int clienteId, int claveId, int videojuegoId, LocalDateTime limite) {
        AlquilerDetalle d = new AlquilerDetalle(100 + id, claveId, limite);
        d.setId(id);
        d.setClienteId(clienteId);
        d.setVideojuegoId(videojuegoId);
        return d;
    }

    @Test
    @DisplayName("RN-03 + RN-04: más de 3 días vencido → revoca, sanciona, libera la clave y la aparta para el primero de la cola")
    void revocaSancionaYApartaLaClaveParaLaCola() throws SQLException {
        AlquilerDetalle moroso = alquiler(1, 10, 55, 3, AHORA.minusDays(4));
        Reserva primeraEnCola = new Reserva(9, 20, 3, AHORA.minusDays(2), EstadoReserva.PENDIENTE);
        when(alquilerDAO.findParaRevocar(bd.conn, AHORA.minusDays(3))).thenReturn(List.of(moroso));
        when(alquilerDAO.revocar(bd.conn, 1)).thenReturn(true);
        when(reservaDAO.findPrimeraEnEspera(bd.conn, 3)).thenReturn(Optional.of(primeraEnCola));
        when(reservaDAO.apartarClave(bd.conn, 9, 55)).thenReturn(true);

        VencimientoService.Resumen resumen = servicio.procesar(AHORA);

        assertEquals(new VencimientoService.Resumen(0, 1, 0, 1), resumen);
        InOrder orden = inOrder(alquilerDAO, clienteDAO, claveDAO, reservaDAO);
        orden.verify(alquilerDAO).revocar(bd.conn, 1);
        orden.verify(clienteDAO).setSancionado(bd.conn, 10, true);
        orden.verify(claveDAO).cambiarEstado(bd.conn, 55, EstadoClave.EN_ALQUILER, EstadoClave.DISPONIBLE);
        orden.verify(reservaDAO).apartarClave(bd.conn, 9, 55);
    }

    @Test
    @DisplayName("Si una revocación falla por la BBDD, el resto de licencias se procesa igualmente")
    void unFalloEnUnaLicenciaNoDetieneLasDemas() throws SQLException {
        AlquilerDetalle falla = alquiler(1, 10, 55, 3, AHORA.minusDays(5));
        AlquilerDetalle ok = alquiler(2, 11, 56, 4, AHORA.minusDays(4));
        when(alquilerDAO.findParaRevocar(bd.conn, AHORA.minusDays(3))).thenReturn(List.of(falla, ok));
        when(alquilerDAO.revocar(bd.conn, 1)).thenThrow(new SQLException("Deadlock"));
        when(alquilerDAO.revocar(bd.conn, 2)).thenReturn(true);

        VencimientoService.Resumen resumen = servicio.procesar(AHORA);

        assertEquals(1, resumen.revocados(), "Solo cuenta la que se pudo revocar");
        verify(clienteDAO, never()).setSancionado(bd.conn, 10, true);
        verify(clienteDAO).setSancionado(bd.conn, 11, true);
        verify(claveDAO).cambiarEstado(bd.conn, 56, EstadoClave.EN_ALQUILER, EstadoClave.DISPONIBLE);
    }

    @Test
    @DisplayName("Alquiler que ya usó su extensión: termina sin sanción y la clave vuelve a la tienda si no hay cola")
    void alquilerTerminadoNoSanciona() throws SQLException {
        AlquilerDetalle terminado = alquiler(3, 12, 57, 5, AHORA.minusHours(1));
        when(alquilerDAO.findTerminados(bd.conn, AHORA)).thenReturn(List.of(terminado));
        when(alquilerDAO.revocar(bd.conn, 3)).thenReturn(true);

        VencimientoService.Resumen resumen = servicio.procesar(AHORA);

        assertEquals(new VencimientoService.Resumen(0, 0, 1, 0), resumen);
        verify(clienteDAO, never()).setSancionado(eq(bd.conn), anyInt(), anyBoolean());
        verify(claveDAO).cambiarEstado(bd.conn, 57, EstadoClave.EN_ALQUILER, EstadoClave.DISPONIBLE);
        verify(reservaDAO, never()).apartarClave(eq(bd.conn), anyInt(), anyInt());
    }

    @Test
    @DisplayName("Si otro proceso ya cerró la licencia, no se sanciona dos veces ni se cuenta")
    void licenciaYaCerradaPorOtroProcesoSeIgnora() throws SQLException {
        AlquilerDetalle d = alquiler(4, 13, 58, 6, AHORA.minusDays(4));
        when(alquilerDAO.findParaRevocar(bd.conn, AHORA.minusDays(3))).thenReturn(List.of(d));
        when(alquilerDAO.revocar(bd.conn, 4)).thenReturn(false);

        VencimientoService.Resumen resumen = servicio.procesar(AHORA);

        assertEquals(new VencimientoService.Resumen(0, 0, 0, 0), resumen);
        verify(clienteDAO, never()).setSancionado(eq(bd.conn), anyInt(), anyBoolean());
        verify(claveDAO, never()).cambiarEstado(eq(bd.conn), anyInt(), eq(EstadoClave.EN_ALQUILER), eq(EstadoClave.DISPONIBLE));
    }

    @Test
    @DisplayName("RN-02: la suspensión usa la fecha recibida y su recuento llega al resumen")
    void suspensionMasivaSeRefleja() throws SQLException {
        when(alquilerDAO.suspenderVencidos(bd.conn, AHORA)).thenReturn(3);

        assertEquals(new VencimientoService.Resumen(3, 0, 0, 0), servicio.procesar(AHORA));
    }
}
