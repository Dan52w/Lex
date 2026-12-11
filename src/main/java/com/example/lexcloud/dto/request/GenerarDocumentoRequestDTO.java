package com.example.lexcloud.dto.request;

import jakarta.validation.constraints.NotNull;

/** Generar un documento de un caso desde una plantilla (V13). */
public record GenerarDocumentoRequestDTO(
        @NotNull(message = "Debe elegir la plantilla")
        Integer idPlantilla) {
}
