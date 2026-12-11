package com.example.lexcloud.service.impl;

import com.example.lexcloud.dto.mappers.CasoMapper;
import com.example.lexcloud.dto.mappers.HistorialCambioMapper;
import com.example.lexcloud.dto.response.CasoResponseDTO;
import com.example.lexcloud.dto.response.HistorialCambioResponseDTO;
import com.example.lexcloud.dto.response.PortalDocumentoResponseDTO;
import com.example.lexcloud.entidades.Caso;
import com.example.lexcloud.entidades.Cliente;
import com.example.lexcloud.entidades.Documento;
import com.example.lexcloud.repositorios.Caso_Repository;
import com.example.lexcloud.repositorios.Documento_Repository;
import com.example.lexcloud.repositorios.HistorialCambio_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import com.example.lexcloud.service.FileStorageService;
import com.example.lexcloud.service.PortalClienteService;
import com.example.lexcloud.util.Paginacion;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * Portal de cliente de solo lectura (Fase 2B-2).
 *
 * Defensa en profundidad, en este orden, en cada método:
 * <ol>
 *   <li>La guarda del portal ({@code verificarAccesoACasoComoCliente} o
 *       la resolución de la ficha) decide el alcance por ficha de
 *       cliente, nunca por firma ni por personaFirma.</li>
 *   <li>Las consultas filtran a nivel JPQL por esa ficha, no en memoria
 *       después de paginar.</li>
 * </ol>
 * El servicio NUNCA llama a {@code verificarAccesoACaso} (guarda por
 * firma): un CLIENTE con {@code personas.id_firma} pasaría por
 * cualquier caso de su firma. Tampoco reutiliza
 * {@code DocumentoService.buscarPorId} ni
 * {@code HistorialCambioService.listarPorCaso}: ambos usan esa guarda
 * por firma. Las descargas tampoco reutilizan
 * {@code DocumentoController.descargar}: ese endpoint resuelve por
 * firma y expondría el mismo hueco.
 */
@Service
@Transactional(readOnly = true)
public class PortalClienteServiceImpl implements PortalClienteService {

    private final Caso_Repository casoRepository;
    private final Documento_Repository documentoRepository;
    private final HistorialCambio_Repository historialRepository;
    private final CasoMapper casoMapper;
    private final HistorialCambioMapper historialMapper;
    private final FileStorageService fileStorageService;
    private final ContextoSeguridad contextoSeguridad;

    public PortalClienteServiceImpl(Caso_Repository casoRepository,
                                    Documento_Repository documentoRepository,
                                    HistorialCambio_Repository historialRepository,
                                    CasoMapper casoMapper,
                                    HistorialCambioMapper historialMapper,
                                    FileStorageService fileStorageService,
                                    ContextoSeguridad contextoSeguridad) {
        this.casoRepository = casoRepository;
        this.documentoRepository = documentoRepository;
        this.historialRepository = historialRepository;
        this.casoMapper = casoMapper;
        this.historialMapper = historialMapper;
        this.fileStorageService = fileStorageService;
        this.contextoSeguridad = contextoSeguridad;
    }

    @Override
    public List<CasoResponseDTO> listarMisCasos(int page, int size) {
        Cliente cliente = contextoSeguridad.resolverClienteAutenticado();
        return casoMapper.toResponseList(casoRepository.findCasosDelCliente(
                cliente.getId(), Paginacion.crear(page, size)));
    }

    @Override
    public CasoResponseDTO detalleCaso(Integer idCaso) {
        contextoSeguridad.verificarAccesoACasoComoCliente(idCaso);
        return casoRepository.findById(idCaso)
                .map(casoMapper::toResponse)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
    }

    @Override
    public List<PortalDocumentoResponseDTO> listarDocumentosDeCaso(Integer idCaso, int page, int size) {
        contextoSeguridad.verificarAccesoACasoComoCliente(idCaso);
        return documentoRepository.findByCasoId(idCaso, Paginacion.crear(page, size)).stream()
                .map(this::aPortalDocumento)
                .collect(Collectors.toList());
    }

    @Override
    public List<PortalDocumentoResponseDTO> listarMisDocumentos(int page, int size) {
        Cliente cliente = contextoSeguridad.resolverClienteAutenticado();
        return documentoRepository.findDocumentosDelCliente(
                        cliente.getId(), Paginacion.crear(page, size)).stream()
                .map(this::aPortalDocumento)
                .collect(Collectors.toList());
    }

    @Override
    public List<HistorialCambioResponseDTO> listarHistorialDeCaso(Integer idCaso, int page, int size) {
        contextoSeguridad.verificarAccesoACasoComoCliente(idCaso);
        return historialMapper.toResponseList(
                historialRepository.findByCasoId(idCaso, Paginacion.crear(page, size)));
    }

    @Override
    public DescargaPortal descargarDocumento(Integer idDocumento) {
        Documento documento = documentoRepository.findById(idDocumento)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        // La guarda es sobre el CASO del documento, no sobre el documento
        // en sí: sin vínculo AUTORIZADO con ese caso (o caso inactivo),
        // 404 neutro, igual que pedir el caso ajeno directamente.
        contextoSeguridad.verificarAccesoACasoComoCliente(documento.getCaso().getId());
        Resource recurso = fileStorageService.cargarArchivo(documento.getDireccion());
        Caso caso = documento.getCaso();
        return new DescargaPortal(recurso, documento.getNombre(), documento.getDireccion(),
                documento.getId(), caso.getId(),
                caso.getFirma() != null ? caso.getFirma().getId() : null);
    }

    /** Proyección sin ruta de Storage: el portal nunca ve `direccion`. */
    private PortalDocumentoResponseDTO aPortalDocumento(Documento documento) {
        return new PortalDocumentoResponseDTO(
                documento.getId(),
                documento.getCaso() != null ? documento.getCaso().getId() : null,
                documento.getCaso() != null ? documento.getCaso().getTitulo() : null,
                documento.getNombre(),
                documento.getDescripcion(),
                documento.getTipo_Documento() != null ? documento.getTipo_Documento().getNombre() : null,
                documento.getTamanio());
    }
}
