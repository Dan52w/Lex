package com.example.lexcloud.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Propuestas de plazo confirmadas por el abogado: cada una crea una
 * agenda de vencimiento con la fecha que él dejó (la sugerida o la que
 * ajustó).
 */
public record ConfirmarPropuestasRequestDTO(
        @NotEmpty(message = "Debe confirmar al menos una propuesta")
        @Size(max = 50, message = "No se pueden confirmar más de 50 propuestas por petición")
        @Valid
        List<Item> propuestas
) {
    public record Item(
            @NotNull(message = "Debe indicar el plazo")
            Integer idPlazo,
            @NotNull(message = "Debe indicar la fecha de vencimiento")
            LocalDateTime fechaVencimiento
    ) {}
}
