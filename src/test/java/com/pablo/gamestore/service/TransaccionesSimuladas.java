package com.pablo.gamestore.service;

import com.pablo.gamestore.persistence.DataAccessException;
import com.pablo.gamestore.persistence.TransactionManager;
import com.pablo.gamestore.persistence.TransactionManager.OperacionSql;
import org.mockito.MockedStatic;

import java.sql.Connection;
import java.sql.SQLException;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

/**
 * Sustituye a TransactionManager durante una prueba unitaria.
 *
 * Los servicios abren las conexiones con métodos estáticos (TransactionManager.lectura /
 * enTransaccion). Con mockStatic se intercepta esa llamada y se ejecuta la operación con
 * una Connection simulada, así la prueba no necesita ninguna base de datos y los DAO
 * (también simulados) reciben siempre la misma conexión.
 *
 * Reproduce el contrato real: una SQLException se convierte en DataAccessException.
 * Hay que cerrarlo al terminar la prueba (try-with-resources o @AfterEach).
 */
final class TransaccionesSimuladas implements AutoCloseable {

    final Connection conn = mock(Connection.class);
    private final MockedStatic<TransactionManager> estatico = mockStatic(TransactionManager.class);

    TransaccionesSimuladas() {
        estatico.when(() -> TransactionManager.lectura(any())).thenAnswer(inv -> ejecutar(inv.getArgument(0)));
        estatico.when(() -> TransactionManager.enTransaccion(any())).thenAnswer(inv -> ejecutar(inv.getArgument(0)));
    }

    private Object ejecutar(OperacionSql<?> operacion) {
        try {
            return operacion.ejecutar(conn);
        } catch (SQLException e) {
            throw new DataAccessException("Error de base de datos: " + e.getMessage(), e);
        }
    }

    @Override
    public void close() {
        estatico.close();
    }
}
