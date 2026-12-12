package com.example.lexcloud.dto.response;

import java.time.LocalDate;
import java.util.List;

/**
 * Flujo completo para el editor de la firma (flujos fase 3):
 * {@code GET /api/flujos/{id}}, respuesta de duplicar y de editar.
 * Etapas en orden, cada una con su checklist y sus plazos; transiciones
 * del grafo con claves (las mismas que acepta el PUT).
 */
public record FlujoDetalleResponseDTO(
        Integer id,
        String clave,
        String nombre,
        Integer idTipoCaso,
        String nombreRama,
        Integer idSubtipo,
        String nombreSubtipo,
        String versionNormativa,
        LocalDate vigenciaDesde,
        LocalDate vigenciaHasta,
        String alcance,
        Integer idFirma,
        String nombreFirma,
        Boolean activo,
        List<EtapaDTO> etapas,
        List<TransicionDTO> transiciones
) {
    public record EtapaDTO(
            Integer id,
            String clave,
            String nombre,
            Integer orden,
            Boolean esTerminal,
            Boolean esSalidaAnticipada,
            String descripcion,
            List<ChecklistDTO> checklist,
            List<PlazoDTO> plazos
    ) {}

    public record ChecklistDTO(
            Integer id,
            String texto,
            String tipo,
            Boolean sugerido,
            Integer orden
    ) {}

    public record PlazoDTO(
            Integer id,
            String nombre,
            Integer cantidad,
            String tipoTermino,
            String evento,
            Boolean esCaducidad,
            String descripcion
    ) {}

    public record TransicionDTO(
            Integer id,
            Integer idEtapaOrigen,
            String claveOrigen,
            Integer idEtapaDestino,
            String claveDestino,
            String tipo
    ) {}
}
