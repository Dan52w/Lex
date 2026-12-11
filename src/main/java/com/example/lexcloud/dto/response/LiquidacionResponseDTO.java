package com.example.lexcloud.dto.response;

import java.math.BigDecimal;

/**
 * Liquidación calculada de un caso (Fase 2A-1). El porcentaje del abogado
 * es visible: es el porcentaje del tramo aplicado, junto con el honorario
 * bruto, el tope y si el tope recortó el cobro.
 */
public record LiquidacionResponseDTO(Integer idCaso,
                                     String tituloCaso,
                                     String radicadoInterno,
                                     String tipoCasoNombre,
                                     BigDecimal cuantia,
                                     Integer idBaremo,
                                     Integer idTramo,
                                     BigDecimal tramoDesde,
                                     BigDecimal tramoHasta,
                                     BigDecimal porcentaje,
                                     BigDecimal honorarioBruto,
                                     BigDecimal topeMaximo,
                                     boolean topeAplicado,
                                     BigDecimal honorario) {
}
