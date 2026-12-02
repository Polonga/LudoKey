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
                """.formatted(titulo.trim().replace("\"", "'"));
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
                """.formatted(descripcion.trim().replace("\"", "'"), lista);

        return gemini.generarJson(prompt).thenApply(json -> json.flatMap(texto -> leerIds(texto, porId)));
    }

    private static Optional<FichaTecnicaIA> leerFicha(String json) {
        try {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            if (o.has("desconocido") || !o.has("genero") || !o.has("pegi") || !o.has("sinopsis")) {
                return Optional.empty();
            }
            String genero = o.get("genero").getAsString().trim();
            String sinopsis = o.get("sinopsis").getAsString().trim();
            int pegi = pegiOficialMasCercano(o.get("pegi").getAsInt());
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

    /** Si la IA devuelve un número que no es PEGI oficial (p. ej. 17) se ajusta al más cercano. */
    static int pegiOficialMasCercano(int valor) {
        int mejor = ReglasNegocio.PEGI_VALIDOS[0];
        for (int p : ReglasNegocio.PEGI_VALIDOS) {
            if (Math.abs(p - valor) < Math.abs(mejor - valor)) {
                mejor = p;
            }
        }
        return mejor;
    }
}
