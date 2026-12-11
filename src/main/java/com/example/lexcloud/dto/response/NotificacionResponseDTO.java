package com.example.lexcloud.dto.response;

import java.time.LocalDateTime;

public record NotificacionResponseDTO(Integer id,
                                      String tipo,
                                      String titulo,
                                      String mensaje,
                                      Integer idCaso,
                                      Boolean leida,
                                      LocalDateTime creadaEn) {
}
