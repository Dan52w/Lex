package com.example.lexcloud.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Crear/actualizar una plantilla de documento (V13).
 *
 * <p>{@code idFirma} solo lo decide el súper admin (null = plantilla
 * global; con valor = de esa firma). Un administrador de firma siempre
 * crea/edita en SU firma: si manda otra, el servicio responde 403, y
 * si manda null se entiende su propia firma, nunca una global.</p>
 */
public record PlantillaRequestDTO(
        @NotBlank(message = "El nombre de la plantilla es obligatorio")
        @Size(max = 150, message = "El nombre no debe superar los 150 caracteres")
        String nombre,
        @Size(max = 500, message = "La descripción no debe superar los 500 caracteres")
        String descripcion,
        @NotBlank(message = "El contenido de la plantilla es obligatorio")
        @Size(max = 100_000, message = "El contenido es demasiado largo")
        String contenido,
        Integer idFirma,
        Boolean activo) {
}
