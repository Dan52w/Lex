package com.example.lexcloud.dto.response;

import java.time.LocalDateTime;

/**
 * Entrada del historial visible de un cliente (V15). {@code persona}
 * es el nombre completo del autor (null si esa persona ya no existe).
 */
public record HistorialClienteResponseDTO(
        Integer id,
        String descripcion,
        String persona,
        LocalDateTime creadoEn
) {
}
