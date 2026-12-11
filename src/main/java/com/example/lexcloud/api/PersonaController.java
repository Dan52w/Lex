package com.example.lexcloud.api;

import com.example.lexcloud.dto.request.PersonaRequestDTO;
import com.example.lexcloud.dto.response.PersonaResponseDTO;
import com.example.lexcloud.service.PersonaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/personas")
public class PersonaController {

    private final PersonaService personaService;

    public PersonaController(PersonaService personaService) {
        this.personaService = personaService;
    }

    // Fusión Fase 1A (B3): crear personas es solo admin (la guarda vive
    // también en el servicio; doble capa, mismo criterio). Crear personas
    // con rol admin es además solo súper admin, y eso lo decide el
    // servicio según el rol destino, no este @PreAuthorize.
    @PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('ADMINISTRADOR')")
    @PostMapping
    public ResponseEntity<PersonaResponseDTO> crear(@Valid @RequestBody PersonaRequestDTO request) {
        return new ResponseEntity<>(personaService.guardar(request), HttpStatus.CREATED);
    }

    @GetMapping("/{id}")
    public ResponseEntity<PersonaResponseDTO> obtenerPorId(@PathVariable Integer id) {
        return personaService.buscarPorId(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/cc/{cc}")
    public ResponseEntity<PersonaResponseDTO> obtenerPorCc(@PathVariable String cc) {
        return personaService.buscarPorCc(cc)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/activo/{id}")
    public ResponseEntity<PersonaResponseDTO> obtenerActivo(@PathVariable Integer id) {
        return personaService.buscarPorIdActivo(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // Fusión Fase 1A (B7): consulta de existencia de cédulas, SOLO admin
    // (el servicio además lo exige). Un no-admin recibe 403; sin
    // autenticación la cadena responde 401 antes de llegar aquí.
    @PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('ADMINISTRADOR')")
    @GetMapping("/existe-cc/{cc}")
    public ResponseEntity<Boolean> existeCc(@PathVariable String cc) {
        return ResponseEntity.ok(personaService.existeCc(cc));
    }

    // PUT /{id} SIN @PreAuthorize a propósito: un usuario puede editar su
    // propia persona; el cambio de rol y de firma lo guardan solo-admin el
    // servicio. Un @PreAuthorize admin-only aquí rompería la auto-edición.
    @PutMapping("/{id}")
    public ResponseEntity<PersonaResponseDTO> actualizar(@PathVariable Integer id, @Valid @RequestBody PersonaRequestDTO request) {
        return ResponseEntity.ok(personaService.actualizar(id, request));
    }

    // DELETE /{id} (desactivar) SIN @PreAuthorize a propósito: un usuario
    // puede desactivar su propia persona; el servicio guarda el alcance.
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> desactivar(@PathVariable Integer id) {
        personaService.desactivar(id);
        return ResponseEntity.noContent().build();
    }

    // Reactivar persona (solo admin, guarda en el servicio).
    // El desactivar es DELETE /{id}; no hay PATCH /desactivar que espejear,
    // así que se usa PATCH /{id}/reactivar (ver CasoController).
    @PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('ADMINISTRADOR')")
    @PatchMapping("/{id}/reactivar")
    public ResponseEntity<Void> reactivar(@PathVariable Integer id) {
        personaService.reactivar(id);
        return ResponseEntity.noContent().build();
    }

    // Listar todas las personas (solo admin, guarda en el servicio).
    @PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('ADMINISTRADOR')")
    @GetMapping
    public ResponseEntity<List<PersonaResponseDTO>> listarTodo(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(personaService.listarTodo(page, size));
    }
}