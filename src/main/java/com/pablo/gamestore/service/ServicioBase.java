package com.pablo.gamestore.service;

import com.pablo.gamestore.persistence.DataAccessException;
import com.pablo.gamestore.persistence.TransactionManager;
import com.pablo.gamestore.persistence.TransactionManager.OperacionSql;
import com.pablo.gamestore.security.AccesoDenegadoException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.Supplier;

/**
 * Comportamiento común de los servicios: traducir excepciones a OperationResult
 * y acceder a la BBDD a través de TransactionManager.
 *
 * Así cada servicio no repite su propio try/catch/rollback/finally (refactorización).
 */
abstract class ServicioBase {

    private static final Logger LOG = LoggerFactory.getLogger(ServicioBase.class);

    /**
     * Ejecuta una operación de negocio y convierte cualquier excepción en un error legible.
     *  - BusinessException / AccesoDenegadoException: el mensaje es para el usuario.
     *  - DataAccessException: fallo técnico; se registra en el log y se da un mensaje genérico.
     *  - Cualquier otra RuntimeException: igual, con un mensaje genérico.
     */
    protected <T> OperationResult<T> ejecutar(Supplier<OperationResult<T>> operacion) {
        try {
            return operacion.get();
        } catch (BusinessException | AccesoDenegadoException e) {
            return OperationResult.error(e.getMessage());
        } catch (DataAccessException e) {
            LOG.error("Error de base de datos", e);
            return OperationResult.error("No se pudo completar la operación por un error de base de datos. "
                    + "No se ha realizado ningún cargo.");
        } catch (RuntimeException e) {
            // SEC-07: cualquier fallo inesperado se registra en el log, pero el usuario
            // solo ve un mensaje genérico (sin trazas, nombres de tablas ni detalles internos)
            LOG.error("Error inesperado en una operación de negocio", e);
            return OperationResult.error("Se produjo un error inesperado. No se ha realizado ningún cargo.");
        }
    }

    protected <T> T leer(OperacionSql<T> consulta) {
        return TransactionManager.lectura(consulta);
    }

    protected <T> T enTransaccion(OperacionSql<T> operacion) {
        return TransactionManager.enTransaccion(operacion);
    }
}
