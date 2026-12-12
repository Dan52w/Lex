package com.example.lexcloud.dto.request;

import jakarta.validation.constraints.Size;

import java.util.Map;

/**
 * Guardar campos extra de la rama de un caso (flujos fase 2, V18):
 * {@code PUT /api/casos/{id}/campos-rama} con
 * {@code {"valores": {"radicado_spoa": "11001...", "cuantia": "1500000"}}}.
 * Solo se tocan las claves enviadas; valor null o en blanco borra el
 * valor guardado. Clave que no sea de la rama del caso = 400. El
 * servicio valida según el tipo (NUMERO, FECHA ISO, SELECCION dentro de
 * las opciones); {@code requeridoSugerido} nunca bloquea.
 */
public record CamposRamaRequestDTO(
        @Size(max = 100, message = "Demasiados campos en una sola petición")
        Map<String, String> valores
) {}
