package com.example.lexcloud.dto.response;

import java.time.LocalDateTime;

/** Asignación de apoyo (V15), con nombres y rol ya resueltos para el front. */
public record AsignacionApoyoResponseDTO(
        Integer id,
        Integer idPersonaApoyo,
        String nombreApoyo,
        String rolApoyo,
        Integer idAbogado,
        Integer idPersonaAbogado,
        String nombreAbogado,
        Integer idFirma,
        boolean activo,
        LocalDateTime creadoEn,
        LocalDateTime desactivadoEn) {
}
