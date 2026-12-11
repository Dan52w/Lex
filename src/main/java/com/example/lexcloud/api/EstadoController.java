package com.example.lexcloud.api;

import com.example.lexcloud.dto.request.EstadoRequestDTO;
import com.example.lexcloud.dto.response.EstadoResponseDTO;
import com.example.lexcloud.service.EstadoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/estados")
public class EstadoController {

    private final EstadoService estadoService;

    public EstadoController(EstadoService estadoService) {
        this.estadoService = estadoService;
    }

    // 1. Crear un nuevo estado
    // Fusión Fase 1A (B3): las escrituras de catálogo son SOLO súper admin (la guarda vive también en AbstractCatalogoService; doble capa, mismo criterio). Las lecturas quedan abiertas.
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PostMapping
    public ResponseEntity<EstadoResponseDTO> guardar(@Valid @RequestBody EstadoRequestDTO request) {
        return new ResponseEntity<>(estadoService.guardar(request), HttpStatus.CREATED);
    }

    // 2. Listar todos los estados (Útil para llenar Selects/Dropdowns en el Front)
    @GetMapping
    public ResponseEntity<List<EstadoResponseDTO>> listarTodos(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(estadoService.listarTodos(page, size));
    }

    // 3. Buscar por ID
    @GetMapping("/{id}")
    public ResponseEntity<EstadoResponseDTO> buscarPorId(@PathVariable Integer id) {
        return estadoService.buscarPorId(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // 4. Buscar por nombre exacto
    @GetMapping("/buscar/{nombre}")
    public ResponseEntity<EstadoResponseDTO> buscarPorNombre(@PathVariable String nombre) {
        return estadoService.buscarPorNombre(nombre)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // 4b. Buscar por nombre exacto por query param (patrón de catálogo:
    // GET /buscar?nombre=, como DiscapacidadController y EstadoCivilController).
    // El /buscar/{nombre} existente se conserva.
    @GetMapping("/buscar")
    public ResponseEntity<EstadoResponseDTO> buscarPorNombreQuery(@RequestParam String nombre) {
        return estadoService.buscarPorNombre(nombre)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // 5. Actualizar un estado existente
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PutMapping("/{id}")
    public ResponseEntity<EstadoResponseDTO> actualizar(
            @PathVariable Integer id,
            @Valid @RequestBody EstadoRequestDTO request) {
        return ResponseEntity.ok(estadoService.actualizar(id, request));
    }

    // 6. Eliminar un estado
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Integer id) {
        estadoService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}