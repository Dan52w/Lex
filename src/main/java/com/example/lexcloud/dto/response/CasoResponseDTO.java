package com.example.lexcloud.dto.response;

import java.time.LocalDate;

public record CasoResponseDTO(
        Integer id,
        String titulo,
        String descripcion,
        String estadoNombre,
        Integer idEstado,
        String subtipoNombre,
        Integer idSubtipo,
        String radicadoInterno,
        String radicadoJudicial,
        LocalDate fecha_Inicio,
        // El front (EditCasoModal) lee idCasoPadre para reenviarlo en el PUT;
        // idFirma/activo son campos propios de la entidad que faltaban.
        // idCliente e idPersonaCreador NO viven en Caso sino en el vínculo
        // 'Principal': los debe enriquecer el servicio (ver informe).
        Integer idFirma,
        Integer idCasoPadre,
        Boolean activo,
        // Fase 2B-1: distrito judicial del caso (V9), null si no tiene.
        String distritoJudicial,
        // Flujos por rama (V16): insignia de etapa en la lista. Null si
        // el caso no tiene flujo asignado (casos anteriores a V16).
        String etapaActualNombre,
        String flujoNombre,
        LocalDate fechaHecho,
        LocalDate fechaNotificacion,
        // Flujos fase 2 (V18): fechas disparadoras AUDIENCIA/EJECUTORIA.
        LocalDate fechaAudiencia,
        LocalDate fechaEjecutoria
) {}