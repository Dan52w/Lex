package com.example.lexcloud.service;

import com.example.lexcloud.dto.request.CamposRamaRequestDTO;
import com.example.lexcloud.dto.response.CamposRamaResponseDTO;

/**
 * Campos extra por rama de un caso (flujos fase 2, V18): SPOA/delito en
 * penal, cuantía en civil, empleador en laboral... Guardas de caso como
 * el resto: CLIENTE 403, sin vínculo 404 neutro, guardar exige permiso
 * de editar si es apoyo. En plantillas se usan como
 * {@code {{campo.<clave>}}}.
 */
public interface CamposRamaService {

    /** Campos de la rama del caso con su valor actual (null si vacío). */
    CamposRamaResponseDTO obtenerCampos(Integer idCaso);

    /**
     * Guarda los valores enviados (solo esas claves; blanco/null borra).
     * Clave ajena a la rama = 400; valor inválido para el tipo = 400.
     */
    CamposRamaResponseDTO guardarCampos(Integer idCaso, CamposRamaRequestDTO request);
}
