package com.pablo.gamestore.util;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import io.github.cdimascio.dotenv.Dotenv;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.stream.Collectors;

/**
 * Gestor centralizado del pool de conexiones a la base de datos mediante HikariCP.
 * Implementa resiliencia y tolerancia a fallos: intenta conectar a MySQL 8.x
 * y, si no está disponible, conmuta automáticamente a una base de datos embebida (H2 en modo MySQL).
 */
public class DatabaseConnection {

    private static HikariDataSource dataSource;
    private static boolean isH2Fallback = false;

    private DatabaseConnection() {
        // Constructor privado para clase utilitaria
    }

    public static synchronized Connection getConnection() throws SQLException {
        if (dataSource == null || dataSource.isClosed()) {
            initDataSource();
        }
        return dataSource.getConnection();
    }

    private static void initDataSource() {
        Dotenv dotenv = null;
        try {
            dotenv = Dotenv.configure().ignoreIfMissing().load();
        } catch (Exception ignored) {
        }

        String host = getEnv(dotenv, "DB_HOST", "localhost");
        String port = getEnv(dotenv, "DB_PORT", "3306");
        String dbName = getEnv(dotenv, "DB_NAME", "gamestore_db");
        String user = getEnv(dotenv, "DB_USER", "root");
        String pass = getEnv(dotenv, "DB_PASSWORD", "");

        // Probar conexión a MySQL primero
        String mysqlUrl = String.format("jdbc:mysql://%s:%s/%s?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC",
                host, port, dbName);

        try {
            HikariConfig mysqlConfig = new HikariConfig();
            mysqlConfig.setDriverClassName("com.mysql.cj.jdbc.Driver");
            mysqlConfig.setJdbcUrl(mysqlUrl);
            mysqlConfig.setUsername(user);
            mysqlConfig.setPassword(pass);
            mysqlConfig.setMaximumPoolSize(10);
            mysqlConfig.setMinimumIdle(2);
            mysqlConfig.setConnectionTimeout(3000); // 3 segundos timeout para no bloquear
            mysqlConfig.setPoolName("MySQL-Pool");

            HikariDataSource testDs = new HikariDataSource(mysqlConfig);
            try (Connection testConn = testDs.getConnection()) {
                dataSource = testDs;
                isH2Fallback = false;
                System.out.println("[DatabaseConnection] Conectado exitosamente a MySQL (" + mysqlUrl + ")");
                initSchemaIfEmpty();
                return;
            }
        } catch (Exception e) {
            System.err.println("[DatabaseConnection] No se pudo conectar a MySQL (" + e.getMessage() + "). Conmutando a H2 embebido...");
        }

        // Conmutación a H2 embebido (compatibilidad total con sintaxis MySQL)
        try {
            String h2Url = "jdbc:h2:./gamestore_h2;MODE=MySQL;DATABASE_TO_UPPER=FALSE;CASE_INSENSITIVE_IDENTIFIERS=TRUE";
            HikariConfig h2Config = new HikariConfig();
            h2Config.setDriverClassName("org.h2.Driver");
            h2Config.setJdbcUrl(h2Url);
            h2Config.setUsername("sa");
            h2Config.setPassword("");
            h2Config.setMaximumPoolSize(10);
            h2Config.setMinimumIdle(2);
            h2Config.setPoolName("H2-Fallback-Pool");

            dataSource = new HikariDataSource(h2Config);
            isH2Fallback = true;
            System.out.println("[DatabaseConnection] Inicializado almacenamiento embebido H2 (" + h2Url + ")");
            initSchemaIfEmpty();
        } catch (Exception ex) {
            throw new RuntimeException("Error crítico al inicializar la base de datos de respaldo: " + ex.getMessage(), ex);
        }
    }

    private static String getEnv(Dotenv dotenv, String key, String defaultValue) {
        if (dotenv != null) {
            String val = dotenv.get(key);
            if (val != null && !val.isBlank()) return val;
        }
        String sysVal = System.getenv(key);
        return (sysVal != null && !sysVal.isBlank()) ? sysVal : defaultValue;
    }

    /**
     * Verifica si existen tablas y ejecuta el schema y datos semilla si la base está vacía.
     */
    public static void initSchemaIfEmpty() {
        try (Connection conn = dataSource.getConnection();
             Statement stmt = conn.createStatement()) {

            boolean tablesExist = false;
            try (ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM videojuegos")) {
                if (rs.next()) {
                    tablesExist = true;
                }
            } catch (SQLException ignored) {
                // La tabla aún no existe
                tablesExist = false;
            }

            if (!tablesExist) {
                System.out.println("[DatabaseConnection] Base de datos vacía. Ejecutando schema.sql y data.sql...");
                executeSqlScript(conn, "/sql/schema.sql");
                executeSqlScript(conn, "/sql/data.sql");
                System.out.println("[DatabaseConnection] Tablas y datos de prueba creados correctamente.");
            }
        } catch (Exception e) {
            System.err.println("[DatabaseConnection] Advertencia al verificar/ejecutar esquema: " + e.getMessage());
        }
    }

    /**
     * Ejecuta sentencias SQL desde un archivo de recursos.
     */
    public static void executeSqlScript(Connection conn, String resourcePath) {
        try (InputStream is = DatabaseConnection.class.getResourceAsStream(resourcePath)) {
            if (is == null) {
                System.err.println("[DatabaseConnection] Recurso no encontrado: " + resourcePath);
                return;
            }
            String script = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))
                    .lines()
                    .collect(Collectors.joining("\n"));

            String[] statements = script.split(";");
            try (Statement stmt = conn.createStatement()) {
                for (String rawSql : statements) {
                    String sql = rawSql.trim();
                    // Ignorar comentarios y líneas vacías
                    if (!sql.isEmpty() && !sql.startsWith("--")) {
                        try {
                            stmt.execute(sql);
                        } catch (SQLException ex) {
                            // Ignorar errores menores de sintaxis específica
                            System.err.println("[DatabaseConnection] Advertencia ejecutando SQL: " + ex.getMessage());
                        }
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("[DatabaseConnection] Error al procesar script " + resourcePath + ": " + e.getMessage());
        }
    }

    public static boolean isH2Fallback() {
        return isH2Fallback;
    }

    public static synchronized void closePool() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
        }
    }
}
