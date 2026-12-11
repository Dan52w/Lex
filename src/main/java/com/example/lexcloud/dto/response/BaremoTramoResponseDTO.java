package com.example.lexcloud.dto.response;

import java.math.BigDecimal;

public record BaremoTramoResponseDTO(Integer id,
                                     Integer idBaremo,
                                     BigDecimal desde,
                                     BigDecimal hasta,
                                     BigDecimal porcentaje,
                                     BigDecimal topeMaximo) {
}
