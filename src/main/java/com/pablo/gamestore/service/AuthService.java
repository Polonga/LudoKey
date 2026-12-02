package com.pablo.gamestore.service;

import com.pablo.gamestore.dao.ClienteDAO;
import com.pablo.gamestore.dao.UsuarioSistemaDAO;
import com.pablo.gamestore.dao.jdbc.ClienteDAOImpl;
import com.pablo.gamestore.dao.jdbc.UsuarioSistemaDAOImpl;
import com.pablo.gamestore.model.Cliente;
import com.pablo.gamestore.model.UsuarioSistema;
import com.pablo.gamestore.security.PasswordPolicy;
import com.pablo.gamestore.security.PasswordUtil;
import com.pablo.gamestore.security.Rol;
import com.pablo.gamestore.security.SessionContext;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Inicio de sesión y registro (CU-01, RF-05, RF-10, RNF-01, CL-03).
 */
public class AuthService extends ServicioBase {

    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9_.-]{3,30}$");
    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern TELEFONO = Pattern.compile("^\\+?[0-9]{9,15}$");
    private static final String CREDENCIALES_INCORRECTAS = "Usuario o contraseña incorrectos.";

    private final ClienteDAO clienteDAO;
    private final UsuarioSistemaDAO usuarioSistemaDAO;

    public AuthService() {
        this(new ClienteDAOImpl(), new UsuarioSistemaDAOImpl());
    }

    public AuthService(ClienteDAO clienteDAO, UsuarioSistemaDAO usuarioSistemaDAO) {
        this.clienteDAO = clienteDAO;
        this.usuarioSistemaDAO = usuarioSistemaDAO;
    }

    /**
     * Comprueba las credenciales y abre la sesión con el rol correspondiente.
     * El mensaje de error es el mismo si falla el usuario o la contraseña,
     * para no revelar qué usuarios existen.
     */
    public OperationResult<Rol> login(String username, String password) {
        return ejecutar(() -> {
            if (username == null || username.isBlank() || password == null || password.isEmpty()) {
                return OperationResult.error("Introduce usuario y contraseña.");
            }
            String usuario = username.trim();

            Optional<UsuarioSistema> admin = leer(conn -> usuarioSistemaDAO.findByUsername(conn, usuario));
            if (admin.isPresent() && admin.get().esAdmin()
                    && PasswordUtil.coincide(password, admin.get().getPasswordHash())) {
                SessionContext.iniciarAdmin(admin.get());
                return OperationResult.ok("Bienvenido, " + admin.get().getUsername() + ".", Rol.ADMIN);
            }

            Optional<Cliente> cliente = leer(conn -> clienteDAO.findByUsername(conn, usuario));
            if (cliente.isPresent() && PasswordUtil.coincide(password, cliente.get().getPasswordHash())) {
                SessionContext.iniciarCliente(cliente.get());
                return OperationResult.ok("Bienvenido, " + cliente.get().getUsername() + ".", Rol.CLIENTE);
            }
            return OperationResult.error(CREDENCIALES_INCORRECTAS);
        });
    }

    /** Autorregistro de clientes con validación de formato, contraseña fuerte y unicidad (CL-03). */
    public OperationResult<Cliente> registrarCliente(String username, String email, String password, String telefono) {
        return ejecutar(() -> {
            String usuario = username == null ? "" : username.trim();
            String correo = email == null ? "" : email.trim().toLowerCase();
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
