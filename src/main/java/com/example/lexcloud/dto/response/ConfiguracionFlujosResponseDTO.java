package com.example.lexcloud.dto.response;

/**
 * Interruptor de plazos automáticos de la firma (flujos fase 2, V18):
 * {@code GET/PUT /api/firmas/mi-firma/configuracion-flujos}.
 */
public record ConfiguracionFlujosResponseDTO(
        Integer idFirma,
        String nombreFirma,
        Boolean crearPlazosAutomaticos
) {}
