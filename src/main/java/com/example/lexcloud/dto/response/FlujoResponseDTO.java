package com.example.lexcloud.dto.response;

import java.util.List;

/** Flujo aplicable con sus etapas en orden (GET /api/flujos/aplicable). */
public record FlujoResponseDTO(
        Integer id,
        String clave,
        String nombre,
        String versionNormativa,
        List<EtapaDTO> etapas
) {
    public record EtapaDTO(
            Integer id,
            String clave,
            String nombre,
            Integer orden,
            Boolean esTerminal,
            Boolean esSalidaAnticipada
    ) {}
}
