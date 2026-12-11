package com.example.lexcloud.dto.response;

import java.time.LocalDateTime;

public record EnlaceDescargaResponseDTO(String url,
                                        String urlRelativa,
                                        LocalDateTime expiraEn) {
}
