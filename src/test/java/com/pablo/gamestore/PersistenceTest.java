package com.pablo.gamestore;

import com.pablo.gamestore.dao.*;
import com.pablo.gamestore.model.*;
import com.pablo.gamestore.util.DatabaseConnection;
import com.pablo.gamestore.util.PasswordUtil;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

public class PersistenceTest {

    @BeforeAll
    static void setUp() throws Exception {
        // Inicializa la conexión y carga el schema + datos semilla
        try (Connection conn = DatabaseConnection.getConnection()) {
            assertNotNull(conn, "La conexión a la base de datos debe ser válida");
        }
    }

    @AfterAll
    static void tearDown() {
        DatabaseConnection.closePool();
    }

    @Test
    void testPasswordHashing() {
        String raw = "secreto123";
        String hash = PasswordUtil.hashPassword(raw);
        assertNotNull(hash);
        assertTrue(PasswordUtil.checkPassword(raw, hash));
        assertFalse(PasswordUtil.checkPassword("erronea", hash));
    }

    @Test
    void testVideojuegoDAO() {
        VideojuegoDAO dao = new VideojuegoDAOImpl();
        List<Videojuego> catalogo = dao.findAll(true);
        assertNotNull(catalogo);
        assertFalse(catalogo.isEmpty(), "El catálogo de videojuegos no debe estar vacío");

        // Comprobar The Witcher 3
        Optional<Videojuego> tw3 = catalogo.stream()
                .filter(v -> v.getTitulo().contains("Witcher"))
                .findFirst();
        assertTrue(tw3.isPresent());
        assertTrue(tw3.get().getClavesDisponibles() > 0, "Debe tener claves disponibles");
    }

    @Test
    void testClienteDAO() {
        ClienteDAO dao = new ClienteDAOImpl();
        Optional<Cliente> pablo = dao.findByUsername("pablo");
        assertTrue(pablo.isPresent(), "El cliente de prueba 'pablo' debe existir");
        assertEquals(120, pablo.get().getPuntosFidelidad(), "Pablo debe tener 120 puntos de fidelidad");
        assertTrue(pablo.get().puedeAlquilar(), "Pablo no debe estar sancionado");

        Optional<Cliente> moroso = dao.findByUsername("cliente_moroso");
        assertTrue(moroso.isPresent());
        assertFalse(moroso.get().puedeAlquilar(), "El cliente moroso no debe poder alquilar");
    }

    @Test
    void testClaveDigitalDAO() {
        ClaveDigitalDAO dao = new ClaveDigitalDAOImpl();
        Optional<ClaveDigital> primera = dao.findPrimeraDisponible(1, null);
        assertTrue(primera.isPresent(), "Debe existir al menos una clave libre para el juego con ID 1");
        assertEquals(EstadoClave.DISPONIBLE, primera.get().getEstado());
    }
}
