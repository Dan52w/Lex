package com.example.lexcloud.dto.request;

import java.time.LocalDate;

/**
 * Fechas disparadoras de plazos del caso (flujos fase 2, V18):
 * {@code PUT /api/casos/{id}/flujo/fechas}. Null = sin cambio (mismo
 * criterio que el PUT del caso; por esta vía no se borra una fecha).
 * {@code fechaNotificacion} ya incluye el +2 de notificación
 * electrónica (Ley 2213/2022). Al registrar una fecha, si la firma
 * tiene los plazos automáticos activos, se crean las agendas de los
 * plazos plantilla de ese evento que aún no existan ni estén
 * descartados.
 */
public record FechasCasoRequestDTO(
        LocalDate fechaHecho,
        LocalDate fechaNotificacion,
        LocalDate fechaAudiencia,
        LocalDate fechaEjecutoria
) {}
