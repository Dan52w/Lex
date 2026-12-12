package com.example.lexcloud.dto.request;

import jakarta.validation.constraints.Size;

/**
 * Duplicar un flujo global a la firma (flujos fase 3):
 * {@code POST /api/flujos/{id}/duplicar}. Cuerpo opcional: el
 * administrador copia a su firma; el súper admin indica la firma
 * destino en {@code idFirma} (obligatorio para él) y cualquiera puede
 * renombrar la copia con {@code nombre} (null = mismo nombre).
 */
public record DuplicarFlujoRequestDTO(
        Integer idFirma,
        @Size(max = 200, message = "El nombre no debe superar los 200 caracteres")
        String nombre
) {}
