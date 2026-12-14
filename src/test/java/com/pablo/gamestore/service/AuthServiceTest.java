package com.pablo.gamestore.service;

import com.pablo.gamestore.dao.ClienteDAO;
import com.pablo.gamestore.dao.PerfilGuardadoDAO;
import com.pablo.gamestore.dao.UsuarioSistemaDAO;
import com.pablo.gamestore.model.Cliente;
import com.pablo.gamestore.security.PasswordUtil;
import com.pablo.gamestore.security.PerfilGuardado;
import com.pablo.gamestore.security.PerfilesGuardados;
import com.pablo.gamestore.security.Rol;
import com.pablo.gamestore.security.SessionContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.SQLException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias de AuthService (registro e inicio de sesión) con Mockito.
 *
 * Se simulan los dos DAO y la conexión: así se comprueban las reglas de validación
 * y unicidad sin base de datos, y también qué ocurre cuando la BBDD falla, algo que
 * con una base de datos real es difícil de provocar.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String PASSWORD_VALIDA = "Segura#2026";

    @Mock private ClienteDAO clienteDAO;
    @Mock private UsuarioSistemaDAO usuarioSistemaDAO;
    @Mock private PerfilGuardadoDAO perfilDAO;
    @Mock private PerfilesGuardados equipo;

    private TransaccionesSimuladas bd;
    private AuthService auth;

    @BeforeEach
    void preparar() {
        bd = new TransaccionesSimuladas();
        auth = new AuthService(clienteDAO, usuarioSistemaDAO, perfilDAO, equipo);
        SessionContext.cerrar();
    }

    @AfterEach
    void limpiar() {
        bd.close();
        SessionContext.cerrar();
    }

    // ------------------------------------------------------------------
    // Registro
    // ------------------------------------------------------------------

    @Test
    @DisplayName("CP01 · Registro con datos válidos: se guarda el hash (no la contraseña) y se abre la sesión")
    void registroValidoGuardaHashYNormalizaElCorreo() throws SQLException {
        when(clienteDAO.insert(eq(bd.conn), any(Cliente.class))).thenReturn(7);

        OperationResult<Cliente> r = auth.registrarCliente("  ana_g ", " Ana.G@Correo.COM ", PASSWORD_VALIDA, "600 111 222");

        assertTrue(r.isSuccess(), r.getMessage());
        ArgumentCaptor<Cliente> guardado = ArgumentCaptor.forClass(Cliente.class);
        verify(clienteDAO).insert(eq(bd.conn), guardado.capture());
        Cliente c = guardado.getValue();
        assertAll(
                () -> assertEquals("ana_g", c.getUsername(), "Se recortan los espacios"),
                () -> assertEquals("ana.g@correo.com", c.getEmail(), "El correo se guarda en minúsculas"),
                () -> assertEquals("600111222", c.getTelefono(), "Se quitan los espacios del teléfono"),
                () -> assertFalse(c.getPasswordHash().contains(PASSWORD_VALIDA), "Nunca en texto claro"),
                () -> assertTrue(PasswordUtil.coincide(PASSWORD_VALIDA, c.getPasswordHash())),
                () -> assertEquals(0, c.getPuntosFidelidad()),
                () -> assertTrue(SessionContext.esCliente(), "El cliente queda con la sesión iniciada"));
    }

    @ParameterizedTest(name = "CP02 · correo \"{0}\" rechazado")
    @ValueSource(strings = {"sin-arroba.com", "a@b", "a@b.c", "dos@@correo.com", "con espacio@correo.com"})
    void correoConFormatoInvalidoSeRechazaSinTocarLaBaseDeDatos(String correo) {
        OperationResult<Cliente> r = auth.registrarCliente("usuario1", correo, PASSWORD_VALIDA, "");

        assertFalse(r.isSuccess());
        assertEquals("El correo electrónico no tiene un formato válido.", r.getMessage());
        verifyNoInteractions(clienteDAO, usuarioSistemaDAO);
    }

    @ParameterizedTest(name = "CP03 · usuario \"{0}\" rechazado")
    @NullAndEmptySource
    @ValueSource(strings = {"  ", "ab", "con espacio", "usuario_de_treinta_y_un_chars_x"})
    void usuarioVacioOFueraDeLimitesSeRechaza(String usuario) {
        OperationResult<Cliente> r = auth.registrarCliente(usuario, "ok@correo.com", PASSWORD_VALIDA, "");

        assertFalse(r.isSuccess());
        assertTrue(r.getMessage().startsWith("El usuario debe tener entre 3 y 30 caracteres"));
        verifyNoInteractions(clienteDAO);
    }

    @Test
    @DisplayName("CP03 · Límites del nombre de usuario: 3 y 30 caracteres se aceptan")
    void usuarioEnLosLimitesSeAcepta() throws SQLException {
        assertTrue(auth.registrarCliente("abc", "tres@correo.com", PASSWORD_VALIDA, "").isSuccess());
        assertTrue(auth.registrarCliente("a".repeat(30), "treinta@correo.com", PASSWORD_VALIDA, "").isSuccess());
        verify(clienteDAO, org.mockito.Mockito.times(2)).insert(eq(bd.conn), any(Cliente.class));
    }

    @Test
    @DisplayName("CP04 · Correo duplicado: se informa del error y no se inserta nada")
    void correoDuplicadoNoInserta() throws SQLException {
        Cliente existente = new Cliente(1, "otro", "hash", "repetido@correo.com", null, 0, false);
        when(clienteDAO.findByEmail(bd.conn, "repetido@correo.com")).thenReturn(Optional.of(existente));

        OperationResult<Cliente> r = auth.registrarCliente("nuevo", "Repetido@correo.com", PASSWORD_VALIDA, "");

        assertFalse(r.isSuccess());
        assertEquals("Ese correo electrónico ya está en uso.", r.getMessage());
        verify(clienteDAO, never()).insert(any(), any());
        assertFalse(SessionContext.esCliente(), "No se abre sesión si el registro falla");
    }

    @Test
    @DisplayName("CP04b · No se puede registrar un cliente con el nombre de un administrador")
    void nombreDeAdministradorNoSePuedeUsar() throws SQLException {
        when(usuarioSistemaDAO.findByUsername(bd.conn, "admin"))
                .thenReturn(Optional.of(new com.pablo.gamestore.model.UsuarioSistema("admin", "x", "ADMIN")));

        OperationResult<Cliente> r = auth.registrarCliente("admin", "admin@correo.com", PASSWORD_VALIDA, "");

        assertFalse(r.isSuccess());
        assertEquals("Ese nombre de usuario ya está registrado.", r.getMessage());
        verify(clienteDAO, never()).insert(any(), any());
    }

    @Test
    @DisplayName("Si la BBDD falla, el usuario ve un mensaje genérico (sin SQL ni datos internos)")
    void errorDeBaseDeDatosNoExponeDetallesInternos() throws SQLException {
        when(clienteDAO.findByUsername(bd.conn, "pepe"))
                .thenThrow(new SQLException("Table \"CLIENTES\" not found; SQL statement: SELECT * FROM clientes"));

        OperationResult<Cliente> r = auth.registrarCliente("pepe", "pepe@correo.com", PASSWORD_VALIDA, "");

        assertFalse(r.isSuccess());
        assertTrue(r.getMessage().startsWith("No se pudo completar la operación por un error de base de datos"));
        assertFalse(r.getMessage().contains("SQL"), "No se filtra la consulta");
        assertFalse(r.getMessage().contains("CLIENTES"), "No se filtran nombres de tablas");
        assertNull(r.getData());
    }

    // ------------------------------------------------------------------
    // Inicio de sesión
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Usuario inexistente y contraseña incorrecta dan el MISMO mensaje (no se revela qué usuarios existen)")
    void loginNoPermiteEnumerarUsuarios() throws SQLException {
        Cliente pablo = new Cliente(2, "pablo", PasswordUtil.hash(PASSWORD_VALIDA), "p@correo.com", null, 0, false);
        when(clienteDAO.findByUsername(bd.conn, "pablo")).thenReturn(Optional.of(pablo));

        OperationResult<Rol> claveMal = auth.login("pablo", "Incorrecta#1");
        OperationResult<Rol> noExiste = auth.login("fantasma", "Incorrecta#1");

        assertFalse(claveMal.isSuccess());
        assertFalse(noExiste.isSuccess());
        assertEquals(claveMal.getMessage(), noExiste.getMessage());
        assertFalse(SessionContext.esCliente() || SessionContext.esAdmin());
    }

    @Test
    @DisplayName("Login correcto de cliente abre sesión con rol CLIENTE")
    void loginCorrectoDeCliente() throws SQLException {
        Cliente pablo = new Cliente(2, "pablo", PasswordUtil.hash(PASSWORD_VALIDA), "p@correo.com", null, 0, false);
        when(clienteDAO.findByUsername(bd.conn, "pablo")).thenReturn(Optional.of(pablo));

        OperationResult<Rol> r = auth.login(" pablo ", PASSWORD_VALIDA);

        assertTrue(r.isSuccess());
        assertEquals(Rol.CLIENTE, r.getData());
        assertEquals(2, SessionContext.getCliente().getId());
    }

    @ParameterizedTest(name = "Campos vacíos en el login: usuario=\"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void loginConCamposVaciosNoConsultaLaBaseDeDatos(String usuario) {
        OperationResult<Rol> r = auth.login(usuario, "loquesea");

        assertFalse(r.isSuccess());
        assertEquals("Introduce usuario y contraseña.", r.getMessage());
        verifyNoInteractions(clienteDAO, usuarioSistemaDAO);
    }

    @Test
    @DisplayName("Una fila de usuarios_sistema sin rol ADMIN no abre sesión de administrador")
    void usuarioSistemaSinRolAdminNoEntraComoAdmin() throws SQLException {
        String hash = PasswordUtil.hash(PASSWORD_VALIDA);
        when(usuarioSistemaDAO.findByUsername(bd.conn, "soporte"))
                .thenReturn(Optional.of(new com.pablo.gamestore.model.UsuarioSistema("soporte", hash, "SOPORTE")));
        when(clienteDAO.findByUsername(eq(bd.conn), anyString())).thenReturn(Optional.empty());

        assertFalse(auth.login("soporte", PASSWORD_VALIDA).isSuccess());
        assertFalse(SessionContext.esAdmin());
    }

    @Test
    @DisplayName("SEC-07: un fallo inesperado (no de BBDD) también se traduce en un mensaje genérico")
    void errorInesperadoDaMensajeGenerico() throws SQLException {
        when(clienteDAO.findByUsername(bd.conn, "pepe")).thenThrow(new IllegalStateException("detalle interno del pool"));

        OperationResult<Rol> r = auth.login("pepe", PASSWORD_VALIDA);

        assertFalse(r.isSuccess());
        assertEquals("Se produjo un error inesperado. No se ha realizado ningún cargo.", r.getMessage());
    }

    // ------------------------------------------------------------------
    // Perfiles guardados (corrección de SEC-01)
    // ------------------------------------------------------------------

    @Test
    @DisplayName("Recordar perfil: la BBDD recibe el HASH del token y el equipo guarda el token")
    void recordarPerfilGuardaSoloElHashEnLaBaseDeDatos() throws SQLException {
        Cliente pablo = new Cliente(2, "pablo", PasswordUtil.hash(PASSWORD_VALIDA), "p@correo.com", null, 0, false);
        when(clienteDAO.findByUsername(bd.conn, "pablo")).thenReturn(Optional.of(pablo));

        assertTrue(auth.login("pablo", PASSWORD_VALIDA, true).isSuccess());

        ArgumentCaptor<String> token = ArgumentCaptor.forClass(String.class);
        verify(equipo).guardar(eq("pablo"), eq(Rol.CLIENTE), token.capture());
        verify(perfilDAO).insert(bd.conn, "pablo", Rol.CLIENTE, PasswordUtil.sha256(token.getValue()));
        verify(perfilDAO, never()).insert(bd.conn, "pablo", Rol.CLIENTE, token.getValue());
    }

    @Test
    @DisplayName("Sin marcar \"recordar\" no se guarda ningún perfil")
    void sinRecordarNoSeGuardaPerfil() throws SQLException {
        Cliente pablo = new Cliente(2, "pablo", PasswordUtil.hash(PASSWORD_VALIDA), "p@correo.com", null, 0, false);
        when(clienteDAO.findByUsername(bd.conn, "pablo")).thenReturn(Optional.of(pablo));

        assertTrue(auth.login("pablo", PASSWORD_VALIDA).isSuccess());
        verifyNoInteractions(perfilDAO, equipo);
    }

    @Test
    @DisplayName("Continuar como admin: el token del equipo se valida por su hash en la BBDD")
    void entrarConPerfilDeAdmin() throws SQLException {
        when(equipo.token("admin")).thenReturn(Optional.of("tok"));
        when(perfilDAO.findByTokenHash(bd.conn, PasswordUtil.sha256("tok")))
                .thenReturn(Optional.of(new PerfilGuardado("admin", Rol.ADMIN)));
        when(usuarioSistemaDAO.findByUsername(bd.conn, "admin"))
                .thenReturn(Optional.of(new com.pablo.gamestore.model.UsuarioSistema("admin", "h", "ADMIN")));

        OperationResult<Rol> r = auth.entrarConPerfil("admin");

        assertEquals(Rol.ADMIN, r.getData());
        assertTrue(SessionContext.esAdmin());
    }

    @Test
    @DisplayName("Token que no está en la BBDD: no abre sesión y el perfil se borra del equipo")
    void tokenDesconocidoSeOlvida() throws SQLException {
        when(equipo.token("admin")).thenReturn(Optional.of("robado"));
        when(perfilDAO.findByTokenHash(bd.conn, PasswordUtil.sha256("robado"))).thenReturn(Optional.empty());

        OperationResult<Rol> r = auth.entrarConPerfil("admin");

        assertFalse(r.isSuccess());
        assertFalse(SessionContext.esAdmin());
        verify(equipo).olvidar("admin");
    }

    @Test
    @DisplayName("Un token válido de pablo no sirve para entrar como admin aunque se renombre en el fichero")
    void tokenDeOtroUsuarioNoSirve() throws SQLException {
        when(equipo.token("admin")).thenReturn(Optional.of("token-de-pablo"));
        when(perfilDAO.findByTokenHash(bd.conn, PasswordUtil.sha256("token-de-pablo")))
                .thenReturn(Optional.of(new PerfilGuardado("pablo", Rol.CLIENTE)));

        assertFalse(auth.entrarConPerfil("admin").isSuccess());
        assertFalse(SessionContext.esAdmin() || SessionContext.esCliente());
        verifyNoInteractions(usuarioSistemaDAO);
    }
}
