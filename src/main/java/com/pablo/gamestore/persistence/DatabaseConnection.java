package com.pablo.gamestore.persistence;

import com.pablo.gamestore.config.AppConfig;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Pool de conexiones JDBC con HikariCP.
 *
 * Orden de conexión:
 *  1. Si existe DB_URL (lo usan los tests con H2 en memoria) se usa directamente.
 *  2. Si no, se intenta MySQL 8.x con los datos del .env (motor del documento de diseño).
 *  3. Si MySQL no responde en 3 s, se usa H2 embebido en modo MySQL en ./data/
 *     para que la aplicación funcione en cualquier equipo sin instalar nada.
 *
 * Tras abrir el pool se crea el esquema si la base de datos está vacía (SchemaInitializer).
 */
public final class DatabaseConnection {

    private static final Logger LOG = LoggerFactory.getLogger(DatabaseConnection.class);
    private static final String H2_URL_LOCAL =
            "jdbc:h2:./data/gamestore_h2;MODE=MySQL;DATABASE_TO_UPPER=FALSE;CASE_INSENSITIVE_IDENTIFIERS=TRUE";

    private static HikariDataSource dataSource;
    private static String motorActivo = "sin conexión";

    private DatabaseConnection() {
    }

    public static synchronized Connection getConnection() throws SQLException {
        if (dataSource == null || dataSource.isClosed()) {
            inicializar();
        }
        return dataSource.getConnection();
    }

    /** Abre el pool y prepara el esquema. Se llama al arrancar la aplicación. */
    public static synchronized void inicializar() {
        if (dataSource != null && !dataSource.isClosed()) {
            return;
        }
        String urlExplicita = AppConfig.get("DB_URL", null);
        if (urlExplicita != null) {
            dataSource = crearPool(urlExplicita, AppConfig.get("DB_USER", "sa"), AppConfig.get("DB_PASSWORD", ""), "Explicit-Pool");
            motorActivo = urlExplicita.startsWith("jdbc:h2") ? "H2" : "Base de datos configurada";
        } else {
            dataSource = conectarMySql();
            if (dataSource == null) {
                dataSource = crearPool(H2_URL_LOCAL, "sa", "", "H2-Local-Pool");
                motorActivo = "H2 embebido (./data)";
                LOG.warn("MySQL no disponible. Usando H2 embebido en modo MySQL: {}", H2_URL_LOCAL);
            }
        }
        SchemaInitializer.inicializar(dataSource);
    }

    private static HikariDataSource conectarMySql() {
        String url;
        try {
            url = urlMySql(AppConfig.get("DB_HOST", "localhost"), AppConfig.get("DB_PORT", "3306"),
                    AppConfig.get("DB_NAME", "gamestore_db"), AppConfig.get("DB_SSL_MODE", "PREFERRED"),
                    Boolean.parseBoolean(AppConfig.get("DB_ALLOW_PUBLIC_KEY_RETRIEVAL", "false")));
        } catch (IllegalArgumentException e) {
            LOG.warn("Configuración de MySQL no válida: {}", e.getMessage());
            return null;
        }
        try {
            HikariDataSource ds = crearPool(url, AppConfig.get("DB_USER", "root"), AppConfig.get("DB_PASSWORD", ""), "MySQL-Pool");
            motorActivo = "MySQL 8";
            LOG.info("Conectado a MySQL ({})", url);
            return ds;
        } catch (RuntimeException e) {
            LOG.warn("No se pudo conectar a MySQL: {}", e.getMessage());
            return null;
        }
    }

    private static final Pattern HOST = Pattern.compile("^[A-Za-z0-9.-]{1,253}$");
    private static final Pattern NOMBRE_BD = Pattern.compile("^[A-Za-z0-9_]{1,64}$");
    private static final Set<String> MODOS_SSL = Set.of("DISABLED", "PREFERRED", "REQUIRED", "VERIFY_CA", "VERIFY_IDENTITY");

    /**
     * Construye la URL de MySQL validando cada parte (auditoría SEC-03 y SEC-10).
     *  - Antes: useSSL=false y allowPublicKeyRetrieval=true fijos, así que la conexión iba sin cifrar.
     *    Ahora el modo TLS se configura con DB_SSL_MODE (PREFERRED por defecto: cifra si el servidor
     *    lo permite; REQUIRED/VERIFY_IDENTITY para un servidor remoto) y la recuperación de la clave
     *    pública solo se activa si se pide expresamente.
     *  - Host, puerto y nombre se validan para que no se puedan colar parámetros extra en la URL.
     */
    static String urlMySql(String host, String puerto, String nombreBd, String modoSsl, boolean permitirClavePublica) {
        if (!HOST.matcher(host).matches()) {
            throw new IllegalArgumentException("DB_HOST no válido");
        }
        int numeroPuerto;
        try {
            numeroPuerto = Integer.parseInt(puerto);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("DB_PORT no es un número");
        }
        if (numeroPuerto < 1 || numeroPuerto > 65535) {
            throw new IllegalArgumentException("DB_PORT fuera de rango");
        }
        if (!NOMBRE_BD.matcher(nombreBd).matches()) {
            throw new IllegalArgumentException("DB_NAME solo admite letras, números y _");
        }
        String modo = modoSsl.toUpperCase(Locale.ROOT);
        if (!MODOS_SSL.contains(modo)) {
            throw new IllegalArgumentException("DB_SSL_MODE debe ser uno de " + MODOS_SSL);
        }
        return "jdbc:mysql://" + host + ":" + numeroPuerto + "/" + nombreBd
                + "?createDatabaseIfNotExist=true&sslMode=" + modo
                + (permitirClavePublica ? "&allowPublicKeyRetrieval=true" : "")
                + "&serverTimezone=Europe/Madrid";
    }

    private static HikariDataSource crearPool(String url, String usuario, String password, String nombre) {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(url);
        config.setUsername(usuario);
        config.setPassword(password);
        config.setMaximumPoolSize(10);
        config.setMinimumIdle(1);
        config.setConnectionTimeout(3000); // No bloquear el arranque si el servidor no responde
        config.setPoolName(nombre);
        return new HikariDataSource(config);
    }

    /** Texto informativo del motor en uso (se muestra en el panel de administración). */
    public static String getMotorActivo() {
        return motorActivo;
    }

    public static synchronized void cerrarPool() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }
}
