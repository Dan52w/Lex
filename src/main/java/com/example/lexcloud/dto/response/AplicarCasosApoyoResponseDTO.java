package com.example.lexcloud.dto.response;

/**
 * Resultado de aplicar una asignación de apoyo a los casos del abogado
 * (V15): cuántos vínculos 'Apoyo' nuevos se crearon y con qué alcance.
 * Idempotente: repetir la llamada devuelve {@code vinculados = 0} si el
 * apoyo ya estaba vinculado a todos esos casos.
 */
public record AplicarCasosApoyoResponseDTO(
        int vinculados,
        String alcance) {
}
