package com.pablo.gamestore.service;

import com.pablo.gamestore.dao.ClienteDAO;
import com.pablo.gamestore.dao.PerfilGuardadoDAO;
import com.pablo.gamestore.dao.UsuarioSistemaDAO;
import com.pablo.gamestore.dao.jdbc.ClienteDAOImpl;
import com.pablo.gamestore.dao.jdbc.PerfilGuardadoDAOImpl;
import com.pablo.gamestore.dao.jdbc.UsuarioSistemaDAOImpl;
import com.pablo.gamestore.model.Cliente;
import com.pablo.gamestore.model.UsuarioSistema;
import com.pablo.gamestore.security.PasswordPolicy;
import com.pablo.gamestore.security.PasswordUtil;
import com.pablo.gamestore.security.PerfilGuardado;
import com.pablo.gamestore.security.PerfilesGuardados;
import com.pablo.gamestore.security.Rol;
import com.pablo.gamestore.security.SessionContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.UncheckedIOException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Inicio de sesión, registro y perfiles guardados (CU-01, RF-05, RF-10, RNF-01, CL-03).
 */
public class AuthService extends ServicioBase {

    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9_.-]{3,30}$");
    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern TELEFONO = Pattern.compile("^\\+?[0-9]{9,15}$");
    private static final String CREDENCIALES_INCORRECTAS = "Usuario o contraseña incorrectos.";

    private static final Logger LOG = LoggerFactory.getLogger(AuthService.class);

    private final ClienteDAO clienteDAO;
    private final UsuarioSistemaDAO usuarioSistemaDAO;
    private final PerfilGuardadoDAO perfilGuardadoDAO;
    private final PerfilesGuardados perfilesDelEquipo;

    public AuthService() {
        this(new ClienteDAOImpl(), new UsuarioSistemaDAOImpl());
    }

    public AuthService(ClienteDAO clienteDAO, UsuarioSistemaDAO usuarioSistemaDAO) {
        this(clienteDAO, usuarioSistemaDAO, new PerfilGuardadoDAOImpl(), new PerfilesGuardados());
    }

    public AuthService(ClienteDAO clienteDAO, UsuarioSistemaDAO usuarioSistemaDAO,
                       PerfilGuardadoDAO perfilGuardadoDAO, PerfilesGuardados perfilesDelEquipo) {
        this.clienteDAO = clienteDAO;
        this.usuarioSistemaDAO = usuarioSistemaDAO;
        this.perfilGuardadoDAO = perfilGuardadoDAO;
        this.perfilesDelEquipo = perfilesDelEquipo;
    }

    public OperationResult<Rol> login(String username, String password) {
        return login(username, password, false);
    }

    /**
     * Comprueba las credenciales y abre la sesión con el rol correspondiente.
     * El mensaje de error es el mismo si falla el usuario o la contraseña, y además
     * se tarda lo mismo (SEC-06), para no revelar qué usuarios existen.
     *
     * @param recordar guarda el perfil en este equipo para entrar después con un clic
     */
    public OperationResult<Rol> login(String username, String password, boolean recordar) {
        return ejecutar(() -> {
            if (username == null || username.isBlank() || password == null || password.isEmpty()) {
                return OperationResult.error("Introduce usuario y contraseña.");
            }
            String usuario = username.trim();

            Optional<UsuarioSistema> admin = leer(conn -> usuarioSistemaDAO.findByUsername(conn, usuario))
                    .filter(UsuarioSistema::esAdmin);
            if (admin.isPresent() && PasswordUtil.coincide(password, admin.get().getPasswordHash())) {
                return abrirSesionAdmin(admin.get(), recordar);
            }

            Optional<Cliente> cliente = leer(conn -> clienteDAO.findByUsername(conn, usuario));
            if (cliente.isPresent() && PasswordUtil.coincide(password, cliente.get().getPasswordHash())) {
                return abrirSesionCliente(cliente.get(), recordar);
            }
            if (admin.isEmpty() && cliente.isEmpty()) {
                PasswordUtil.comprobacionFicticia(password); // Mismo coste que un usuario real
            }
            return OperationResult.error(CREDENCIALES_INCORRECTAS);
        });
    }

    // ------------------------------------------------------------------
    // Perfiles guardados en este equipo (SEC-01)
    // ------------------------------------------------------------------

    public List<PerfilGuardado> getPerfilesGuardados() {
        try {
            return perfilesDelEquipo.listar();
        } catch (UncheckedIOException e) {
            LOG.warn("No se pudieron leer los perfiles guardados", e);
            return List.of();
        }
    }

    /**
     * "Continuar como ...": abre la sesión con el token guardado en este equipo.
     * Si el token no existe en la BBDD (perfil olvidado, BBDD nueva, fichero manipulado)
     * se borra del equipo y hay que entrar con la contraseña.
     */
    public OperationResult<Rol> entrarConPerfil(String username) {
        return ejecutar(() -> {
            Optional<String> token = perfilesDelEquipo.token(username);
            if (token.isEmpty()) {
                return OperationResult.error("Ese perfil no está guardado en este equipo.");
            }
            Optional<PerfilGuardado> perfil = leer(conn ->
                    perfilGuardadoDAO.findByTokenHash(conn, PasswordUtil.sha256(token.get())));
            if (perfil.isPresent() && perfil.get().username().equalsIgnoreCase(username)) {
                if (perfil.get().rol() == Rol.ADMIN) {
                    Optional<UsuarioSistema> admin = leer(conn -> usuarioSistemaDAO.findByUsername(conn, username))
                            .filter(UsuarioSistema::esAdmin);
                    if (admin.isPresent()) {
                        return abrirSesionAdmin(admin.get(), false);
                    }
                } else {
                    Optional<Cliente> cliente = leer(conn -> clienteDAO.findByUsername(conn, username));
                    if (cliente.isPresent()) {
                        return abrirSesionCliente(cliente.get(), false);
                    }
                }
            }
            perfilesDelEquipo.olvidar(username);
            return OperationResult.error("El perfil guardado ya no es válido. Inicia sesión con tu contraseña.");
        });
    }

    /** Quita el perfil de este equipo y anula su token en la BBDD. */
    public OperationResult<Void> olvidarPerfil(String username) {
        return ejecutar(() -> {
            Optional<String> token = perfilesDelEquipo.token(username);
            if (token.isPresent()) {
                enTransaccion(conn -> perfilGuardadoDAO.delete(conn, PasswordUtil.sha256(token.get())));
            }
            perfilesDelEquipo.olvidar(username);
            return OperationResult.ok("Perfil de " + username + " olvidado en este equipo.");
        });
    }

    private OperationResult<Rol> abrirSesionAdmin(UsuarioSistema admin, boolean recordar) {
        SessionContext.iniciarAdmin(admin);
        if (recordar) {
            recordarPerfil(admin.getUsername(), Rol.ADMIN);
        }
        return OperationResult.ok("Bienvenido, " + admin.getUsername() + ".", Rol.ADMIN);
    }

    private OperationResult<Rol> abrirSesionCliente(Cliente cliente, boolean recordar) {
        SessionContext.iniciarCliente(cliente);
        if (recordar) {
            recordarPerfil(cliente.getUsername(), Rol.CLIENTE);
        }
        return OperationResult.ok("Bienvenido, " + cliente.getUsername() + ".", Rol.CLIENTE);
    }

    /** Genera un token nuevo (anulando el anterior de ese usuario en este equipo) y lo guarda. */
    private void recordarPerfil(String username, Rol rol) {
        String token = PasswordUtil.generarToken();
        try {
            Optional<String> anterior = perfilesDelEquipo.token(username);
            enTransaccion(conn -> {
                if (anterior.isPresent()) {
                    perfilGuardadoDAO.delete(conn, PasswordUtil.sha256(anterior.get()));
                }
                perfilGuardadoDAO.insert(conn, username, rol, PasswordUtil.sha256(token));
                return null;
            });
            perfilesDelEquipo.guardar(username, rol, token);
        } catch (UncheckedIOException e) {
            // La sesión ya está abierta: no poder recordar el perfil no impide entrar
            LOG.warn("No se pudo guardar el perfil de {} en este equipo", username, e);
        }
    }

    /** Autorregistro de clientes con validación de formato, contraseña fuerte y unicidad (CL-03). */
    public OperationResult<Cliente> registrarCliente(String username, String email, String password, String telefono) {
        return ejecutar(() -> {
            String usuario = username == null ? "" : username.trim();
            String correo = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
            String tel = telefono == null ? "" : telefono.replace(" ", "").trim();

            if (!USERNAME.matcher(usuario).matches()) {
                return OperationResult.error("El usuario debe tener entre 3 y 30 caracteres (letras, números, _ . -).");
            }
            if (correo.length() > 100 || !EMAIL.matcher(correo).matches()) {
                return OperationResult.error("El correo electrónico no tiene un formato válido.");
            }
            if (!tel.isEmpty() && !TELEFONO.matcher(tel).matches()) {
                return OperationResult.error("El teléfono debe tener entre 9 y 15 dígitos (puede empezar por +).");
            }
            List<String> fallos = PasswordPolicy.incumplimientos(password);
            if (!fallos.isEmpty()) {
                return OperationResult.error("La contraseña necesita: " + String.join(", ", fallos) + ".");
            }

            Cliente nuevo = new Cliente(0, usuario, PasswordUtil.hash(password), correo,
                    tel.isEmpty() ? null : tel, 0, false);

            enTransaccion(conn -> {
                // Unicidad comprobada en la aplicación (mensaje claro) y en la BBDD (UNIQUE, por si acaso)
                if (clienteDAO.findByUsername(conn, usuario).isPresent()
                        || usuarioSistemaDAO.findByUsername(conn, usuario).isPresent()) {
                    throw new BusinessException("Ese nombre de usuario ya está registrado.");
                }
                if (clienteDAO.findByEmail(conn, correo).isPresent()) {
                    throw new BusinessException("Ese correo electrónico ya está en uso.");
                }
                return clienteDAO.insert(conn, nuevo);
            });
            SessionContext.iniciarCliente(nuevo);
            return OperationResult.ok("Cuenta creada correctamente.", nuevo);
        });
    }
}
