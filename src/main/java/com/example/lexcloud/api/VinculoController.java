package com.example.lexcloud.api;

import com.example.lexcloud.dto.request.VinculoRequestDTO;
import com.example.lexcloud.dto.response.VinculoResponseDTO;
import com.example.lexcloud.service.VinculoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/vinculos")
public class VinculoController {

    private final VinculoService vinculoService;

    public VinculoController(VinculoService vinculoService) {
        this.vinculoService = vinculoService;
    }

    // Fusión Fase 1A (B3): las escrituras de catálogo son SOLO súper admin (la guarda vive también en AbstractCatalogoService; doble capa, mismo criterio). Las lecturas quedan abiertas.
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PostMapping
    public ResponseEntity<VinculoResponseDTO> crear(@Valid @RequestBody VinculoRequestDTO request) {
        VinculoResponseDTO nuevoVinculo = vinculoService.guardar(request);
        return new ResponseEntity<>(nuevoVinculo, HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<List<VinculoResponseDTO>> listarTodo(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(vinculoService.listarTodo(page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<VinculoResponseDTO> obtenerPorId(@PathVariable Integer id) {
        return vinculoService.buscarPorId(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/nombre/{nombre}")
    public ResponseEntity<VinculoResponseDTO> obtenerPorNombre(@PathVariable String nombre) {
        return vinculoService.buscarPorNombre(nombre)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PutMapping("/{id}")
    public ResponseEntity<VinculoResponseDTO> actualizar(@PathVariable Integer id,
                                                         @Valid @RequestBody VinculoRequestDTO request) {
        return ResponseEntity.ok(vinculoService.actualizar(id, request));
    }

    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Integer id) {
        vinculoService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}