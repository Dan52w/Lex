package com.example.lexcloud.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Estado del flujo de un caso (GET /api/casos/{id}/flujo y respuestas de
 * asignar/cambiar etapa). Sin flujo asignado: {@code asignado=false} y el
 * resto null/vacío (casos anteriores a V16; no se inventa etapa).
 * {@code checklistIncompleto} es solo aviso: nunca bloquea el avance.
 * {@code plazosPendientesSinPrincipal}: hay plazos automáticos
 * calculables sin agendar porque el caso aún no tiene abogado
 * Principal autorizado (p. ej. lo creó el administrador); al
 * autorizar al Principal se crean solos. Nunca silencioso.
 */
public record FlujoCasoResponseDTO(
        boolean asignado,
        FlujoResponseDTO flujo,
        FlujoResponseDTO.EtapaDTO etapaActual,
        List<ChecklistItemDTO> checklist,
        List<TransicionDTO> transiciones,
        List<PropuestaDTO> propuestas,
        boolean checklistIncompleto,
        boolean plazosPendientesSinPrincipal
) {
    public record ChecklistItemDTO(
            Integer idItem,
            String texto,
            String tipo,
            Boolean sugerido,
            boolean hecho,
            String hechoPorNombre,
            LocalDateTime hechoEn,
            String nota
    ) {}

    public record TransicionDTO(
            Integer idEtapaDestino,
            String nombre,
            String tipo
    ) {}

    /**
     * Plazo típico de la etapa actual propuesto como agenda de
     * vencimiento. {@code fechaSugerida} null cuando el evento no se
     * puede fechar (MANUAL o falta la fecha disparadora en el caso):
     * el abogado la fija al confirmar. {@code agendada} = ya existe
     * agenda activa de este plazo en el caso (automática o confirmada;
     * fase 2). {@code descartada} = el abogado desactivó su agenda de
     * flujo y el motor automático no la recrea (tombstone, V18).
     */
    public record PropuestaDTO(
            Integer idPlazo,
            String nombre,
            Integer cantidad,
            String tipoTermino,
            String evento,
            Boolean esCaducidad,
            LocalDateTime fechaSugerida,
            String descripcion,
            Boolean agendada,
            Boolean descartada
    ) {}
}
