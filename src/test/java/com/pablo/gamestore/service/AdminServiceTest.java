package com.pablo.gamestore.service;

import com.pablo.gamestore.dao.ClaveDigitalDAO;
import com.pablo.gamestore.dao.ClienteDAO;
import com.pablo.gamestore.dao.ReservaDAO;
import com.pablo.gamestore.dao.TransaccionDAO;
import com.pablo.gamestore.dao.VideojuegoDAO;
import com.pablo.gamestore.model.UsuarioSistema;
import com.pablo.gamestore.model.Videojuego;
import com.pablo.gamestore.security.AccesoDenegadoException;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias de AdminService con los DAO simulados.
 * Cubren el control de rol (RF-10), la carga de lotes "todo o nada" (CU-02, CL-03)
 * y las correcciones del análisis estático (DM_CONVERT_CASE) y de la auditoría (SEC-08).
 */
@ExtendWith(MockitoExtension.class)
class AdminServiceTest {

    @Mock private VideojuegoDAO videojuegoDAO;
    @Mock private ClaveDigitalDAO claveDAO;
    @Mock private ReservaDAO reservaDAO;
    @Mock private ClienteDAO clienteDAO;
    @Mock private TransaccionDAO transaccionDAO;

    private TransaccionesSimuladas bd;
    private AdminService admin;
    private Locale localeOriginal;

    @BeforeEach
    void preparar() {
        bd = new TransaccionesSimuladas();
        admin = new AdminService(videojuegoDAO, claveDAO, reservaDAO, clienteDAO, transaccionDAO);
        SessionContext.iniciarAdmin(new UsuarioSistema("admin", null, "ADMIN"));
        localeOriginal = Locale.getDefault();
    }

    @AfterEach
    void limpiar() {
        bd.close();
        SessionContext.cerrar();
        Locale.setDefault(localeOriginal);
    }

    private static Videojuego juego(String sinopsis) {
        return new Videojuego(0, "Nuevo juego", "RPG", 12, sinopsis, new BigDecimal("9.99"), new BigDecimal("1.99"), true);
    }

    @Test
    @DisplayName("RF-10: un cliente no puede usar funciones de administración y no se toca la BBDD")
    void clienteNoPuedeAdministrar() {
        SessionContext.cerrar();
        assertThrows(AccesoDenegadoException.class, admin::getClientes);
        assertFalse(admin.levantarSancion(3).isSuccess());
        verifyNoInteractions(clienteDAO);
    }

    @Test
    @DisplayName("DM_CONVERT_CASE: con el sistema en turco, los códigos en minúscula con 'i' se siguen aceptando")
    void codigosSeNormalizanIgualConElSistemaEnTurco() throws SQLException {
        // En turco "i".toUpperCase() es "İ" (I con punto): el código no cumplía el patrón [A-Z0-9-]
        Locale.setDefault(Locale.forLanguageTag("tr-TR"));
        when(videojuegoDAO.findById(bd.conn, 1)).thenReturn(Optional.of(juego("x")));
        when(claveDAO.findCodigosExistentes(eq(bd.conn), anyCollection())).thenReturn(Set.of());

        OperationResult<Integer> r = admin.cargarLoteClaves(1, List.of("mini-kit-iiii"));

        assertTrue(r.isSuccess(), r.getMessage());
        verify(claveDAO).insert(bd.conn, 1, "MINI-KIT-IIII");
    }

    @Test
    @DisplayName("CL-03: un solo código no válido anula todo el lote")
    void loteConUnCodigoInvalidoNoGuardaNada() throws SQLException {
        OperationResult<Integer> r = admin.cargarLoteClaves(1, List.of("BUENO-12345", "malo!"));

        assertFalse(r.isSuccess());
        assertTrue(r.getMessage().startsWith("Código no válido"));
        verify(claveDAO, never()).insert(eq(bd.conn), eq(1), org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    @DisplayName("SEC-08: un lote de más de 500 códigos se rechaza sin consultar la BBDD")
    void loteDemasiadoGrande() {
        List<String> codigos = new ArrayList<>();
        for (int i = 0; i <= AdminService.MAX_CODIGOS_POR_LOTE; i++) {
            codigos.add("COD-" + i + "-XXXX");
        }

        OperationResult<Integer> r = admin.cargarLoteClaves(1, codigos);

        assertFalse(r.isSuccess());
        assertEquals("Un lote puede tener como máximo 500 códigos.", r.getMessage());
        verifyNoInteractions(videojuegoDAO, claveDAO);
    }

    @ParameterizedTest(name = "SEC-08: generar {0} códigos se rechaza")
    @ValueSource(ints = {-1, 0, 101, 1_000_000})
    void cantidadDeCodigosFueraDeRango(int cantidad) {
        assertThrows(BusinessException.class, () -> admin.generarCodigosAleatorios("Elden Ring", cantidad));
    }

    @Test
    @DisplayName("Códigos aleatorios: cantidad pedida, sin repetidos y con el prefijo del título")
    void codigosAleatoriosValidos() {
        List<String> codigos = admin.generarCodigosAleatorios("Elden Ring", 100);
        assertEquals(100, codigos.size());
        assertEquals(100, Set.copyOf(codigos).size());
        assertTrue(codigos.stream().allMatch(c -> c.matches("^ER-[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}$")), codigos.get(0));
    }

    @Test
    @DisplayName("SEC-08: la sinopsis tiene un máximo de 2000 caracteres")
    void sinopsisDemasiadoLarga() throws SQLException {
        assertFalse(admin.crearVideojuego(juego("x".repeat(AdminService.MAX_SINOPSIS + 1))).isSuccess());
        verify(videojuegoDAO, never()).insert(eq(bd.conn), org.mockito.ArgumentMatchers.any());
        assertTrue(admin.crearVideojuego(juego("x".repeat(AdminService.MAX_SINOPSIS))).isSuccess(), "2000 justos sí");
    }

    @Test
    @DisplayName("CL-03: título duplicado (sin distinguir mayúsculas) se rechaza")
    void tituloDuplicado() throws SQLException {
        when(videojuegoDAO.existeTitulo(bd.conn, "Nuevo juego", 0)).thenReturn(true);

        OperationResult<Videojuego> r = admin.crearVideojuego(juego("x"));

        assertFalse(r.isSuccess());
        assertEquals("Ya existe un videojuego con el título \"Nuevo juego\".", r.getMessage());
    }
}
