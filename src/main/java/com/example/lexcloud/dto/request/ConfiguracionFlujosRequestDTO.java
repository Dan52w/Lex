package com.example.lexcloud.dto.request;

import jakarta.validation.constraints.NotNull;

/**
 * Interruptor de plazos automáticos de la firma (flujos fase 2, V18):
 * {@code PUT /api/firmas/mi-firma/configuracion-flujos}. Solo el
 * administrador de la firma (o el súper admin sobre su firma indicada
 * en {@code idFirma}, que el admin de firma no puede usar para otra).
 */
public record ConfiguracionFlujosRequestDTO(
        @NotNull(message = "Debe indicar si se crean plazos automáticos")
        Boolean crearPlazosAutomaticos,
        Integer idFirma
) {}
