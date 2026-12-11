package com.example.lexcloud.api;

import com.example.lexcloud.dto.request.TipoViviendaRequestDTO;
import com.example.lexcloud.dto.response.TipoViviendaResponseDTO;
import com.example.lexcloud.service.TipoViviendaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tipo-viviendas")
public class TipoViviendaController {
    private final TipoViviendaService tipoViviendaService;

    public TipoViviendaController(TipoViviendaService tipoViviendaService) {
        this.tipoViviendaService = tipoViviendaService;
    }

    // Fusión Fase 1A (B3): las escrituras de catálogo son SOLO súper admin (la guarda vive también en AbstractCatalogoService; doble capa, mismo criterio). Las lecturas quedan abiertas.
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PostMapping
    public ResponseEntity<TipoViviendaResponseDTO> guardar(@Valid @RequestBody TipoViviendaRequestDTO request) {
        return new ResponseEntity<>(tipoViviendaService.guardar(request), HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<List<TipoViviendaResponseDTO>> listarTodo(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(tipoViviendaService.listarTodos(page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TipoViviendaResponseDTO> buscarPorId(@PathVariable Integer id) {
        return tipoViviendaService.buscarPorId(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/nombre/{nombre}")
    public ResponseEntity<TipoViviendaResponseDTO> buscarPorNombre(@PathVariable String nombre) {
        return tipoViviendaService.buscarPorNombre(nombre)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/buscar")
    public ResponseEntity<List<TipoViviendaResponseDTO>> listarPorNombre(@RequestParam String nombre,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(tipoViviendaService.listarPorNombre(nombre, page, size));
    }

    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PutMapping("/{id}")
    public ResponseEntity<TipoViviendaResponseDTO> actualizar(@PathVariable Integer id,
                                                                    @Valid @RequestBody TipoViviendaRequestDTO request) {
        return ResponseEntity.ok(tipoViviendaService.actualizar(id, request));
    }

    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Integer id) {
        tipoViviendaService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}
