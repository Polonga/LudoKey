package com.pablo.gamestore.persistence;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** SEC-03 y SEC-10: la URL de MySQL ya no desactiva TLS y no admite parámetros inyectados. */
class DatabaseConnectionTest {

    @Test
    @DisplayName("Por defecto: TLS preferido y sin allowPublicKeyRetrieval")
    void urlPorDefectoSinOpcionesInseguras() {
        String url = DatabaseConnection.urlMySql("localhost", "3306", "gamestore_db", "PREFERRED", false);
        assertTrue(url.startsWith("jdbc:mysql://localhost:3306/gamestore_db?"));
        assertTrue(url.contains("sslMode=PREFERRED"));
        assertFalse(url.contains("useSSL=false"));
        assertFalse(url.contains("allowPublicKeyRetrieval"));
    }

    @Test
    void modoEstrictoParaServidorRemoto() {
        assertTrue(DatabaseConnection.urlMySql("bd.tienda.local", "3306", "gamestore_db", "verify_identity", false)
                .contains("sslMode=VERIFY_IDENTITY"));
    }

    @ParameterizedTest(name = "Rechazado: host={0} puerto={1} bd={2} ssl={3}")
    @CsvSource({
            "localhost, 3306, 'x?autoDeserialize=true', PREFERRED",
            "'evil.com/x?a=b', 3306, gamestore_db, PREFERRED",
            "localhost, 0, gamestore_db, PREFERRED",
            "localhost, 70000, gamestore_db, PREFERRED",
            "localhost, abc, gamestore_db, PREFERRED",
            "localhost, 3306, gamestore_db, INSEGURO"})
    void parametrosManipuladosSeRechazan(String host, String puerto, String bd, String ssl) {
        assertThrows(IllegalArgumentException.class, () -> DatabaseConnection.urlMySql(host, puerto, bd, ssl, false));
    }

    @Test
    void puertoEnLosLimites() {
        assertTrue(DatabaseConnection.urlMySql("h", "1", "b", "DISABLED", false).contains(":1/"));
        assertTrue(DatabaseConnection.urlMySql("h", "65535", "b", "DISABLED", true).contains("allowPublicKeyRetrieval=true"));
    }
}
