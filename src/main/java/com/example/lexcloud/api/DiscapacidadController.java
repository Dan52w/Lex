package com.example.lexcloud.api;

import com.example.lexcloud.dto.request.DiscapacidadRequestDTO;
import com.example.lexcloud.dto.response.DiscapacidadResponseDTO;
import com.example.lexcloud.service.DiscapacidadService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/discapacidades")
public class DiscapacidadController {

    private final DiscapacidadService discapacidadService;

    public DiscapacidadController(DiscapacidadService discapacidadService) {
        this.discapacidadService = discapacidadService;
    }

    // Fusión Fase 1A (B3): las escrituras de catálogo son SOLO súper admin (la guarda vive también en AbstractCatalogoService; doble capa, mismo criterio). Las lecturas quedan abiertas.
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PostMapping
    public ResponseEntity<DiscapacidadResponseDTO> guardar(@Valid @RequestBody DiscapacidadRequestDTO request) {
        return new ResponseEntity<>(discapacidadService.guardar(request), HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<List<DiscapacidadResponseDTO>> listarTodo(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(discapacidadService.listarTodos(page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<DiscapacidadResponseDTO> buscarPorId(@PathVariable Integer id) {
        return discapacidadService.buscarPorId(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/nombre/{nombre}")
    public ResponseEntity<DiscapacidadResponseDTO> buscarPorNombre(@PathVariable String nombre) {
        return discapacidadService.buscarPorNombre(nombre)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/buscar")
    public ResponseEntity<List<DiscapacidadResponseDTO>> listarPorNombre(@RequestParam String nombre,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(discapacidadService.listarPorNombre(nombre, page, size));
    }

    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PutMapping("/{id}")
    public ResponseEntity<DiscapacidadResponseDTO> actualizar(@PathVariable Integer id,
                                                              @Valid @RequestBody DiscapacidadRequestDTO request) {
        return ResponseEntity.ok(discapacidadService.actualizar(id, request));
    }

    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Integer id) {
        discapacidadService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}