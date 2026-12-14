package com.pablo.gamestore.ui;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Corrección del hallazgo de SpotBugs RV_ABSOLUTE_VALUE_OF_HASHCODE en la carátula de la tienda. */
class ComponentesTest {

    @Test
    @DisplayName("Con un género cuyo hashCode es Integer.MIN_VALUE el índice sigue siendo válido")
    void generoConHashMinimo() {
        String genero = "polygenelubricants"; // Ejemplo conocido: su hashCode es Integer.MIN_VALUE
        assertEquals(Integer.MIN_VALUE, genero.hashCode());
        assertTrue(Math.abs(genero.hashCode()) % 6 < 0, "Con la fórmula antigua el índice era negativo");

        int indice = Componentes.indicePortada(genero, 6);
        assertTrue(indice >= 0 && indice < 6);
    }

    @ParameterizedTest
    @ValueSource(strings = {"RPG", "rpg", "Plataformas", "", "Acción / RPG"})
    void indiceSiempreEnRangoYEstableSinImportarMayusculas(String genero) {
        int i = Componentes.indicePortada(genero, 6);
        assertTrue(i >= 0 && i < 6);
        assertEquals(i, Componentes.indicePortada(genero.toUpperCase(java.util.Locale.ROOT), 6));
    }

    @Test
    void generoNuloNoFalla() {
        assertEquals(Componentes.indicePortada("", 6), Componentes.indicePortada(null, 6));
    }
}
