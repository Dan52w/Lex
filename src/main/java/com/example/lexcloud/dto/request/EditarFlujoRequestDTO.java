package com.example.lexcloud.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/**
 * Editar la copia de flujo de la firma (flujos fase 3):
 * {@code PUT /api/flujos/{id}}. Reemplazo completo de etapas,
 * checklist, plazos y transiciones:
 *
 * <ul>
 *   <li>Etapa/item/plazo con {@code id} = se actualiza (debe ser de
 *       este flujo); sin {@code id} = se crea; el que no venga se
 *       elimina. Una etapa con casos parados en ella no se puede
 *       eliminar (409).</li>
 *   <li>{@code clave} de etapa: si no viene en una nueva se genera del
 *       nombre; en una existente, null conserva la actual. Las
 *       transiciones referencian etapas por {@code claveOrigen} /
 *       {@code claveDestino} (así pueden apuntar a etapas nuevas).</li>
 *   <li>{@code transiciones} null = se regenera la cadena lineal
 *       SIGUIENTE entre etapas no terminales en orden; lista vacía =
 *       sin transiciones (solo retroceso libre). Las salidas
 *       anticipadas activas son las transiciones SALIDA_ANTICIPADA
 *       enviadas.</li>
 *   <li>Validaciones: al menos una etapa, una inicial (menor orden, no
 *       terminal ni salida) y una terminal; claves y órdenes únicos;
 *       transiciones coherentes (existen, no reflexivas, sin duplicar,
 *       sin salientes desde una terminal); plazo con cantidad &gt; 0 si
 *       viene, tipo de término y evento válidos.</li>
 *   <li>{@code versionNormativa}/{@code vigenciaDesde}/
 *       {@code vigenciaHasta}/{@code activo} null = sin cambio.</li>
 * </ul>
 */
public record EditarFlujoRequestDTO(
        @NotBlank(message = "El nombre del flujo es obligatorio")
        @Size(max = 200, message = "El nombre no debe superar los 200 caracteres")
        String nombre,
        @Size(max = 200, message = "La versión normativa no debe superar los 200 caracteres")
        String versionNormativa,
        LocalDate vigenciaDesde,
        LocalDate vigenciaHasta,
        Boolean activo,
        @Size(max = 60, message = "Un flujo no puede tener más de 60 etapas")
        List<@Valid EtapaDTO> etapas,
        @Size(max = 300, message = "Demasiadas transiciones en una sola petición")
        List<@Valid TransicionDTO> transiciones
) {
    public record EtapaDTO(
            Integer id,
            @Size(max = 80, message = "La clave no debe superar los 80 caracteres")
            String clave,
            @NotBlank(message = "El nombre de la etapa es obligatorio")
            @Size(max = 200, message = "El nombre de la etapa no debe superar los 200 caracteres")
            String nombre,
            Integer orden,
            Boolean esTerminal,
            Boolean esSalidaAnticipada,
            @Size(max = 2000, message = "La descripción es demasiado larga")
            String descripcion,
            @Size(max = 100, message = "Demasiados ítems de checklist en una etapa")
            List<@Valid ChecklistDTO> checklist,
            @Size(max = 50, message = "Demasiados plazos en una etapa")
            List<@Valid PlazoDTO> plazos
    ) {}

    public record ChecklistDTO(
            Integer id,
            @NotBlank(message = "El texto del ítem es obligatorio")
            @Size(max = 500, message = "El texto del ítem no debe superar los 500 caracteres")
            String texto,
            String tipo,
            Boolean sugerido,
            Integer orden
    ) {}

    public record PlazoDTO(
            Integer id,
            @NotBlank(message = "El nombre del plazo es obligatorio")
            @Size(max = 200, message = "El nombre del plazo no debe superar los 200 caracteres")
            String nombre,
            Integer cantidad,
            String tipoTermino,
            String evento,
            Boolean esCaducidad,
            @Size(max = 2000, message = "La descripción es demasiado larga")
            String descripcion
    ) {}

    public record TransicionDTO(
            @NotBlank(message = "Debe indicar la clave de la etapa origen")
            String claveOrigen,
            @NotBlank(message = "Debe indicar la clave de la etapa destino")
            String claveDestino,
            String tipo
    ) {}
}
