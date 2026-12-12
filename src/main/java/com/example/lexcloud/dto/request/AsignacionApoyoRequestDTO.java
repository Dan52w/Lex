package com.example.lexcloud.dto.request;

import jakarta.validation.constraints.NotNull;

/**
 * Crear una asignación de apoyo (V15): la persona de apoyo (SECRETARIA o
 * ABOGADO de la firma) apoya al abogado destino. La firma no viene en el
 * cuerpo: es la del abogado destino, y quien crea debe ser administrador
 * de esa firma (o súper admin); lo verifica el servicio.
 */
public record AsignacionApoyoRequestDTO(
        @NotNull(message = "Debe indicar la persona de apoyo")
        Integer idPersonaApoyo,
        @NotNull(message = "Debe indicar el abogado apoyado")
        Integer idAbogado) {
}
