package com.pablo.gamestore.dao.jdbc;

import com.pablo.gamestore.model.Videojuego;
import com.pablo.gamestore.persistence.DatabaseConnection;
import com.pablo.gamestore.persistence.TransactionManager;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Prueba de integración del buscador por filtros (CL-04, plan B de la IA):
 * VideojuegoDAOImpl + SQL real contra H2 en memoria (nunca la BBDD real).
 *
 * Aquí NO se usan mocks: lo que se quiere comprobar es precisamente la consulta SQL
 * (LIKE, filtros combinados y stock calculado), y eso solo se prueba ejecutándola.
 */
class BusquedaCatalogoIntegracionTest {

    private static final VideojuegoDAOImpl DAO = new VideojuegoDAOImpl();
    private static final String SUFIJO = " " + System.nanoTime();
    private static int idPorcentaje;
    private static int idGuionBajo;

    @BeforeAll
    static void crearJuegos() {
        DatabaseConnection.inicializar();
        TransactionManager.enTransaccion(conn -> {
            Videojuego porcentaje = new Videojuego(0, "Completo al 100%" + SUFIJO, "Puzle", 3, "Rompecabezas",
                    new BigDecimal("4.99"), new BigDecimal("1.00"), true);
            Videojuego guion = new Videojuego(0, "mod_kit" + SUFIJO, "Herramienta", 3, "Editor de mapas",
                    new BigDecimal("2.99"), new BigDecimal("1.00"), true);
            idPorcentaje = DAO.insert(conn, porcentaje);
            idGuionBajo = DAO.insert(conn, guion);
            return null;
        });
    }

    private static List<Videojuego> buscar(String texto, String genero, String min, String max) {
        return TransactionManager.lectura(conn -> DAO.buscar(conn, texto, genero,
                min == null ? null : new BigDecimal(min), max == null ? null : new BigDecimal(max)));
    }

    private static List<Integer> ids(List<Videojuego> juegos) {
        return juegos.stream().map(Videojuego::getId).toList();
    }

    @Test
    @DisplayName("Búsqueda por texto sin distinguir mayúsculas, con el stock calculado en la misma consulta")
    void buscaPorTituloSinDistinguirMayusculas() {
        List<Videojuego> r = buscar("WITCHER", null, null, null);
        assertEquals(1, r.size());
        assertEquals("The Witcher 3: Wild Hunt", r.get(0).getTitulo());
        assertTrue(r.get(0).getClavesDisponibles() >= 0);
    }

    @Test
    @DisplayName("Filtros combinados: género y rango de precio (límites incluidos)")
    void filtrosCombinadosConLimitesIncluidos() {
        List<Videojuego> r = buscar(null, "RPG", "29.99", "29.99");
        assertEquals(List.of("The Witcher 3: Wild Hunt"), r.stream().map(Videojuego::getTitulo).toList());
    }

    @Test
    @DisplayName("Sin resultados: lista vacía, no null ni excepción")
    void sinResultadosDevuelveListaVacia() {
        assertTrue(buscar("zzz-no-existe-zzz", null, null, null).isEmpty());
    }

    @Test
    @DisplayName("Un '%' escrito por el usuario se busca literalmente, no como comodín")
    void elPorcentajeSeBuscaLiteralmente() {
        assertEquals(List.of(idPorcentaje), ids(buscar("%", null, null, null)));
        assertEquals(List.of(idPorcentaje), ids(buscar("100%", null, null, null)));
    }

    @Test
    @DisplayName("Un '_' escrito por el usuario se busca literalmente, no como comodín")
    void elGuionBajoSeBuscaLiteralmente() {
        assertEquals(List.of(idGuionBajo), ids(buscar("_", null, null, null)));
    }
}
