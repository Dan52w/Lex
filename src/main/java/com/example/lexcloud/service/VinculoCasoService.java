package com.example.lexcloud.service;

import com.example.lexcloud.dto.request.PermisosVinculoRequestDTO;
import com.example.lexcloud.dto.request.VinculoCasoRequestDTO;
import com.example.lexcloud.dto.response.VinculoCasoResponseDTO;

import java.util.List;
import java.util.Optional;

public interface VinculoCasoService {
    VinculoCasoResponseDTO vincular(VinculoCasoRequestDTO request);
    List<VinculoCasoResponseDTO> listarPersonalAsignado(Integer idCaso);
    List<VinculoCasoResponseDTO> listarPersonalAsignado(Integer idCaso, int page, int size);
    List<VinculoCasoResponseDTO> listarMisCasos(Integer idPersona);
    List<VinculoCasoResponseDTO> listarMisCasos(Integer idPersona, int page, int size);
    // P0-B2: vínculos del usuario autenticado (idPersona del token).
    // Delega en listarMisCasos(idPersona, page, size).
    List<VinculoCasoResponseDTO> listarMisCasosAutenticado(int page, int size);
    List<VinculoCasoResponseDTO> listarPendientesAutorizacion();
    List<VinculoCasoResponseDTO> listarPendientesAutorizacion(int page, int size);
    Optional<VinculoCasoResponseDTO> obtenerAbogadoPrincipal(Integer idCaso);
    Optional<VinculoCasoResponseDTO> obtenerCliente(Integer idCaso);
    void autorizarAcceso(Integer idVinculoCaso);
    void desautorizarAcceso(Integer idVinculoCaso);
    void rechazarAcceso(Integer idVinculoCaso);
    void eliminarVinculo(Integer id);

    /**
     * V15: actualiza los permisos de trabajo del vínculo
     * (puedeEditar/puedeDocumentos/puedeAgendar). Solo admin de la firma
     * del caso o Principal AUTORIZADO del caso. Auditoría fail-closed +
     * historial visible del caso. Devuelve el vínculo actualizado.
     */
    VinculoCasoResponseDTO actualizarPermisos(Integer id, PermisosVinculoRequestDTO request);

    // Métodos de validación de seguridad
    boolean tieneAcceso(Integer idPersona, Integer idCaso);
}