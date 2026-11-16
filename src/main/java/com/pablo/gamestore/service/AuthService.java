package com.pablo.gamestore.service;

import com.pablo.gamestore.dao.ClienteDAO;
import com.pablo.gamestore.dao.ClienteDAOImpl;
import com.pablo.gamestore.dao.UsuarioSistemaDAO;
import com.pablo.gamestore.dao.UsuarioSistemaDAOImpl;
import com.pablo.gamestore.model.Cliente;
import com.pablo.gamestore.model.UsuarioSistema;
import com.pablo.gamestore.util.PasswordUtil;
import com.pablo.gamestore.util.SessionContext;

import java.util.Optional;

/**
 * Servicio de autenticación y gestión de credenciales (CU-01, RF-05, RF-10, RNF-01).
 */
public class AuthService {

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
     * Autentica a un usuario verificando si es Administrador o Cliente.
     */
    public OperationResult<Object> login(String username, String password) {
        if (username == null || username.trim().isEmpty() || password == null || password.trim().isEmpty()) {
            return OperationResult.error("Por favor, introduce usuario y contraseña");
        }

        String userClean = username.trim();

        // 1. Probar credenciales de Administrador
        Optional<UsuarioSistema> adminOpt = usuarioSistemaDAO.findByUsername(userClean);
        if (adminOpt.isPresent()) {
            UsuarioSistema admin = adminOpt.get();
            if (PasswordUtil.checkPassword(password, admin.getPasswordHash())) {
                SessionContext.loginAdmin(admin);
                return OperationResult.ok("Inicio de sesión exitoso como Administrador", admin);
            }
        }

        // 2. Probar credenciales de Cliente
        Optional<Cliente> clienteOpt = clienteDAO.findByUsername(userClean);
        if (clienteOpt.isPresent()) {
            Cliente cliente = clienteOpt.get();
            if (PasswordUtil.checkPassword(password, cliente.getPasswordHash())) {
                SessionContext.loginCliente(cliente);
                return OperationResult.ok("Inicio de sesión exitoso como Cliente", cliente);
            }
        }

        return OperationResult.error("Credenciales incorrectas. Verifica tu usuario y contraseña.");
    }

    /**
     * Registra un nuevo cliente validando unicidad y aplicando hashing BCrypt (CL-03, RNF-01).
     */
    public OperationResult<Cliente> registrarCliente(String username, String email, String password, String telefono) {
        if (username == null || username.trim().length() < 3) {
            return OperationResult.error("El nombre de usuario debe tener al menos 3 caracteres.");
        }
        if (email == null || !email.matches("^[\\w-\\.]+@([\\w-]+\\.)+[\\w-]{2,4}$")) {
            return OperationResult.error("El correo electrónico no tiene un formato válido.");
        }
        if (password == null || password.length() < 6) {
            return OperationResult.error("La contraseña debe tener un mínimo de 6 caracteres.");
        }

        String userClean = username.trim();
        String emailClean = email.trim().toLowerCase();

        // Validar unicidad (CL-03)
        if (clienteDAO.findByUsername(userClean).isPresent() || usuarioSistemaDAO.findByUsername(userClean).isPresent()) {
            return OperationResult.error("El nombre de usuario ya está registrado.");
        }
        if (clienteDAO.findByEmail(emailClean).isPresent()) {
            return OperationResult.error("El correo electrónico ya está en uso.");
        }

        String hash = PasswordUtil.hashPassword(password);
        Cliente nuevo = new Cliente(0, userClean, hash, emailClean, telefono != null ? telefono.trim() : "", 0, false);

        int id = clienteDAO.save(nuevo);
        if (id > 0) {
            nuevo.setId(id);
            SessionContext.loginCliente(nuevo);
            return OperationResult.ok("Registro completado con éxito.", nuevo);
        }

        return OperationResult.error("Error en base de datos al registrar el usuario.");
    }

    public void cerrarSesion() {
        SessionContext.logout();
    }
}
