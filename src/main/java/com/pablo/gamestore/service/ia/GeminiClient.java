package com.pablo.gamestore.service.ia;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pablo.gamestore.config.AppConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Cliente HTTP asíncrono para la API REST de Google Gemini (apartado 6.14).
 *
 * - Asíncrono: la interfaz nunca se bloquea esperando a la IA (RNF-05).
 * - Timeout de 4 segundos en conexión, petición y resultado (RNF-05, CL-04).
 * - La clave se envía en la cabecera x-goog-api-key, no en la URL, para que no
 *   aparezca en logs ni en mensajes de error.
 * - Nunca lanza excepciones: si algo falla devuelve Optional.empty() y quien llama
 *   activa el plan alternativo (edición manual o búsqueda por filtros).
 */
public class GeminiClient {

    public static final int TIMEOUT_SEGUNDOS = 4;
    private static final Logger LOG = LoggerFactory.getLogger(GeminiClient.class);
    private static final String URL_POR_DEFECTO =
            "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent";

    private final HttpClient http;
    private final String apiKey;
    private final String apiUrl;

    public GeminiClient() {
        this(AppConfig.get("GEMINI_API_KEY", ""), AppConfig.get("GEMINI_API_URL", URL_POR_DEFECTO));
    }

    public GeminiClient(String apiKey, String apiUrl) {
        this.apiKey = apiKey == null ? "" : apiKey;
        this.apiUrl = apiUrl;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(TIMEOUT_SEGUNDOS)).build();
    }

    /**
     * Hay una clave real configurada en el .env (la de ejemplo no cuenta) y la URL usa HTTPS.
     * SEC-10: si GEMINI_API_URL fuera http:// la clave viajaría sin cifrar, así que no se envía nada.
     */
    public boolean estaConfigurado() {
        return !apiKey.isBlank() && !apiKey.startsWith("tu_clave") && usaHttps(apiUrl);
    }

    static boolean usaHttps(String url) {
        try {
            return url != null && "https".equalsIgnoreCase(URI.create(url).getScheme());
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * Envía el prompt pidiendo una respuesta en JSON y devuelve el texto JSON generado.
     */
    public CompletableFuture<Optional<String>> generarJson(String prompt) {
        if (!estaConfigurado()) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        HttpRequest peticion;
        try {
            peticion = HttpRequest.newBuilder()
                    .uri(URI.create(apiUrl))
                    .timeout(Duration.ofSeconds(TIMEOUT_SEGUNDOS))
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(cuerpo(prompt).toString()))
                    .build();
        } catch (IllegalArgumentException e) {
            LOG.warn("GEMINI_API_URL no es una URL válida");
            return CompletableFuture.completedFuture(Optional.empty());
        }

        return http.sendAsync(peticion, HttpResponse.BodyHandlers.ofString())
                .orTimeout(TIMEOUT_SEGUNDOS, TimeUnit.SECONDS)
                .thenApply(respuesta -> {
                    if (respuesta.statusCode() != 200) {
                        LOG.warn("Gemini respondió HTTP {}", respuesta.statusCode());
                        return Optional.<String>empty();
                    }
                    return extraerTexto(respuesta.body());
                })
                .exceptionally(error -> {
                    LOG.warn("Sin respuesta de Gemini (timeout o red): {}", error.getClass().getSimpleName());
                    return Optional.empty();
                });
    }

    private static JsonObject cuerpo(String prompt) {
        JsonObject texto = new JsonObject();
        texto.addProperty("text", prompt);
        JsonArray partes = new JsonArray();
        partes.add(texto);
        JsonObject contenido = new JsonObject();
        contenido.add("parts", partes);
        JsonArray contenidos = new JsonArray();
        contenidos.add(contenido);

        JsonObject config = new JsonObject();
        config.addProperty("responseMimeType", "application/json"); // Fuerza respuesta JSON
        config.addProperty("temperature", 0.2);                     // Respuestas estables

        JsonObject cuerpo = new JsonObject();
        cuerpo.add("contents", contenidos);
        cuerpo.add("generationConfig", config);
        return cuerpo;
    }

    private static Optional<String> extraerTexto(String json) {
        try {
            String texto = JsonParser.parseString(json).getAsJsonObject()
                    .getAsJsonArray("candidates").get(0).getAsJsonObject()
                    .getAsJsonObject("content")
                    .getAsJsonArray("parts").get(0).getAsJsonObject()
                    .get("text").getAsString();
            // Por si el modelo envuelve el JSON en un bloque de código markdown
            texto = texto.replace("```json", "").replace("```", "").trim();
            return Optional.of(texto);
        } catch (RuntimeException e) {
            LOG.warn("Respuesta de Gemini con formato inesperado");
            return Optional.empty();
        }
    }
}
