package com.pablo.gamestore.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * Constantes de las reglas de negocio del apartado 6.6 del documento de diseño.
 * Están todas juntas para que cambiar una regla sea cambiar un único número.
 */
public final class ReglasNegocio {

    /** RN-01: máximo de alquileres temporales activos a la vez por cliente. */
    public static final int MAX_ALQUILERES_SIMULTANEOS = 2;

    /** RN-02: cada semana de alquiler son 7 días naturales exactos. */
    public static final int DIAS_POR_SEMANA = 7;

    /** RN-02: recargo por cada día natural de retraso al reactivar. */
    public static final BigDecimal RECARGO_POR_DIA = new BigDecimal("1.50");

    /** RN-02 / RN-03: días de cortesía tras el vencimiento antes de revocar la licencia. */
    public static final int DIAS_CORTESIA = 3;

    /** RN-05: puntos necesarios para un canje. */
    public static final int PUNTOS_POR_CANJE = 100;

    /** RN-05: descuento directo que se obtiene al canjear. */
    public static final BigDecimal DESCUENTO_POR_CANJE = new BigDecimal("5.00");

    /** Semanas máximas por operación: tanto el alquiler inicial como la extensión (1 o 2 semanas). */
    public static final int MAX_SEMANAS_POR_OPERACION = 2;

    /** Extensiones permitidas por alquiler. La reactivación con recargo también cuenta como extensión. */
    public static final int MAX_RENOVACIONES = 1;

    /** La extensión solo se puede pedir cuando quedan estos días o menos para que caduque. */
    public static final int DIAS_ANTES_PARA_EXTENDER = 3;

    /**
     * Clasificaciones PEGI oficiales admitidas, de menor a mayor.
     * Lista inmutable: antes era un int[] público que cualquier clase podía modificar (SpotBugs MS_MUTABLE_ARRAY).
     */
    public static final List<Integer> PEGI_VALIDOS = List.of(3, 7, 12, 16, 18);

    private ReglasNegocio() {
    }

    public static boolean esPegiValido(int pegi) {
        return PEGI_VALIDOS.contains(pegi);
    }
}
