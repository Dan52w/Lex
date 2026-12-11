package com.example.lexcloud.dto.response;

/**
 * Documento visto desde el portal de cliente (Fase 2B-2).
 * Igual que {@code DocumentoResponseDTO} MENOS la {@code direccion}:
 * la ruta almacenada (carpeta de firma / nombre en Storage) nunca se
 * expone al cliente; la descarga va mediada por el backend
 * ({@code GET /api/portal/documentos/{id}/descargar}). Sin
 * {@code idTipoDocumento}: el portal muestra solo el nombre del tipo.
 */
public record PortalDocumentoResponseDTO(
        Integer id,
        Integer idCaso,
        String tituloCaso,
        String nombre,
        String descripcion,
        String tipoDocumento,
        Long tamanio) {
}
