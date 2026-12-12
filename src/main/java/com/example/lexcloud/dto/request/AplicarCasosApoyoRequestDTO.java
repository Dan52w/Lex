package com.example.lexcloud.dto.request;

/**
 * Aplicar una asignación de apoyo a los casos del abogado destino (V15).
 *
 * <p>{@code alcance}: {@code TODOS} (casos donde el abogado tiene vínculo
 * AUTORIZADO), {@code ACTIVOS} (esos menos los de estado terminal) o
 * {@code NINGUNO}. Los permisos son opcionales: null = TRUE, como el
 * DEFAULT de {@code vinculo_casos}. Solo aplican a los vínculos nuevos;
 * los ya existentes no se pisan.</p>
 */
public record AplicarCasosApoyoRequestDTO(
        String alcance,
        Boolean puedeEditar,
        Boolean puedeDocumentos,
        Boolean puedeAgendar) {
}
