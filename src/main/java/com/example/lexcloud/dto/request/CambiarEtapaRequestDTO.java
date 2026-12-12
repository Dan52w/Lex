package com.example.lexcloud.dto.request;

import jakarta.validation.constraints.NotNull;

public record CambiarEtapaRequestDTO(
        @NotNull(message = "Debe indicar la etapa destino")
        Integer idEtapaDestino
) {}
