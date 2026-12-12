package com.example.lexcloud.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record CasoRequestDTO(
        // P0-B2: idPersonaCreador e idFirma OPCIONALES. El creador del
        // vínculo 'Principal' es siempre el usuario autenticado (ver
        // CasoServiceImpl.guardar) y la firma se deriva del token; si no
        // hay firma resoluble la creación se rechaza con 400.
        Integer idPersonaCreador,
        @NotNull(message = "El caso debe estar asociado a un cliente")
        Integer idCliente,
        @NotBlank(message = "El caso debe tener un titulo")
        @Size(max = 255, message = "El título no puede superar los 255 caracteres")
        String titulo,
        @NotBlank(message = "El caso debe tener una descripcion")
        String descripcion,
        @Pattern(regexp = "^\\d{23}$", message = "El radicado judicial debe tener exactamente 23 dígitos numéricos")
        String radicadoJudicial,
        @NotNull(message = "Debe haber un estado seleccionado para el caso")
        Integer idEstado,
        @NotNull(message = "Selecciona el tipo de caso")
        Integer idSubtipo,
        @NotNull(message = "El caso debe tener una fecha de inicio")
        LocalDate fecha_Inicio,
        // P0-B2: idFirma OPCIONAL. Si es null, el backend lo deriva del
        // token del usuario autenticado (ver AbogadoServiceImpl.guardar).
        // Sin firma resoluble la creación se rechaza con 400.
        Integer idFirma,
        Integer idCasoPadre, // Opcional
        // Fase 2B-1: distrito judicial del caso (V9). OPCIONAL y
        // actualizable por PUT: null = sin cambio en PUT (en POST, sin
        // distrito); cadena en blanco = se guarda NULL (limpia el
        // distrito). Sin distrito el caso no se puede asignar por
        // distrito (400 en el endpoint de asignación).
        @Size(max = 100, message = "El distrito judicial no puede superar los 100 caracteres")
        String distritoJudicial,
        // Flujos por rama (V16): fechas que disparan caducidad/
        // prescripción. OPCIONALES; en PUT null = sin cambio.
        // fechaNotificacion ya incluye el +2 de notificación electrónica.
        LocalDate fechaHecho,
        LocalDate fechaNotificacion,
        // Flujos fase 2 (V18): fechas disparadoras de plazos AUDIENCIA y
        // EJECUTORIA. OPCIONALES; en PUT null = sin cambio. Registrarlas
        // (aquí o en PUT /api/casos/{id}/flujo/fechas) crea las agendas
        // automáticas de esos plazos si la firma las tiene activas.
        LocalDate fechaAudiencia,
        LocalDate fechaEjecutoria
) {}