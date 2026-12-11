package com.example.lexcloud.api;

import com.example.lexcloud.dto.response.CasoResponseDTO;
import com.example.lexcloud.dto.response.HistorialCambioResponseDTO;
import com.example.lexcloud.dto.response.PortalDocumentoResponseDTO;
import com.example.lexcloud.service.AuditoriaSeguridadService;
import com.example.lexcloud.service.PortalClienteService;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Portal de cliente de solo lectura (Fase 2B-2, Bearer + jti, V6).
 *
 * Solo GET, solo rol CLIENTE (doble capa: el {@code @PreAuthorize} de
 * cada método y la guarda por ficha del servicio). No hay POST, PUT,
 * PATCH ni DELETE: el cliente no escribe nada. La descarga va mediada
 * por el backend (Bearer + guarda por ficha + auditoría
 * DOCUMENTO_DESCARGADO): nunca se expone una URL directa de Storage
 * ni la ruta almacenada (el DTO del portal no lleva `direccion`).
 * Un cliente que pide un caso o documento ajeno recibe 404 neutro,
 * nunca 403 con oráculo.
 */
@RestController
@RequestMapping("/api/portal")
public class PortalClienteController {

    private final PortalClienteService portalService;
    private final AuditoriaSeguridadService auditoriaService;

    public PortalClienteController(PortalClienteService portalService,
                                   AuditoriaSeguridadService auditoriaService) {
        this.portalService = portalService;
        this.auditoriaService = auditoriaService;
    }

    @PreAuthorize("hasRole('CLIENTE')")
    @GetMapping("/mis-casos")
    public ResponseEntity<List<CasoResponseDTO>> listarMisCasos(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(portalService.listarMisCasos(page, size));
    }

    @PreAuthorize("hasRole('CLIENTE')")
    @GetMapping("/mis-casos/{id}")
    public ResponseEntity<CasoResponseDTO> detalleCaso(@PathVariable Integer id) {
        return ResponseEntity.ok(portalService.detalleCaso(id));
    }

    @PreAuthorize("hasRole('CLIENTE')")
    @GetMapping("/mis-casos/{id}/documentos")
    public ResponseEntity<List<PortalDocumentoResponseDTO>> listarDocumentosDeCaso(
            @PathVariable Integer id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(portalService.listarDocumentosDeCaso(id, page, size));
    }

    @PreAuthorize("hasRole('CLIENTE')")
    @GetMapping("/mis-casos/{id}/historial")
    public ResponseEntity<List<HistorialCambioResponseDTO>> listarHistorialDeCaso(
            @PathVariable Integer id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(portalService.listarHistorialDeCaso(id, page, size));
    }

    @PreAuthorize("hasRole('CLIENTE')")
    @GetMapping("/mis-documentos")
    public ResponseEntity<List<PortalDocumentoResponseDTO>> listarMisDocumentos(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(portalService.listarMisDocumentos(page, size));
    }

    /**
     * Descarga mediada por el backend (Bearer, sin enlace firmado).
     * El servicio ya verificó el acceso al caso del documento como
     * cliente y cargó el archivo con éxito antes de llegar aquí, así
     * que la auditoría es fail-closed igual que en
     * DocumentoController.descargar: si la auditoría falla, el archivo
     * no se entrega. El detalle distingue la vía para la forense.
     */
    @PreAuthorize("hasRole('CLIENTE')")
    @GetMapping("/documentos/{id}/descargar")
    public ResponseEntity<Resource> descargarDocumento(@PathVariable Integer id) {
        PortalClienteService.DescargaPortal descarga = portalService.descargarDocumento(id);
        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_DOCUMENTO_DESCARGADO,
                "DOCUMENTO", descarga.idDocumento(), descarga.idFirma(),
                "Documento descargado desde el portal de cliente: " + descarga.nombre());
        return responderConArchivo(descarga.recurso(), descarga.nombre(), descarga.direccion());
    }

    /**
     * Respuesta de descarga: copia deliberada de
     * DocumentoController.responderConArchivo (allí es privada). Mismo
     * contrato: Content-Type por la extensión REAL de la ruta
     * almacenada y Content-Disposition attachment con el nombre
     * codificado (M10: el builder codifica RFC 5987). Si cambia el
     * contrato de descarga, hay que cambiarlo en los dos sitios.
     */
    private ResponseEntity<Resource> responderConArchivo(Resource recurso, String nombre, String direccion) {
        String extension = extraerExtension(direccion);

        String base = (nombre == null || nombre.isBlank()) ? "documento" : nombre;
        String nombreConExtension = (!extension.isEmpty() && !base.toLowerCase().endsWith("." + extension))
                ? base + "." + extension
                : base;

        String mediaType = switch (extension) {
            case "pdf" -> "application/pdf";
            case "doc" -> "application/msword";
            case "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            case "xls" -> "application/vnd.ms-excel";
            case "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            case "jpg", "jpeg" -> "image/jpeg";
            case "png" -> "image/png";
            default -> "application/octet-stream";
        };

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(mediaType))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(nombreConExtension, StandardCharsets.UTF_8)
                                .toString())
                .body(recurso);
    }

    private String extraerExtension(String direccion) {
        if (direccion == null) return "";
        int lastDot = direccion.lastIndexOf('.');
        if (lastDot < 0 || lastDot == direccion.length() - 1) return "";
        return direccion.substring(lastDot + 1).toLowerCase();
    }
}
