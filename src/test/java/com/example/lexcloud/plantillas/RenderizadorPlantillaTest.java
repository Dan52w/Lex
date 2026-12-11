package com.example.lexcloud.plantillas;

import com.example.lexcloud.service.RenderizadorPlantilla;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests unitarios del reemplazo de variables en plantillas (V13).
 *
 * <p>Lógica pura ({@link RenderizadorPlantilla}): no usan Spring, ni
 * base de datos. Se ejecutan en el PC de Daniel con:
 * {@code .\gradlew.bat test --tests "com.example.lexcloud.plantillas.RenderizadorPlantillaTest"}</p>
 */
class RenderizadorPlantillaTest {

    @Test
    void reemplazaVariableConocida() {
        String resultado = RenderizadorPlantilla.renderizar(
                "Cliente: {{cliente.nombre}}",
                Map.of("cliente.nombre", "Mariana Quintero Ríos"));
        assertEquals("Cliente: Mariana Quintero Ríos", resultado);
    }

    @Test
    void toleraEspaciosDentroDeLasLlaves() {
        String resultado = RenderizadorPlantilla.renderizar(
                "Radicado {{ caso.radicadoInterno }}",
                Map.of("caso.radicadoInterno", "0000000010"));
        assertEquals("Radicado 0000000010", resultado);
    }

    @Test
    void variableSinDatoQuedaMarcada() {
        String resultado = RenderizadorPlantilla.renderizar(
                "Teléfono: {{cliente.telefono}}",
                Map.of());
        assertEquals("Teléfono: [sin dato: cliente.telefono]", resultado);
    }

    @Test
    void variableEnBlancoQuedaMarcada() {
        String resultado = RenderizadorPlantilla.renderizar(
                "Ciudad: {{cliente.ciudad}}",
                Map.of("cliente.ciudad", "   "));
        assertEquals("Ciudad: [sin dato: cliente.ciudad]", resultado);
    }

    @Test
    void variableDesconocidaNoRompeYQuedaMarcada() {
        String resultado = RenderizadorPlantilla.renderizar(
                "Dato inventado: {{cliente.planeta}}",
                Map.of("cliente.nombre", "Mariana"));
        assertEquals("Dato inventado: [sin dato: cliente.planeta]", resultado);
    }

    @Test
    void valorSeRecorta() {
        String resultado = RenderizadorPlantilla.renderizar(
                "[{{firma.nombre}}]",
                Map.of("firma.nombre", "  Firma Demo Norte  "));
        assertEquals("[Firma Demo Norte]", resultado);
    }

    @Test
    void textoSinVariablesQuedaIntacto() {
        String texto = "PRIMERA. OBJETO. [Completar: valor acordado.]";
        assertEquals(texto, RenderizadorPlantilla.renderizar(texto, Map.of()));
    }

    @Test
    void contenidoNuloEsVacio() {
        assertEquals("", RenderizadorPlantilla.renderizar(null, Map.of()));
        assertEquals("Hola", RenderizadorPlantilla.renderizar("Hola", null));
    }

    @Test
    void variablesUsadasDetectaLasDelContenido() {
        Set<String> usadas = RenderizadorPlantilla.variablesUsadas(
                "{{cliente.nombre}} y {{caso.titulo}} y {{cliente.nombre}}");
        assertEquals(Set.of("caso.titulo", "cliente.nombre"), usadas);
    }

    @Test
    void catalogoNoEstaVacio() {
        assertTrue(RenderizadorPlantilla.VARIABLES_CATALOGO.contains("cliente.nombre"));
        assertTrue(RenderizadorPlantilla.VARIABLES_CATALOGO.contains("fecha.hoy"));
    }
}
