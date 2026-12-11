package com.example.lexcloud.service;

import com.example.lexcloud.dto.request.CasoRequestDTO;
import com.example.lexcloud.dto.response.AsignacionDistritoResponseDTO;
import com.example.lexcloud.dto.response.CasoResponseDTO;
import java.util.List;

public interface CasoService {
    CasoResponseDTO guardar(CasoRequestDTO request);

    // Búsquedas seguras por persona
    // (las variantes con page/size usan las consultas paginadas del repositorio;
    // las sin parámetros devuelven la primera página, tamaño máximo 100)
    List<CasoResponseDTO> listarVinculadosPersonaAutorizado(Integer idPersona);
    List<CasoResponseDTO> listarVinculadosPersonaAutorizado(Integer idPersona, int page, int size);
    // M27 (Lote 10): convención unificada = filtros en el orden del nombre
    // del método, idPersona al final, page/size al final de todo.
    // listarCasosAutorizadosPorAbogadoYCliente SE QUEDA como está: su orden
    // (abogado, luego cliente) ya coincide con su nombre.
    List<CasoResponseDTO> listarCasosAutorizadosPorAbogadoYCliente(Integer idPersonaFirma, Integer idCliente);
    List<CasoResponseDTO> listarCasosAutorizadosPorAbogadoYCliente(Integer idPersonaFirma, Integer idCliente, int page, int size);
    List<CasoResponseDTO> listarPorTitulo(String titulo, Integer idPersona);
    List<CasoResponseDTO> listarPorTitulo(String titulo, Integer idPersona, int page, int size);
    List<CasoResponseDTO> listarPorEstado(String estadoNombre, Integer idPersona);
    List<CasoResponseDTO> listarPorEstado(String estadoNombre, Integer idPersona, int page, int size);
    List<CasoResponseDTO> listarPorSubtipo(Integer idSubtipo, Integer idPersona);
    List<CasoResponseDTO> listarPorSubtipo(Integer idSubtipo, Integer idPersona, int page, int size);
    List<CasoResponseDTO> listarPorSubtipoAndEstado(Integer idSubtipo, Integer idEstado, Integer idPersona);
    List<CasoResponseDTO> listarPorSubtipoAndEstado(Integer idSubtipo, Integer idEstado, Integer idPersona, int page, int size);
    List<CasoResponseDTO> listarPorCasoPadre(Integer idCaso);
    List<CasoResponseDTO> listarPorCasoPadre(Integer idCaso, int page, int size);

    // Nuevas búsquedas por radicados y Súper Buscador
    CasoResponseDTO buscarPorRadicadoInterno(String radicadoInterno, Integer idPersona);
    CasoResponseDTO buscarPorRadicadoJudicial(String radicadoJudicial, Integer idPersona);
    List<CasoResponseDTO> superBuscador(String termino, Integer idPersona);
    List<CasoResponseDTO> superBuscador(String termino, Integer idPersona, int page, int size);

    // Búsquedas por clientes
    List<CasoResponseDTO> listarPorCliente(Integer idCliente, Integer idPersona);
    List<CasoResponseDTO> listarPorCliente(Integer idCliente, Integer idPersona, int page, int size);
    List<CasoResponseDTO> buscarPorNombreOIdentificacionCliente(String termino, Integer idPersona);
    List<CasoResponseDTO> buscarPorNombreOIdentificacionCliente(String termino, Integer idPersona, int page, int size);

    // P0-B2: casos del usuario autenticado (idPersona del token).
    // Delega en listarVinculadosPersonaAutorizado.
    List<CasoResponseDTO> listarMisCasos(int page, int size);

    // P0-B2: casos de un miembro de la firma. Solo admin o el propio
    // abogado (ver CasoServiceImpl.listarPorMiembro).
    List<CasoResponseDTO> listarPorMiembro(Integer idAbogado, int page, int size);

    // Gestión
    CasoResponseDTO buscarPorId(Integer id);
    CasoResponseDTO actualizar(Integer id, CasoRequestDTO request);
    void desactivarCaso(Integer id);
    /** Solo admin: vuelve a activar un caso inactivo (no reactiva nada más). */
    void reactivarCaso(Integer id);

    /**
     * Asigna un abogado al caso por distrito judicial y disponibilidad
     * (Fase 2B-1). Solo admin o Principal autorizado del caso (la guarda
     * vive en la implementación). El distrito es el del caso; el abogado
     * elegido es el de la misma firma con distrito compatible y menor
     * carga de casos abiertos. Sin disponibilidad responde
     * {@code asignado=false} (200, no error) y crea la alerta en app a
     * los administradores de la firma y al solicitante; con asignación
     * notifica al abogado asignado. Ambas notificaciones son best-effort
     * y van DESPUÉS de guardar el vínculo y auditar. Ver
     * CasoServiceImpl.asignarPorDistrito para la regla exacta.
     */
    AsignacionDistritoResponseDTO asignarPorDistrito(Integer idCaso);
}