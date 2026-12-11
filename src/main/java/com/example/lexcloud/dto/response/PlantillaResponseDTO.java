package com.example.lexcloud.dto.response;

import java.time.LocalDateTime;

/**
 * Plantilla de documento (V13). {@code idFirma} null = global
 * ({@code esGlobal}); {@code nombreFirma} viene resuelto para mostrar
 * el alcance sin otra llamada.
 */
public record PlantillaResponseDTO(Integer id,
                                   String nombre,
                                   String descripcion,
                                   String contenido,
                                   Integer idFirma,
                                   String nombreFirma,
                                   boolean esGlobal,
                                   Boolean activo,
                                   LocalDateTime creadaEn,
                                   LocalDateTime actualizadaEn) {
}
