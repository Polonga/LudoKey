package com.pablo.gamestore.service;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pablo.gamestore.dto.FichaTecnicaIA;
import com.pablo.gamestore.model.ReglasNegocio;
import com.pablo.gamestore.model.Videojuego;
import com.pablo.gamestore.service.ia.GeminiClient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Funciones asistidas por IA (CU-02, CU-07, RF-03, RF-04).
 *
 * Si la IA no responde en 4 s, no hay clave configurada o la respuesta no es válida,
 * los métodos devuelven Optional.empty(). La aplicación NO se inventa datos:
 * según CL-04, el administrador rellena la ficha a mano y el cliente usa los filtros
 * tradicionales de texto, género y precio.
 */
public class IaService {

    private static final int MAX_SINOPSIS = 600;
    /** Longitud máxima del texto del cliente que se envía a la IA (auditoría SEC-09). */
    static final int MAX_CONSULTA = 200;

    private final GeminiClient gemini;

    public IaService() {
        this(new GeminiClient());
    }

    public IaService(GeminiClient gemini) {
        this.gemini = gemini;
    }

    public boolean estaDisponible() {
        return gemini.estaConfigurado();
    }

    /** RF-03: género principal, PEGI y sinopsis comercial a partir del título. */
    public CompletableFuture<Optional<FichaTecnicaIA>> autocompletarFicha(String titulo) {
        if (titulo == null || titulo.isBlank()) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        String prompt = """
                Eres un catalogador de una tienda de videojuegos en España.
                Videojuego: "%s"
                Devuelve SOLO un objeto JSON con estas claves:
                - "genero": género principal en español (máximo 3 palabras)
                - "pegi": clasificación PEGI oficial (uno de: 3, 7, 12, 16, 18)
                - "sinopsis": descripción comercial en español de máximo 2 frases
                Si no conoces este videojuego con seguridad, devuelve {"desconocido": true}.
                """.formatted(textoSeguroParaPrompt(titulo));
        return gemini.generarJson(prompt).thenApply(json -> json.flatMap(IaService::leerFicha));
    }

    /**
     * RF-04: recomienda títulos del catálogo según una descripción en lenguaje natural.
     * Solo se aceptan ids que existan en el catálogo enviado (la IA no puede inventar juegos).
     */
    public CompletableFuture<Optional<List<Videojuego>>> recomendar(String descripcion, List<Videojuego> catalogo) {
        if (descripcion == null || descripcion.isBlank() || catalogo.isEmpty()) {
            return CompletableFuture.completedFuture(Optional.empty());
        }
        Map<Integer, Videojuego> porId = new LinkedHashMap<>();
        StringBuilder lista = new StringBuilder();
        for (Videojuego v : catalogo) {
            porId.put(v.getId(), v);
            lista.append("- id ").append(v.getId()).append(": ").append(v.getTitulo())
                    .append(" | género: ").append(v.getGenero())
                    .append(" | PEGI ").append(v.getPegi())
                    .append(" | ").append(v.getSinopsis() == null ? "" : v.getSinopsis())
                    .append('\n');
        }
        String prompt = """
                Eres el asistente de una tienda de videojuegos. El cliente busca:
                "%s"
                Catálogo disponible:
                %s
                Devuelve SOLO un array JSON con los ids de los juegos de ESTE catálogo que encajen
                con la petición, ordenados de más a menos afín (máximo 6). Ejemplo: [4, 1].
                Si ninguno encaja, devuelve [].
                """.formatted(textoSeguroParaPrompt(descripcion), lista);

        return gemini.generarJson(prompt).thenApply(json -> json.flatMap(texto -> leerIds(texto, porId)));
    }

    /**
     * Prepara el texto libre del cliente para meterlo en el prompt (SEC-09):
     * sin comillas dobles (no puede cerrar la cita), sin saltos de línea ni caracteres
     * de control (no puede simular instrucciones nuevas) y con una longitud máxima
     * (no puede disparar el consumo de la cuota de la API).
     */
    static String textoSeguroParaPrompt(String texto) {
        String limpio = texto.replace("\"", "'").replaceAll("\\p{Cntrl}", " ").replaceAll("\\s+", " ").trim();
        return limpio.length() > MAX_CONSULTA ? limpio.substring(0, MAX_CONSULTA) : limpio;
    }

    private static Optional<FichaTecnicaIA> leerFicha(String json) {
        try {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            if (o.has("desconocido") || !o.has("genero") || !o.has("pegi") || !o.has("sinopsis")) {
                return Optional.empty();
            }
            String genero = o.get("genero").getAsString().trim();
            String sinopsis = o.get("sinopsis").getAsString().trim();
            int pegi = ajustarAPegiOficial(o.get("pegi").getAsInt());
            if (genero.isEmpty() || genero.length() > 50 || sinopsis.isEmpty()) {
                return Optional.empty();
            }
            if (sinopsis.length() > MAX_SINOPSIS) {
                sinopsis = sinopsis.substring(0, MAX_SINOPSIS);
            }
            return Optional.of(new FichaTecnicaIA(genero, pegi, sinopsis));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    private static Optional<List<Videojuego>> leerIds(String json, Map<Integer, Videojuego> porId) {
        try {
            JsonArray ids = JsonParser.parseString(json).getAsJsonArray();
            List<Videojuego> resultado = new ArrayList<>();
            for (JsonElement e : ids) {
                Videojuego v = porId.get(e.getAsInt());
                if (v != null && !resultado.contains(v)) {
                    resultado.add(v);
                }
            }
            return Optional.of(resultado);
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    /**
     * Ajusta la edad que devuelve la IA a una clasificación PEGI oficial (3, 7, 12, 16, 18).
     *
     * PEGI indica una edad MÍNIMA, así que el ajuste nunca puede rebajarla: se elige la
     * primera clasificación oficial mayor o igual que el valor (17 → 18, 13 → 16, 4 → 7).
     * Por encima de 18 se queda en 18 y por debajo de 3, en 3.
     *
     * Corrección (entrega 3): antes se elegía el valor "más cercano" y, en caso de empate
     * o cercanía, ganaba el inferior: 17 se convertía en PEGI 16.
     */
    static int ajustarAPegiOficial(int valor) {
        for (int p : ReglasNegocio.PEGI_VALIDOS) {
            if (p >= valor) {
                return p;
            }
        }
        return ReglasNegocio.PEGI_VALIDOS.get(ReglasNegocio.PEGI_VALIDOS.size() - 1);
    }
}
