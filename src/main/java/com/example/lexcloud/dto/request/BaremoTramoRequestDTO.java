package com.example.lexcloud.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record BaremoTramoRequestDTO(
        @NotNull(message = "El valor 'desde' es obligatorio")
        @DecimalMin(value = "0", inclusive = true, message = "El valor 'desde' no puede ser negativo")
        BigDecimal desde,
        @DecimalMin(value = "0", inclusive = false, message = "El valor 'hasta' debe ser mayor que cero")
        BigDecimal hasta,
        @NotNull(message = "El porcentaje es obligatorio")
        @DecimalMin(value = "0", inclusive = false, message = "El porcentaje debe ser mayor que cero")
        @DecimalMax(value = "100", inclusive = true, message = "El porcentaje no puede superar 100")
        BigDecimal porcentaje,
        @DecimalMin(value = "0", inclusive = true, message = "El tope máximo no puede ser negativo")
        BigDecimal topeMaximo) {
}
