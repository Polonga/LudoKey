package com.pablo.gamestore.service;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pablo.gamestore.dao.VideojuegoDAO;
import com.pablo.gamestore.dao.VideojuegoDAOImpl;
import com.pablo.gamestore.model.Videojuego;
import io.github.cdimascio.dotenv.Dotenv;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.CompletableFuture;

/**
 * Servicio de Inteligencia Artificial para autocompletado de fichas técnicas y búsqueda semántica
 * (CU-02, CU-07, RF-03, RF-04, RNF-05, CL-04).
 * Integra llamada HTTP asíncrona a la API de Google Gemini con timeout de 4 segundos
 * y fallback inteligente local para tolerancia a fallos.
 */
public class IaService {

    public static final int TIMEOUT_SEGUNDOS = 4; // RNF-05 y CL-04

    private final HttpClient httpClient;
    private final Gson gson;
    private final VideojuegoDAO videojuegoDAO;
    private String apiKey;
    private String apiUrl;

    public IaService() {
        this(new VideojuegoDAOImpl());
    }

    public IaService(VideojuegoDAO videojuegoDAO) {
        this.videojuegoDAO = videojuegoDAO;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(TIMEOUT_SEGUNDOS))
                .build();
        this.gson = new Gson();
        loadConfig();
    }

    private void loadConfig() {
        Dotenv dotenv = null;
        try {
            dotenv = Dotenv.configure().ignoreIfMissing().load();
        } catch (Exception ignored) {}

        this.apiKey = getEnv(dotenv, "GEMINI_API_KEY", "");
        this.apiUrl = getEnv(dotenv, "GEMINI_API_URL",
                "https://generativelanguage.googleapis.com/v1beta/models/gemini-1.5-flash:generateContent");
    }

    private String getEnv(Dotenv dotenv, String key, String defaultValue) {
        if (dotenv != null) {
            String val = dotenv.get(key);
            if (val != null && !val.isBlank()) return val;
        }
        String sysVal = System.getenv(key);
        return (sysVal != null && !sysVal.isBlank()) ? sysVal : defaultValue;
    }

    /**
     * Autocompleta la ficha técnica de un videojuego (sinopsis, género, PEGI) a partir del título (CU-02, RF-03).
     * Ejecución asíncrona con timeout estricto de 4s (RNF-05).
     */
    public CompletableFuture<Map<String, Object>> autocompletarFichaAsync(String titulo) {
        if (titulo == null || titulo.trim().isEmpty()) {
            return CompletableFuture.completedFuture(Collections.emptyMap());
        }

        // Si no hay API key real configurada, devolver fallback inmediato sin retardos
        if (apiKey.isBlank() || apiKey.contains("tu_clave_api")) {
            return CompletableFuture.completedFuture(generarFichaFallbackLocal(titulo));
        }

        String prompt = String.format(
                "Para el videojuego \"%s\", responde ÚNICAMENTE con un objeto JSON válido con los campos: " +
                "\"genero\" (género principal), \"pegi\" (número entero entre 3, 7, 12, 16 o 18), " +
                "\"sinopsis\" (descripción comercial atractiva en español de máximo 2 oraciones). Sin formato markdown.",
                titulo.trim()
        );

        String endpoint = apiUrl + "?key=" + apiKey;
        JsonObject payload = buildGeminiPayload(prompt);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(TIMEOUT_SEGUNDOS))
                .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(payload)))
                .build();

        return httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    if (response.statusCode() == 200) {
                        return parseFichaResponse(response.body(), titulo);
                    } else {
                        System.err.println("[IaService] Error en respuesta de Gemini: HTTP " + response.statusCode());
                        return generarFichaFallbackLocal(titulo);
                    }
                })
                .exceptionally(ex -> {
                    // Tolerancia a fallos: timeout de 4 segundos o caída de red (RNF-05, CL-04)
                    if (ex.getCause() instanceof HttpTimeoutException) {
                        System.err.println("[IaService] Timeout de 4 segundos alcanzado en llamada a Gemini.");
                    } else {
                        System.err.println("[IaService] Excepción de red hacia API Gemini: " + ex.getMessage());
                    }
                    return generarFichaFallbackLocal(titulo);
                });
    }

    /**
     * Búsqueda semántica en lenguaje natural (CU-07, RF-04).
     * Recomienda los títulos del catálogo más afines al texto descriptivo del cliente.
     */
    public CompletableFuture<List<Videojuego>> buscarSemanticoAsync(String descripcionUsuario) {
        List<Videojuego> catalogo = videojuegoDAO.findAll(true);
        if (catalogo.isEmpty() || descripcionUsuario == null || descripcionUsuario.trim().isEmpty()) {
            return CompletableFuture.completedFuture(catalogo);
        }

        if (apiKey.isBlank() || apiKey.contains("tu_clave_api")) {
            return CompletableFuture.completedFuture(buscarSemanticoFallbackLocal(descripcionUsuario, catalogo));
        }

        StringBuilder listaTitulos = new StringBuilder();
        for (Videojuego v : catalogo) {
            listaTitulos.append(String.format("- ID %d: %s (Género: %s, Sinopsis: %s)\n",
                    v.getId(), v.getTitulo(), v.getGenero(), v.getSinopsis()));
        }

        String prompt = String.format(
                "A partir de la petición del usuario: \"%s\", selecciona los IDs de los videojuegos más recomendados " +
                "de este catálogo disponible:\n%s\n" +
                "Responde ÚNICAMENTE con una lista JSON de IDs ordenados por afinidad. Ejemplo: [1, 4, 2].",
                descripcionUsuario.trim(), listaTitulos
        );

        String endpoint = apiUrl + "?key=" + apiKey;
        JsonObject payload = buildGeminiPayload(prompt);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(TIMEOUT_SEGUNDOS))
                .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(payload)))
                .build();

        return httpClient.sendAsync(request, HttpResponse.BodyHandlers.ofString())
                .thenApply(response -> {
                    if (response.statusCode() == 200) {
                        return parseRecomendacionesResponse(response.body(), catalogo);
                    } else {
                        return buscarSemanticoFallbackLocal(descripcionUsuario, catalogo);
                    }
                })
                .exceptionally(ex -> {
                    System.err.println("[IaService] Fallback en búsqueda semántica activado: " + ex.getMessage());
                    return buscarSemanticoFallbackLocal(descripcionUsuario, catalogo);
                });
    }

    private JsonObject buildGeminiPayload(String text) {
        JsonObject root = new JsonObject();
        JsonArray contents = new JsonArray();
        JsonObject part = new JsonObject();
        JsonArray partsArray = new JsonArray();
        JsonObject textObj = new JsonObject();
        textObj.addProperty("text", text);
        partsArray.add(textObj);
        part.add("parts", partsArray);
        contents.add(part);
        root.add("contents", contents);
        return root;
    }

    private Map<String, Object> parseFichaResponse(String jsonResponse, String tituloFallback) {
        try {
            JsonObject root = JsonParser.parseString(jsonResponse).getAsJsonObject();
            String rawText = root.getAsJsonArray("candidates")
                    .get(0).getAsJsonObject()
                    .getAsJsonObject("content")
                    .getAsJsonArray("parts")
                    .get(0).getAsJsonObject()
                    .get("text").getAsString();

            // Limpiar etiquetas de markdown si la IA las incluye
            rawText = rawText.replaceAll("```json", "").replaceAll("```", "").trim();
            JsonObject parsed = JsonParser.parseString(rawText).getAsJsonObject();

            Map<String, Object> res = new HashMap<>();
            res.put("genero", parsed.has("genero") ? parsed.get("genero").getAsString() : "Acción");
            res.put("pegi", parsed.has("pegi") ? parsed.get("pegi").getAsInt() : 16);
            res.put("sinopsis", parsed.has("sinopsis") ? parsed.get("sinopsis").getAsString() : "Sinopsis generada.");
            return res;
        } catch (Exception e) {
            System.err.println("[IaService] Error parseando respuesta JSON de IA: " + e.getMessage());
            return generarFichaFallbackLocal(tituloFallback);
        }
    }

    private List<Videojuego> parseRecomendacionesResponse(String jsonResponse, List<Videojuego> catalogo) {
        try {
            JsonObject root = JsonParser.parseString(jsonResponse).getAsJsonObject();
            String rawText = root.getAsJsonArray("candidates")
                    .get(0).getAsJsonObject()
                    .getAsJsonObject("content")
                    .getAsJsonArray("parts")
                    .get(0).getAsJsonObject()
                    .get("text").getAsString();

            rawText = rawText.replaceAll("```json", "").replaceAll("```", "").trim();
            JsonArray ids = JsonParser.parseString(rawText).getAsJsonArray();

            List<Videojuego> recomendados = new ArrayList<>();
            Map<Integer, Videojuego> mapa = new HashMap<>();
            for (Videojuego v : catalogo) mapa.put(v.getId(), v);

            for (int i = 0; i < ids.size(); i++) {
                int id = ids.get(i).getAsInt();
                if (mapa.containsKey(id)) {
                    recomendados.add(mapa.get(id));
                }
            }
            return recomendados.isEmpty() ? catalogo : recomendados;
        } catch (Exception e) {
            return catalogo;
        }
    }

    /**
     * Fallback local para autocompletado en caso de corte de red o timeout (RNF-05).
     */
    private Map<String, Object> generarFichaFallbackLocal(String titulo) {
        Map<String, Object> fallback = new HashMap<>();
        String lower = titulo.toLowerCase();

        if (lower.contains("witcher") || lower.contains("elden") || lower.contains("baldur") || lower.contains("rpg")) {
            fallback.put("genero", "RPG / Rol");
            fallback.put("pegi", 18);
            fallback.put("sinopsis", "Aventura de rol épica donde las decisiones del jugador moldean el destino del mundo.");
        } else if (lower.contains("celeste") || lower.contains("mario") || lower.contains("plataforma")) {
            fallback.put("genero", "Plataformas");
            fallback.put("pegi", 7);
            fallback.put("sinopsis", "Desafiante juego de precisión y saltos con un apartado visual y sonoro memorable.");
        } else if (lower.contains("stardew") || lower.contains("farm") || lower.contains("simula")) {
            fallback.put("genero", "Simulación / Relajante");
            fallback.put("pegi", 3);
            fallback.put("sinopsis", "Construye tu granja, convive con los aldeanos y disfruta de una vida tranquila en el campo.");
        } else {
            fallback.put("genero", "Acción / Aventura");
            fallback.put("pegi", 16);
            fallback.put("sinopsis", "Emocionante experiencia interactiva con desafíos de exploración y combate.");
        }
        return fallback;
    }

    /**
     * Fallback local para búsqueda semántica mediante similitud de palabras clave (RNF-05, CL-04).
     */
    private List<Videojuego> buscarSemanticoFallbackLocal(String prompt, List<Videojuego> catalogo) {
        String[] keywords = prompt.toLowerCase().split("\\s+");
        List<Map.Entry<Videojuego, Integer>> scored = new ArrayList<>();

        for (Videojuego v : catalogo) {
            int score = 0;
            String target = (v.getTitulo() + " " + v.getGenero() + " " + v.getSinopsis()).toLowerCase();
            for (String kw : keywords) {
                if (kw.length() > 2 && target.contains(kw)) {
                    score += 2;
                }
            }
            // Coincidencias temáticas habituales
            if (prompt.contains("relajante") && (target.contains("simulación") || target.contains("granja"))) score += 5;
            if (prompt.contains("difícil") && (target.contains("soulslike") || target.contains("desafiante"))) score += 5;
            if (score > 0) {
                scored.add(new AbstractMap.SimpleEntry<>(v, score));
            }
        }

        scored.sort((a, b) -> Integer.compare(b.getValue(), a.getValue()));
        List<Videojuego> resultado = new ArrayList<>();
        for (Map.Entry<Videojuego, Integer> entry : scored) {
            resultado.add(entry.getKey());
        }
        return resultado.isEmpty() ? catalogo : resultado;
    }
}
