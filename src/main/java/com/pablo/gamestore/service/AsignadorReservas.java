package com.pablo.gamestore.service;

import com.pablo.gamestore.dao.ReservaDAO;
import com.pablo.gamestore.model.Reserva;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;

/**
 * RN-04 – Prioridad estricta en la cola de reservas.
 *
 * Cuando aparece una clave libre (alquiler revocado o lote nuevo del administrador),
 * se aparta para el primer cliente de la cola (FIFO). La clave sigue en estado
 * DISPONIBLE, pero deja de contar como stock público: solo ese cliente puede
 * comprarla o alquilarla desde la tienda. Al hacerlo, la reserva pasa a COMPLETADA.
 *
 * Se usa desde AdminService (carga de lotes) y VencimientoService (revocaciones),
 * siempre dentro de la transacción que libera o crea la clave.
 */
public class AsignadorReservas {

    private final ReservaDAO reservaDAO;

    public AsignadorReservas(ReservaDAO reservaDAO) {
        this.reservaDAO = reservaDAO;
    }

    /** Devuelve la reserva que ha recibido la clave, o vacío si no había nadie en cola. */
    public Optional<Reserva> asignarClaveLibre(Connection conn, int videojuegoId, int claveId) throws SQLException {
        Optional<Reserva> primera = reservaDAO.findPrimeraEnEspera(conn, videojuegoId);
        if (primera.isPresent() && reservaDAO.apartarClave(conn, primera.get().getId(), claveId)) {
            primera.get().setClaveDigitalId(claveId);
            return primera;
        }
        return Optional.empty();
    }
}
