package com.example.lexcloud.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record BaremoResponseDTO(Integer id,
                                Integer idTipoCaso,
                                String tipoCasoNombre,
                                String descripcion,
                                LocalDate vigenciaDesde,
                                LocalDate vigenciaHasta,
                                Boolean activo,
                                List<BaremoTramoResponseDTO> tramos) {
}
