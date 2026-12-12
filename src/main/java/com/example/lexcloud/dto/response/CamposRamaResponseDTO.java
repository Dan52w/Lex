package com.example.lexcloud.dto.response;

import java.util.List;

/**
 * Campos extra de la rama de un caso (flujos fase 2, V18):
 * {@code GET/PUT /api/casos/{id}/campos-rama}. {@code valor} null = sin
 * diligenciar. {@code opciones} solo viene en campos SELECCION (lista
 * vacía en el resto). En plantillas cada campo se usa como
 * {@code {{campo.<clave>}}}.
 */
public record CamposRamaResponseDTO(
        Integer idCaso,
        Integer idTipoCaso,
        String nombreRama,
        List<CampoDTO> campos
) {
    public record CampoDTO(
            String clave,
            String etiqueta,
            String tipo,
            List<String> opciones,
            Boolean requeridoSugerido,
            String valor
    ) {}
}
