package com.example.lexcloud.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ChecklistCasoRequestDTO(
        @NotNull(message = "Debe indicar si el ítem está hecho")
        Boolean hecho,
        @Size(max = 500, message = "La nota no puede superar los 500 caracteres")
        String nota
) {}
