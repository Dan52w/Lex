package com.example.lexcloud.api;

import com.example.lexcloud.dto.request.GenerarDocumentoRequestDTO;
import com.example.lexcloud.dto.response.DocumentoClienteResponseDTO;
import com.example.lexcloud.dto.response.HistorialClienteResponseDTO;
import com.example.lexcloud.service.AuditoriaSeguridadService;
import com.example.lexcloud.service.DocumentoClienteService;
import com.example.lexcloud.service.FileStorageService;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Documentos desde el cliente sin caso e historial del cliente
 * (V15, 11-dic-2026). Vive aparte de {@link ClienteController} para
 * no mezclar el CRUD del cliente con la generación/descarga temporal.
 *
 * <p>Doble capa como en plantillas: {@code @PreAuthorize} de personal
 * de firma aquí (el CLIENTE queda fuera también por la guarda G1 del
 * servicio) y validación de alcance contra la BD en el servicio
 * (cliente de otra firma 404 neutro, plantilla ajena o inactiva 404
 * neutro). La descarga con token es la única ruta pública (exacta,
 * solo GET, en {@code WebSecurityConfig}): el token ES la credencial,
 * reutilizable durante 7 días.</p>
 */
@RestController
@RequestMapping("/api/clientes")
public class ClienteDocumentoController {

    /** Personal de firma (el CLIENTE queda fuera también por G1). */
    private static final String PERSONAL_DE_FIRMA =
            "hasAnyRole('SUPER_ADMIN', 'ADMINISTRADOR', 'ABOGADO', 'SECRETARIA')";

    private static final String CONTENT_TYPE_DOCX =
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document";

    private final DocumentoClienteService documentoClienteService;
    private final FileStorageService fileStorageService;
    private final AuditoriaSeguridadService auditoriaService;

    public ClienteDocumentoController(DocumentoClienteService documentoClienteService,
                                      FileStorageService fileStorageService,
                                      AuditoriaSeguridadService auditoriaService) {
        this.documentoClienteService = documentoClienteService;
        this.fileStorageService = fileStorageService;
        this.auditoriaService = auditoriaService;
    }

    /**
     * Genera un documento temporal desde una plantilla visible para
     * quien genera. Respuesta 201 con la {@code urlDescarga} relativa
     * (válida 7 días, reutilizable).
     */
    @PreAuthorize(PERSONAL_DE_FIRMA)
    @PostMapping("/{id}/documentos/generar")
    public ResponseEntity<DocumentoClienteResponseDTO> generar(
            @PathVariable Integer id,
            @Valid @RequestBody GenerarDocumentoRequestDTO request) {
        return new ResponseEntity<>(
                documentoClienteService.generar(id, request.idPlantilla()),
                HttpStatus.CREATED);
    }

    /**
     * Documentos temporales no eliminados del cliente, recientes
     * primero, cada uno con {@code urlDescarga} vigente (el token se
     * regenera al listar: el enlace anterior deja de funcionar).
     */
    @PreAuthorize(PERSONAL_DE_FIRMA)
    @GetMapping("/{id}/documentos")
    public ResponseEntity<List<DocumentoClienteResponseDTO>> listarDocumentos(
            @PathVariable Integer id) {
        return ResponseEntity.ok(documentoClienteService.listar(id));
    }

    /** Historial visible del cliente, recientes primero. */
    @PreAuthorize(PERSONAL_DE_FIRMA)
    @GetMapping("/{id}/historial")
    public ResponseEntity<List<HistorialClienteResponseDTO>> historial(
            @PathVariable Integer id) {
        return ResponseEntity.ok(documentoClienteService.historial(id));
    }

    /**
     * Descarga pública con token (sin Bearer): válido, no vencido y
     * no eliminado, o 404 neutro indistinguible. Sin {@code token}
     * también es 404 (parámetro opcional, como en la descarga firmada
     * de documentos de caso), nunca 400. La auditoría es fail-closed
     * y va DESPUÉS de cargar el archivo con éxito, con el actor
     * explícito (quien generó el documento: el canje no corre con
     * sesión). Como el enlace es reutilizable, si la auditoría
     * fallara el archivo no se entrega pero el enlace sigue vivo para
     * reintentar.
     */
    @GetMapping("/documentos/descargar")
    public ResponseEntity<Resource> descargar(@RequestParam(required = false) String token) {
        DocumentoClienteService.DescargaAutorizada resuelta =
                documentoClienteService.resolverDescarga(token);
        Resource recurso = fileStorageService.cargarArchivo(resuelta.rutaStorage());

        auditoriaService.registrarConActor(
                AuditoriaSeguridadService.ACCION_DOCUMENTO_CLIENTE_DESCARGADO,
                "DOCUMENTO_CLIENTE", resuelta.idDocumentoCliente(), resuelta.idFirma(),
                "Documento de cliente descargado por enlace temporal: " + resuelta.nombre(),
                resuelta.idPersonaGenerador());

        String nombre = (resuelta.nombre() == null || resuelta.nombre().isBlank())
                ? "documento.docx" : resuelta.nombre();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(CONTENT_TYPE_DOCX))
                // M10: el builder codifica (RFC 5987); nunca concatenar
                // el nombre a mano en el header.
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(nombre, StandardCharsets.UTF_8)
                                .toString())
                .body(recurso);
    }
}
