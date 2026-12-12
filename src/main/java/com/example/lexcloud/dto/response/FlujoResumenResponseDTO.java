package com.example.lexcloud.dto.response;

import java.time.LocalDate;

/**
 * Flujo en el listado del editor (flujos fase 3): {@code GET /api/flujos}
 * devuelve globales + copias de la firma. {@code alcance} es GLOBAL o
 * FIRMA; {@code idFirma}/{@code nombreFirma} solo en copias.
 */
public record FlujoResumenResponseDTO(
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
        int cantidadEtapas
) {}
