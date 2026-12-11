package com.example.lexcloud.api;

import com.example.lexcloud.dto.request.TipoAgentaResquestDTO;
import com.example.lexcloud.dto.response.TipoAgendaResponseDTO;
import com.example.lexcloud.service.TipoAgendaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tipo-agendas")
public class TipoAgendaController {

    private final TipoAgendaService tipoAgendaService;

    public TipoAgendaController(TipoAgendaService tipoAgendaService) {
        this.tipoAgendaService = tipoAgendaService;
    }

    // Fusión Fase 1A (B3): las escrituras de catálogo son SOLO súper admin (la guarda vive también en AbstractCatalogoService; doble capa, mismo criterio). Las lecturas quedan abiertas.
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PostMapping
    public ResponseEntity<TipoAgendaResponseDTO> crear(@Valid @RequestBody TipoAgentaResquestDTO request) {
        TipoAgendaResponseDTO nuevoTipo = tipoAgendaService.guardar(request);
        return new ResponseEntity<>(nuevoTipo, HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<List<TipoAgendaResponseDTO>> listarTodo(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(tipoAgendaService.listarTodo(page, size));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TipoAgendaResponseDTO> obtenerPorId(@PathVariable Integer id) {
        return tipoAgendaService.buscarPorId(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/nombre/{nombre}")
    public ResponseEntity<TipoAgendaResponseDTO> obtenerPorNombre(@PathVariable String nombre) {
        return tipoAgendaService.buscarPorNombre(nombre)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PutMapping("/{id}")
    public ResponseEntity<TipoAgendaResponseDTO> actualizar(@PathVariable Integer id,
                                                            @Valid @RequestBody TipoAgentaResquestDTO request) {
        return ResponseEntity.ok(tipoAgendaService.actualizar(id, request));
    }

    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Integer id) {
        tipoAgendaService.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}