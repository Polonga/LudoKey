package com.pablo.gamestore.persistence;

import com.pablo.gamestore.config.AppConfig;
import com.pablo.gamestore.security.PasswordPolicy;
import com.pablo.gamestore.security.PasswordUtil;
import com.pablo.gamestore.security.PerfilesGuardados;
import com.pablo.gamestore.security.Rol;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Crea las tablas y los datos de prueba la primera vez que se arranca con una BBDD vacía.
 *
 * - schema.sql: DDL con claves foráneas, UNIQUE y CHECK.
 * - data.sql: catálogo y claves de ejemplo.
 * - Usuarios: se insertan desde Java para generar el hash BCrypt en el momento.
 *   Las contraseñas salen del .env o se generan al azar: no hay ninguna escrita en el código (SEC-01).
 *
 * Todo se ejecuta en una única transacción: o se crea la BBDD completa o no se crea nada.
 */
final class SchemaInitializer {

    private static final Logger LOG = LoggerFactory.getLogger(SchemaInitializer.class);

    private SchemaInitializer() {
    }

    static void inicializar(DataSource dataSource) {
        try (Connection conn = dataSource.getConnection()) {
            if (existeTabla(conn, "videojuegos")) {
                migrarEsquemaAntiguo(conn);
                return;
            }
            LOG.info("Base de datos vacía: creando esquema y datos de prueba...");
            conn.setAutoCommit(false);
            try {
                ejecutarScript(conn, "/sql/schema.sql");
                ejecutarScript(conn, "/sql/data.sql");
                List<PerfilInicial> perfiles = insertarCuentasIniciales(conn);
                conn.commit();
                guardarPerfilesEnEsteEquipo(perfiles);
                LOG.info("Esquema y datos de prueba creados.");
            } catch (SQLException | IOException e) {
                conn.rollback();
                throw new DataAccessException("No se pudo crear el esquema de la base de datos: " + e.getMessage(), e);
            } finally {
                conn.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw new DataAccessException("No se pudo inicializar la base de datos: " + e.getMessage(), e);
        }
    }

    private static boolean existeTabla(Connection conn, String tabla) {
        try (Statement st = conn.createStatement()) {
            st.executeQuery("SELECT 1 FROM " + tabla + " WHERE 1 = 0").close();
            return true;
        } catch (SQLException e) {
            return false;
        }
    }

    private static boolean existeColumna(Connection conn, String tabla, String columna) {
        try (Statement st = conn.createStatement()) {
            st.executeQuery("SELECT " + columna + " FROM " + tabla + " WHERE 1 = 0").close();
            return true;
        } catch (SQLException e) {
            return false;
        }
    }

    /**
     * Si la BBDD se creó con la versión anterior del esquema, añade las columnas nuevas
     * (clave vinculada a cada compra y clave apartada en cada reserva).
     */
    private static void migrarEsquemaAntiguo(Connection conn) throws SQLException {
        try (Statement st = conn.createStatement()) {
            if (!existeColumna(conn, "lineas_transaccion", "clave_digital_id")) {
                st.executeUpdate("ALTER TABLE lineas_transaccion ADD COLUMN clave_digital_id INT NULL");
                LOG.info("Migración: añadida lineas_transaccion.clave_digital_id");
            }
            if (!existeColumna(conn, "alquiler_detalles", "renovaciones")) {
                st.executeUpdate("ALTER TABLE alquiler_detalles ADD COLUMN renovaciones INT NOT NULL DEFAULT 0");
                LOG.info("Migración: añadida alquiler_detalles.renovaciones");
            }
            if (!existeColumna(conn, "reservas", "clave_digital_id")) {
                st.executeUpdate("ALTER TABLE reservas ADD COLUMN clave_digital_id INT NULL");
                LOG.info("Migración: añadida reservas.clave_digital_id");
            }
            if (!existeTabla(conn, "perfiles_guardados")) {
                st.executeUpdate("""
                        CREATE TABLE perfiles_guardados (
                            id INT AUTO_INCREMENT PRIMARY KEY,
                            username VARCHAR(50) NOT NULL,
                            rol VARCHAR(20) NOT NULL,
                            token_hash CHAR(64) NOT NULL UNIQUE,
                            creado TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                            CONSTRAINT ck_perfiles_rol CHECK (rol IN ('ADMIN', 'CLIENTE')))""");
                LOG.info("Migración: añadida la tabla perfiles_guardados");
            }
        }
        avisarSiAdminConContrasenaPorDefecto(conn);
    }

    /** Las BBDD creadas con la versión anterior tienen admin/admin: se avisa para que se cambie (SEC-01). */
    private static void avisarSiAdminConContrasenaPorDefecto(Connection conn) {
        try (PreparedStatement ps = conn.prepareStatement("SELECT password_hash FROM usuarios_sistema WHERE username = 'admin'");
             ResultSet rs = ps.executeQuery()) {
            if (rs.next() && PasswordUtil.coincide("admin", rs.getString(1))) {
                LOG.warn("La cuenta 'admin' conserva la contraseña por defecto de versiones anteriores. "
                        + "Borra la carpeta data/ (H2) o cambia la contraseña en la base de datos.");
            }
        } catch (SQLException e) {
            LOG.debug("No se pudo comprobar la contraseña del administrador", e);
        }
    }

    /** Lee un script SQL del classpath, quita los comentarios "--" y ejecuta cada sentencia separada por ';'. */
    private static void ejecutarScript(Connection conn, String recurso) throws IOException, SQLException {
        try (InputStream is = SchemaInitializer.class.getResourceAsStream(recurso)) {
            if (is == null) {
                throw new IOException("No se encuentra el recurso " + recurso);
            }
            String script = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))
                    .lines()
                    .map(linea -> {
                        int comentario = linea.indexOf("--");
                        return comentario >= 0 ? linea.substring(0, comentario) : linea;
                    })
                    .collect(Collectors.joining("\n"));
            try (Statement st = conn.createStatement()) {
                for (String sentencia : script.split(";")) {
                    if (!sentencia.isBlank()) {
                        st.execute(sentencia.trim());
                    }
                }
            }
        }
    }

    /** Cuenta inicial cuyo perfil se guarda en este equipo para entrar con un clic. */
    private record PerfilInicial(String username, Rol rol, String token) {
    }

    /**
     * Cuentas iniciales (auditoría SEC-01). Ya NO hay contraseñas escritas en el código:
     *  - Administrador "admin": contraseña de ADMIN_PASSWORD en el .env; si no hay o no cumple
     *    la política de contraseñas, se genera una aleatoria (no se muestra en ningún sitio).
     *  - Si LUDOKEY_DEMO=true (por defecto): clientes de demostración pablo (120 puntos),
     *    jugador1 y cliente_moroso (sancionado), con DEMO_PASSWORD o una contraseña aleatoria.
     *  - Se guardan los perfiles de admin y pablo en ESTE equipo (botones "Continuar como"),
     *    así se puede entrar sin conocer la contraseña, igual que antes con los botones de prueba.
     */
    private static List<PerfilInicial> insertarCuentasIniciales(Connection conn) throws SQLException {
        List<PerfilInicial> perfiles = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO usuarios_sistema (username, password_hash, rol) VALUES (?, ?, 'ADMIN')")) {
            ps.setString(1, "admin");
            ps.setString(2, PasswordUtil.hash(contrasenaInicial("ADMIN_PASSWORD")));
            ps.executeUpdate();
        }
        perfiles.add(new PerfilInicial("admin", Rol.ADMIN, PasswordUtil.generarToken()));

        if (modoDemo()) {
            String passwordDemo = contrasenaInicial("DEMO_PASSWORD");
            Object[][] clientes = {
                    {"pablo", "pablo@ejemplo.com", "600123456", 120, false},
                    {"jugador1", "jugador1@ejemplo.com", "611222333", 45, false},
                    {"cliente_moroso", "moroso@ejemplo.com", "699000111", 0, true}
            };
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO clientes (username, password_hash, email, telefono, puntos_fidelidad, sancionado) VALUES (?, ?, ?, ?, ?, ?)")) {
                String hash = PasswordUtil.hash(passwordDemo);
                for (Object[] c : clientes) {
                    ps.setString(1, (String) c[0]);
                    ps.setString(2, hash);
                    ps.setString(3, (String) c[1]);
                    ps.setString(4, (String) c[2]);
                    ps.setInt(5, (Integer) c[3]);
                    ps.setBoolean(6, (Boolean) c[4]);
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            perfiles.add(new PerfilInicial("pablo", Rol.CLIENTE, PasswordUtil.generarToken()));
        }

        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO perfiles_guardados (username, rol, token_hash) VALUES (?, ?, ?)")) {
            for (PerfilInicial p : perfiles) {
                ps.setString(1, p.username());
                ps.setString(2, p.rol().name());
                ps.setString(3, PasswordUtil.sha256(p.token()));
                ps.addBatch();
            }
            ps.executeBatch();
        }
        return perfiles;
    }

    /** Solo después del commit: si la BBDD no se crea, no se deja ningún token suelto en el equipo. */
    private static void guardarPerfilesEnEsteEquipo(List<PerfilInicial> perfiles) {
        PerfilesGuardados equipo = new PerfilesGuardados();
        try {
            for (PerfilInicial p : perfiles) {
                equipo.guardar(p.username(), p.rol(), p.token());
            }
        } catch (UncheckedIOException e) {
            LOG.warn("No se pudieron guardar los perfiles de acceso rápido en este equipo", e);
        }
    }

    static boolean modoDemo() {
        return !"false".equalsIgnoreCase(AppConfig.get("LUDOKEY_DEMO", "true"));
    }

    /** Contraseña configurada en el .env si cumple la política; si no, una aleatoria de 20 caracteres. */
    static String contrasenaInicial(String claveConfig) {
        String configurada = AppConfig.get(claveConfig, null);
        if (configurada != null) {
            if (PasswordPolicy.incumplimientos(configurada).isEmpty()) {
                return configurada;
            }
            LOG.warn("{} no cumple la política de contraseñas ({}). Se usa una contraseña aleatoria.",
                    claveConfig, PasswordPolicy.DESCRIPCION);
        }
        return PasswordUtil.generarAleatoria(20);
    }
}
