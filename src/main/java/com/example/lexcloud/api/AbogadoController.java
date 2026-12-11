package com.example.lexcloud.api;

import com.example.lexcloud.dto.request.AbogadoRequestDTO;
import com.example.lexcloud.dto.response.AbogadoResponseDTO;
import com.example.lexcloud.service.AbogadoService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/abogados")
public class AbogadoController {
    private final AbogadoService abogadoService;

    public AbogadoController(AbogadoService abogadoService) {
        this.abogadoService = abogadoService;
    }

    // 1. Crear Abogado
    // Fusión Fase 1A (B3): crear, actualizar, desactivar y reactivar
    // abogados es solo admin (la guarda vive también en el servicio;
    // doble capa, mismo criterio).
    @PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('ADMINISTRADOR')")
    @PostMapping
    public ResponseEntity<AbogadoResponseDTO> guardar(@Valid @RequestBody AbogadoRequestDTO request) {
        return new ResponseEntity<>(abogadoService.guardar(request), HttpStatus.CREATED);
    }

    // 1b. P0-B2: listado base de abogados activos (vista /equipo del admin).
    // Solo admin (la guarda vive en el servicio).
    @PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('ADMINISTRADOR')")
    @GetMapping
    public ResponseEntity<List<AbogadoResponseDTO>> listarTodosActivos(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(abogadoService.listarTodosActivos(page, size));
    }

    // 2. Listar todos por Firma (Activos)
    @GetMapping("/firma/{idFirma}")
    public ResponseEntity<List<AbogadoResponseDTO>> listarPorFirma(@PathVariable Integer idFirma,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(abogadoService.listarTodos(idFirma, page, size));
    }

    // 3. Buscar por ID
    @GetMapping("/{id}")
    public ResponseEntity<AbogadoResponseDTO> buscarPorId(@PathVariable Integer id) {
        return abogadoService.buscarPorId(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{idFirma}/{especialidad}")
    public ResponseEntity<List<AbogadoResponseDTO>> listarEspecialidad(@PathVariable Integer idFirma, @PathVariable String especialidad,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(abogadoService.listarTipo(idFirma, especialidad, page, size));
    }

    @GetMapping("/nombre/{idFirma}/{nombre}")
    public ResponseEntity<List<AbogadoResponseDTO>> listarNombre(@PathVariable Integer idFirma, @PathVariable String nombre,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(abogadoService.listarNombre(idFirma, nombre, page, size));
    }

    @GetMapping("/cedula/{idFirma}/{cc}")
    public ResponseEntity<AbogadoResponseDTO> buscarPorCc(@PathVariable Integer idFirma, @PathVariable String cc) {
        return abogadoService.buscarPorCc(cc, idFirma)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/persona/{idPersona}")
    public ResponseEntity<AbogadoResponseDTO> buscarPorPersonaId(@PathVariable Integer idPersona) {
        return abogadoService.buscarPorPersonaId(idPersona)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // 4. Actualizar
    @PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('ADMINISTRADOR')")
    @PutMapping("/{id}")
    public ResponseEntity<AbogadoResponseDTO> actualizar(@PathVariable Integer id, @Valid @RequestBody AbogadoRequestDTO request) {
        return ResponseEntity.ok(abogadoService.actualizar(id, request));
    }

    // 5. Desactivar (Soft Delete)
    @PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('ADMINISTRADOR')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> desactivar(@PathVariable Integer id) {
        abogadoService.desactivarAbogado(id);
        return ResponseEntity.noContent().build();
    }

    // 6. Reactivar abogado (solo admin, guarda en el servicio).
    // El desactivar es DELETE /{id}; no hay PATCH /desactivar que espejear,
    // así que se usa PATCH /{id}/reactivar (ver CasoController).
    @PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('ADMINISTRADOR')")
    @PatchMapping("/{id}/reactivar")
    public ResponseEntity<Void> reactivar(@PathVariable Integer id) {
        abogadoService.reactivarAbogado(id);
        return ResponseEntity.noContent().build();
    }
}
