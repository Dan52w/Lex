package com.example.lexcloud.api;

import com.example.lexcloud.dto.request.PermisosVinculoRequestDTO;
import com.example.lexcloud.dto.request.VinculoCasoRequestDTO;
import com.example.lexcloud.dto.response.VinculoCasoResponseDTO;
import com.example.lexcloud.service.VinculoCasoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/vinculo-casos")
public class VinculoCasoController {

    private final VinculoCasoService vinculoCasoService;

    public VinculoCasoController(VinculoCasoService vinculoCasoService) {
        this.vinculoCasoService = vinculoCasoService;
    }

    @PostMapping
    public ResponseEntity<VinculoCasoResponseDTO> vincular(@Valid @RequestBody VinculoCasoRequestDTO request) {
        return new ResponseEntity<>(vinculoCasoService.vincular(request), HttpStatus.CREATED);
    }

    @GetMapping("/caso/{idCaso}/personal")
    public ResponseEntity<List<VinculoCasoResponseDTO>> listarPersonalAsignado(
            @PathVariable Integer idCaso,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(vinculoCasoService.listarPersonalAsignado(idCaso, page, size));
    }

    @GetMapping("/persona/{idPersona}/mis-casos")
    public ResponseEntity<List<VinculoCasoResponseDTO>> listarMisCasos(
            @PathVariable Integer idPersona,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(vinculoCasoService.listarMisCasos(idPersona, page, size));
    }

    // P0-B2: mis casos (canónico del front): la persona es la del token,
    // sin idPersona en la URL. Delega en listarMisCasos por persona.
    @GetMapping("/mis-casos")
    public ResponseEntity<List<VinculoCasoResponseDTO>> listarMisCasosAutenticado(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(vinculoCasoService.listarMisCasosAutenticado(page, size));
    }

    @GetMapping("/pendientes")
    public ResponseEntity<List<VinculoCasoResponseDTO>> listarPendientes(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(vinculoCasoService.listarPendientesAutorizacion(page, size));
    }

    @GetMapping("/caso/{idCaso}/principal")
    public ResponseEntity<VinculoCasoResponseDTO> obtenerAbogadoPrincipal(@PathVariable Integer idCaso) {
        return vinculoCasoService.obtenerAbogadoPrincipal(idCaso)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // Ajuste semántico REST: refleja que buscas el cliente "asociado a un caso" usando el idCaso
    @GetMapping("/caso/{idCaso}/cliente")
    public ResponseEntity<VinculoCasoResponseDTO> obtenerCliente(@PathVariable Integer idCaso) {
        return vinculoCasoService.obtenerCliente(idCaso)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PatchMapping("/{id}/autorizar")
    public ResponseEntity<Void> autorizarAcceso(@PathVariable Integer id) {
        vinculoCasoService.autorizarAcceso(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/desautorizar")
    public ResponseEntity<Void> desautorizarAcceso(@PathVariable Integer id) {
        vinculoCasoService.desautorizarAcceso(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/rechazar")
    public ResponseEntity<Void> rechazarAcceso(@PathVariable Integer id) {
        vinculoCasoService.rechazarAcceso(id);
        return ResponseEntity.noContent().build();
    }

    // V15: permisos de trabajo del vínculo (editar/documentos/agendar).
    // Solo admin de la firma del caso o Principal autorizado; guarda en
    // el servicio. Devuelve el vínculo actualizado.
    @PutMapping("/{id}/permisos")
    public ResponseEntity<VinculoCasoResponseDTO> actualizarPermisos(
            @PathVariable Integer id,
            @Valid @RequestBody PermisosVinculoRequestDTO request) {
        return ResponseEntity.ok(vinculoCasoService.actualizarPermisos(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminarVinculo(@PathVariable Integer id) {
        vinculoCasoService.eliminarVinculo(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/verificar-acceso")
    public ResponseEntity<Boolean> verificarAcceso(@RequestParam Integer idPersona, @RequestParam Integer idCaso) {
        return ResponseEntity.ok(vinculoCasoService.tieneAcceso(idPersona, idCaso));
    }
}