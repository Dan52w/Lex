package com.example.lexcloud.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Crear/actualizar una plantilla de documento (V13; alcance personal
 * y tipografía en V14).
 *
 * <p>{@code alcance} decide dónde queda la plantilla y el servicio lo
 * valida contra el rol (pedir uno no permitido = 403):
 * {@code GLOBAL} solo súper admin, {@code FIRMA} administrador (la
 * suya; el súper admin indica cuál en {@code idFirma}) y
 * {@code PERSONAL} cualquier personal de firma, siempre propia. Si
 * {@code alcance} viene null se aplica el defecto histórico: admin →
 * su firma, súper admin → global o la firma indicada en
 * {@code idFirma}, abogado/secretaría → personal. Al editar, el
 * alcance no se mueve: mandar otro distinto del actual = 400.</p>
 *
 * <p>{@code fuente} y {@code tamanoFuente} son la tipografía del
 * .docx generado: lista blanca y rango 9-16 validados en el servicio
 * (fuera = 400). Null = Calibri 11 al crear, conservar al editar.</p>
 */
public record PlantillaRequestDTO(
        @NotBlank(message = "El nombre de la plantilla es obligatorio")
        @Size(max = 150, message = "El nombre no debe superar los 150 caracteres")
        String nombre,
        @Size(max = 500, message = "La descripción no debe superar los 500 caracteres")
        String descripcion,
        @NotBlank(message = "El contenido de la plantilla es obligatorio")
        @Size(max = 100_000, message = "El contenido es demasiado largo")
        String contenido,
        Integer idFirma,
        Boolean activo,
        String alcance,
        @Size(max = 60, message = "La fuente no debe superar los 60 caracteres")
        String fuente,
        Integer tamanoFuente) {
}
