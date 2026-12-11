package com.example.lexcloud.service;

import com.example.lexcloud.dto.response.CasoResponseDTO;
import com.example.lexcloud.dto.response.HistorialCambioResponseDTO;
import com.example.lexcloud.dto.response.PortalDocumentoResponseDTO;
import org.springframework.core.io.Resource;

import java.util.List;

/**
 * Portal de cliente de solo lectura (Fase 2B-2).
 *
 * Todo el alcance se decide por la ficha del cliente autenticado
 * (vinculo_casos con estado AUTORIZADO, caso activo). No hay ninguna
 * escritura: ni crear, ni editar, ni borrar, ni subir. Un cliente que
 * pide un caso ajeno recibe 404 neutro, nunca 403 con oráculo (la
 * guarda vive en ContextoSeguridad.verificarAccesoACasoComoCliente).
 */
public interface PortalClienteService {

    /** Casos activos con vínculo AUTORIZADO de la ficha del cliente. */
    List<CasoResponseDTO> listarMisCasos(int page, int size);

    /** Detalle de un caso propio (con sus actuaciones/estado). */
    CasoResponseDTO detalleCaso(Integer idCaso);

    /** Documentos de un caso propio (sin rutas de Storage). */
    List<PortalDocumentoResponseDTO> listarDocumentosDeCaso(Integer idCaso, int page, int size);

    /** Documentos de TODOS los casos propios del cliente. */
    List<PortalDocumentoResponseDTO> listarMisDocumentos(int page, int size);

    /** Actuaciones (historial de cambios) de un caso propio. */
    List<HistorialCambioResponseDTO> listarHistorialDeCaso(Integer idCaso, int page, int size);

    /** Archivo resuelto para la descarga mediada por el backend. */
    record DescargaPortal(
            Resource recurso,
            String nombre,
            String direccion,
            Integer idDocumento,
            Integer idCaso,
            Integer idFirma) {
    }

    /**
     * Resuelve un documento propio para descargar: verifica el acceso
     * al caso del documento como cliente y carga el archivo. La
     * auditoría (DOCUMENTO_DESCARGADO, fail-closed) la hace el
     * controlador, igual que DocumentoController.descargar.
     */
    DescargaPortal descargarDocumento(Integer idDocumento);
}
