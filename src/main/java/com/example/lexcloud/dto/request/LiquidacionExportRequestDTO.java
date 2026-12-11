package com.example.lexcloud.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** Una línea de la exportación de liquidaciones: caso + cuantía a liquidar. */
public record LiquidacionExportRequestDTO(
        @NotNull(message = "El id del caso es obligatorio")
        Integer idCaso,
        @NotNull(message = "La cuantía es obligatoria")
        @DecimalMin(value = "0", inclusive = false, message = "La cuantía debe ser mayor que cero")
        BigDecimal cuantia) {
}
