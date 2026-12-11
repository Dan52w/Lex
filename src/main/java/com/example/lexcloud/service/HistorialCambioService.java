package com.example.lexcloud.service;

import com.example.lexcloud.dto.request.HistorialCambioRequestDTO;
import com.example.lexcloud.dto.response.HistorialCambioResponseDTO;
import com.example.lexcloud.entidades.Caso;

import java.util.List;

public interface HistorialCambioService {
    HistorialCambioResponseDTO guardar(HistorialCambioRequestDTO request);
    List<HistorialCambioResponseDTO> listarPorCaso(Integer idCaso);
    List<HistorialCambioResponseDTO> listarPorCaso(Integer idCaso, int page, int size);

    /**
     * Registra un evento en el historial VISIBLE del caso (11-dic-2026:
     * generación/subida/eliminación de documentos, asignación por
     * distrito), firmado por la persona autenticada y con fecha del
     * servidor. Corre en la transacción del llamador (misma transacción
     * que la operación principal: si el historial falla, la operación se
     * revierte). El llamador ya verificó el acceso al caso con su guarda;
     * este método no vuelve a verificarlo.
     */
    void registrarEnCaso(Caso caso, String descripcion);
}
