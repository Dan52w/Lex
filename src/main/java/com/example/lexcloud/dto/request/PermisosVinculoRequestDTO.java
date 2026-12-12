package com.example.lexcloud.dto.request;

import jakarta.validation.constraints.NotNull;

/**
 * Permisos de trabajo de un vínculo con un caso (V15). Los tres son
 * obligatorios: el PUT reemplaza el conjunto completo, sin estados
 * parciales ambiguos.
 */
public record PermisosVinculoRequestDTO(
        @NotNull(message = "Debe indicar si puede editar el caso")
        Boolean puedeEditar,
        @NotNull(message = "Debe indicar si puede trabajar documentos")
        Boolean puedeDocumentos,
        @NotNull(message = "Debe indicar si puede agendar")
        Boolean puedeAgendar) {
}
