package com.pablo.gamestore.persistence;

import com.pablo.gamestore.security.PasswordUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.stream.Collectors;

/**
 * Crea las tablas y los datos de prueba la primera vez que se arranca con una BBDD vacía.
 *
 * - schema.sql: DDL con claves foráneas, UNIQUE y CHECK.
 * - data.sql: catálogo y claves de ejemplo.
 * - Usuarios: se insertan desde Java para generar el hash BCrypt en el momento
 *   (así nunca hay contraseñas en texto claro ni hashes copiados a mano en el SQL).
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
                insertarUsuariosDePrueba(conn);
                conn.commit();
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

    /**
     * Cuentas de prueba (modo depuración). Las contraseñas se guardan con hash BCrypt.
     *  - admin / admin            → Administrador
     *  - pablo / pablo123         → Cliente con 120 puntos (puede probar el canje RN-05)
     *  - jugador1 / password      → Cliente estándar
     *  - cliente_moroso / password → Cliente sancionado (RN-03)
     */
    private static void insertarUsuariosDePrueba(Connection conn) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO usuarios_sistema (username, password_hash, rol) VALUES (?, ?, 'ADMIN')")) {
            ps.setString(1, "admin");
            ps.setString(2, PasswordUtil.hash("admin"));
            ps.executeUpdate();
        }

        Object[][] clientes = {
                {"pablo", "pablo123", "pablo@ejemplo.com", "600123456", 120, false},
                {"jugador1", "password", "jugador1@ejemplo.com", "611222333", 45, false},
                {"cliente_moroso", "password", "moroso@ejemplo.com", "699000111", 0, true}
        };
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO clientes (username, password_hash, email, telefono, puntos_fidelidad, sancionado) VALUES (?, ?, ?, ?, ?, ?)")) {
            for (Object[] c : clientes) {
                ps.setString(1, (String) c[0]);
                ps.setString(2, PasswordUtil.hash((String) c[1]));
                ps.setString(3, (String) c[2]);
                ps.setString(4, (String) c[3]);
                ps.setInt(5, (Integer) c[4]);
                ps.setBoolean(6, (Boolean) c[5]);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }
}
