package com.example.lexcloud.api;

import com.example.lexcloud.dto.request.SubtipoCasoRequestDTO;
import com.example.lexcloud.dto.response.SubtipoCasoResponseDTO;
import com.example.lexcloud.service.SubtipoCasoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/subtipo-casos")
public class SubtipoCasoController {

    private final SubtipoCasoService subtipoCasoService;

    public SubtipoCasoController(SubtipoCasoService subtipoCasoService) {
        this.subtipoCasoService = subtipoCasoService;
    }

    // Fusión Fase 1A (B3): las escrituras de catálogo son SOLO súper admin (la guarda vive también en AbstractCatalogoService; doble capa, mismo criterio). Las lecturas quedan abiertas.
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PostMapping
    public ResponseEntity<SubtipoCasoResponseDTO> crear(@Valid @RequestBody SubtipoCasoRequestDTO request) {
        return new ResponseEntity<>(subtipoCasoService.guardar(request), HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<List<SubtipoCasoResponseDTO>> listarTodo(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(subtipoCasoService.listarTodo(page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SubtipoCasoResponseDTO> obtenerPorId(@PathVariable Integer id) {
        return subtipoCasoService.buscarPorId(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // Endpoint específico para filtrar por el padre (Tipo de Caso)
    @GetMapping("/tipo/{idTipoCaso}")
    public ResponseEntity<List<SubtipoCasoResponseDTO>> listarPorTipo(@PathVariable Integer idTipoCaso,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        List<SubtipoCasoResponseDTO> lista = subtipoCasoService.listarPorTipo(idTipoCaso, page, size);
        return ResponseEntity.ok(lista);
    }

    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PutMapping("/{id}")
    public ResponseEntity<SubtipoCasoResponseDTO> actualizar(@PathVariable Integer id,
                                                             @Valid @RequestBody SubtipoCasoRequestDTO request) {
        return ResponseEntity.ok(subtipoCasoService.actualizar(id, request));
    }

    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Integer id) {
        subtipoCasoService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}