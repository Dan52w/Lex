package com.example.lexcloud.service;

import com.example.lexcloud.dto.request.DocumentoRequestDTO;
import com.example.lexcloud.dto.response.DocumentoResponseDTO;
import java.util.List;

public interface DocumentoService {

    /** Subida manual: entra al historial visible como «Documento subido». */
    default DocumentoResponseDTO guardar(DocumentoRequestDTO request, String direccionArchivo, long pesoEnBytes) {
        return guardar(request, direccionArchivo, pesoEnBytes,
                "Documento subido: " + (request == null ? "" : request.nombre()));
    }

    /**
     * Registro del documento con la descripción exacta que quedará en el
     * historial visible del caso (misma transacción). La generación desde
     * plantilla pasa la suya («Documento generado desde plantilla: ...»)
     * para no duplicar la entrada de subida. {@code null} = sin entrada.
     */
    DocumentoResponseDTO guardar(DocumentoRequestDTO request, String direccionArchivo, long pesoEnBytes,
                                 String descripcionHistorial);

    List<DocumentoResponseDTO> listarPorCaso(Integer idCaso);
    List<DocumentoResponseDTO> listarPorCaso(Integer idCaso, int page, int size);
    DocumentoResponseDTO buscarPorId(Integer id);
    void eliminar(Integer id);
}
