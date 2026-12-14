package com.pablo.gamestore.service.ia;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** SEC-10: la clave de la API nunca se envía por HTTP sin cifrar ni a una URL mal formada. */
class GeminiClientTest {

    @Test
    @DisplayName("Sin clave o con la clave de ejemplo no está configurado y no llama a la red")
    void sinClaveRealNoEstaConfigurado() {
        assertFalse(new GeminiClient("", "https://api.example.com").estaConfigurado());
        assertFalse(new GeminiClient("tu_clave_api_gemini_aqui", "https://api.example.com").estaConfigurado());
        assertTrue(new GeminiClient("", "https://api.example.com").generarJson("x").join().isEmpty());
    }

    @Test
    @DisplayName("Una URL http:// desactiva la IA aunque haya clave")
    void urlSinHttpsNoSeUsa() {
        assertFalse(new GeminiClient("clave-real", "http://api.example.com/x").estaConfigurado());
        assertFalse(new GeminiClient("clave-real", "no es una url").estaConfigurado());
        assertTrue(new GeminiClient("clave-real", "https://generativelanguage.googleapis.com/v1beta/x").estaConfigurado());
    }
}
