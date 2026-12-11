package com.example.lexcloud.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record BaremoRequestDTO(
        @NotNull(message = "El tipo de caso es obligatorio")
        Integer idTipoCaso,
        @Size(max = 255, message = "La descripción no debe superar los 255 caracteres")
        String descripcion,
        LocalDate vigenciaDesde,
        LocalDate vigenciaHasta,
        Boolean activo) {
}
