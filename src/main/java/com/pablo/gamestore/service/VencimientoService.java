package com.pablo.gamestore.service;

import com.pablo.gamestore.dao.AlquilerDetalleDAO;
import com.pablo.gamestore.dao.ClaveDigitalDAO;
import com.pablo.gamestore.dao.ClienteDAO;
import com.pablo.gamestore.dao.ReservaDAO;
import com.pablo.gamestore.dao.jdbc.AlquilerDetalleDAOImpl;
import com.pablo.gamestore.dao.jdbc.ClaveDigitalDAOImpl;
import com.pablo.gamestore.dao.jdbc.ClienteDAOImpl;
import com.pablo.gamestore.dao.jdbc.ReservaDAOImpl;
import com.pablo.gamestore.model.AlquilerDetalle;
import com.pablo.gamestore.model.EstadoClave;
import com.pablo.gamestore.model.ReglasNegocio;
import com.pablo.gamestore.persistence.DataAccessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Control automatizado de caducidad (apartado 6.3.1, RF-07, CU-04 FA-02).
 *
 * Se ejecuta sin intervención del usuario: al arrancar la aplicación, periódicamente
 * en segundo plano (App) y cada vez que un cliente abre "Mi Biblioteca".
 *
 *  1. RN-02: los alquileres ACTIVO con la fecha límite pasada pasan a SUSPENDIDO.
 *  2. RN-03: si llevan MÁS de 3 días vencidos, se revoca la licencia, se sanciona
 *     al cliente y se libera la clave.
 *  3. RN-04: la clave liberada se aparta para el primero de la cola de reservas;
 *     si no hay nadie esperando, vuelve a la tienda.
 *  4. Si el alquiler ya había usado su única extensión, al caducar termina sin más:
 *     no hay cortesía (no se puede volver a pagar) ni sanción; la clave se libera igual.
 */
public class VencimientoService extends ServicioBase {

    private static final Logger LOG = LoggerFactory.getLogger(VencimientoService.class);

    /** Resumen de lo que ha hecho una pasada del proceso. */
    public record Resumen(int suspendidos, int revocados, int terminados, int clavesApartadasParaReservas) {
    }

    /**
     * Resultado de cerrar una licencia. Sustituye a un Boolean que podía valer null
     * para indicar "ya estaba cerrada" (SpotBugs NP_BOOLEAN_RETURN_NULL).
     */
    private enum Cierre { YA_CERRADA, DEVUELTA_A_TIENDA, APARTADA_PARA_RESERVA }

    private final AlquilerDetalleDAO alquilerDetalleDAO;
    private final ClaveDigitalDAO claveDigitalDAO;
    private final ClienteDAO clienteDAO;
    private final AsignadorReservas asignadorReservas;

    public VencimientoService() {
        this(new AlquilerDetalleDAOImpl(), new ClaveDigitalDAOImpl(), new ClienteDAOImpl(), new ReservaDAOImpl());
    }

    public VencimientoService(AlquilerDetalleDAO alquilerDetalleDAO, ClaveDigitalDAO claveDigitalDAO,
                              ClienteDAO clienteDAO, ReservaDAO reservaDAO) {
        this.alquilerDetalleDAO = alquilerDetalleDAO;
        this.claveDigitalDAO = claveDigitalDAO;
        this.clienteDAO = clienteDAO;
        this.asignadorReservas = new AsignadorReservas(reservaDAO);
    }

    public Resumen procesar() {
        return procesar(LocalDateTime.now());
    }

    /** Versión con fecha explícita (permite probar las reglas sin esperar días reales). */
    public synchronized Resumen procesar(LocalDateTime ahora) {
        // 1. Suspensión masiva en UNA sentencia UPDATE (antes: una consulta + un UPDATE por alquiler)
        int suspendidos = enTransaccion(conn -> alquilerDetalleDAO.suspenderVencidos(conn, ahora));

        // 2 y 3. Revocación: cada licencia en su propia transacción, para que un fallo en una
        //        no impida procesar las demás ni deje ninguna a medias.
        LocalDateTime limiteCortesia = ahora.minusDays(ReglasNegocio.DIAS_CORTESIA);
        List<AlquilerDetalle> paraRevocar = leer(conn -> alquilerDetalleDAO.findParaRevocar(conn, limiteCortesia));
        int[] contadores = new int[3]; // revocados, terminados, apartadas
        for (AlquilerDetalle d : paraRevocar) {
            liberar(d, true, contadores);
        }

        // 4. Alquileres que ya usaron su extensión y han caducado: terminan sin sanción
        for (AlquilerDetalle d : leer(conn -> alquilerDetalleDAO.findTerminados(conn, ahora))) {
            liberar(d, false, contadores);
        }

        if (suspendidos + contadores[0] + contadores[1] > 0) {
            LOG.info("Vencimientos: {} suspendidos, {} revocados por impago, {} terminados, {} claves apartadas para reservas",
                    suspendidos, contadores[0], contadores[1], contadores[2]);
        }
        return new Resumen(suspendidos, contadores[0], contadores[1], contadores[2]);
    }

    /**
     * Cierra la licencia y libera la clave (para la cola de reservas o para la tienda).
     * Cada licencia va en su propia transacción.
     *
     * @param sancionar true si es por impago (RN-03); false si simplemente terminó tras usar su extensión
     */
    private void liberar(AlquilerDetalle d, boolean sancionar, int[] contadores) {
        try {
            Cierre cierre = enTransaccion(conn -> {
                if (!alquilerDetalleDAO.revocar(conn, d.getId())) {
                    return Cierre.YA_CERRADA; // Otro proceso ya la cerró
                }
                if (sancionar) {
                    clienteDAO.setSancionado(conn, d.getClienteId(), true);
                }
                claveDigitalDAO.cambiarEstado(conn, d.getClaveDigitalId(), EstadoClave.EN_ALQUILER, EstadoClave.DISPONIBLE);
                return asignadorReservas.asignarClaveLibre(conn, d.getVideojuegoId(), d.getClaveDigitalId()).isPresent()
                        ? Cierre.APARTADA_PARA_RESERVA : Cierre.DEVUELTA_A_TIENDA;
            });
            if (cierre == Cierre.YA_CERRADA) {
                return;
            }
            contadores[sancionar ? 0 : 1]++;
            if (cierre == Cierre.APARTADA_PARA_RESERVA) {
                contadores[2]++;
            }
        } catch (DataAccessException e) {
            LOG.error("No se pudo cerrar el alquiler {}", d.getId(), e);
        }
    }
}
