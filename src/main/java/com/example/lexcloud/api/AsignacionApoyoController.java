package com.example.lexcloud.api;

import com.example.lexcloud.dto.request.AplicarCasosApoyoRequestDTO;
import com.example.lexcloud.dto.request.AsignacionApoyoRequestDTO;
import com.example.lexcloud.dto.response.AplicarCasosApoyoResponseDTO;
import com.example.lexcloud.dto.response.AsignacionApoyoResponseDTO;
import com.example.lexcloud.service.AsignacionApoyoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Asignaciones de apoyo (V15). Las reglas finas (admin de la firma del
 * abogado destino, abogado destino en aplicar-casos, alcance del
 * listado por rol) viven en el servicio, como en el resto de
 * controladores con guarda por recurso; el {@code @PreAuthorize} solo
 * exige autenticación, porque aplicar-casos y el listado también son
 * del abogado destino y de la persona de apoyo, no solo de admins.
 */
@RestController
@RequestMapping("/api/asignaciones-apoyo")
public class AsignacionApoyoController {

    private final AsignacionApoyoService asignacionApoyoService;

    public AsignacionApoyoController(AsignacionApoyoService asignacionApoyoService) {
        this.asignacionApoyoService = asignacionApoyoService;
    }

    // Crear: solo ADMINISTRADOR de la firma del abogado destino (o
    // SUPER_ADMIN); guarda fina en el servicio.
    @PreAuthorize("isAuthenticated()")
    @PostMapping
    public ResponseEntity<AsignacionApoyoResponseDTO> crear(
            @Valid @RequestBody AsignacionApoyoRequestDTO request) {
        return new ResponseEntity<>(asignacionApoyoService.crear(request), HttpStatus.CREATED);
    }

    // Listar: admin las de su firma; abogado destino / persona de apoyo
    // las suyas; súper admin todas (o ?idFirma=).
    @PreAuthorize("isAuthenticated()")
    @GetMapping
    public ResponseEntity<List<AsignacionApoyoResponseDTO>> listar(
            @RequestParam(required = false) Integer idFirma) {
        return ResponseEntity.ok(asignacionApoyoService.listar(idFirma));
    }

    // Desactivar: no quita los vínculos ya creados. Ya desactivada = 409.
    @PreAuthorize("isAuthenticated()")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> desactivar(@PathVariable Integer id) {
        asignacionApoyoService.desactivar(id);
        return ResponseEntity.noContent().build();
    }

    // Aplicar a los casos del abogado destino: {alcance, permisos?}.
    // Solo el abogado destino o un admin de la firma. Idempotente.
    @PreAuthorize("isAuthenticated()")
    @PostMapping("/{id}/aplicar-casos")
    public ResponseEntity<AplicarCasosApoyoResponseDTO> aplicarCasos(
            @PathVariable Integer id,
            @Valid @RequestBody AplicarCasosApoyoRequestDTO request) {
        return ResponseEntity.ok(asignacionApoyoService.aplicarCasos(id, request));
    }
}
