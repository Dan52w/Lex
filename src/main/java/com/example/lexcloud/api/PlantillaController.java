package com.example.lexcloud.api;

import com.example.lexcloud.dto.request.PlantillaRequestDTO;
import com.example.lexcloud.dto.response.PlantillaResponseDTO;
import com.example.lexcloud.service.PlantillaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Plantillas de documento (V13, 11-dic-2026).
 *
 * <p>Lectura para personal de firma (globales + las de su firma; el
 * servicio acota y el CLIENTE recibe 403 por la guarda G1). Escrituras
 * solo-admin con doble capa, como baremos: {@code @PreAuthorize} aquí
 * y exigencia contra la BD en el servicio, que además decide el
 * alcance (global solo súper admin; de firma solo su administrador).</p>
 *
 * <p>La generación vive en {@code POST /api/casos/{id}/documentos/generar}
 * (CasoController), porque nace de un caso.</p>
 */
@RestController
@RequestMapping("/api/plantillas")
public class PlantillaController {

    private final PlantillaService plantillaService;

    public PlantillaController(PlantillaService plantillaService) {
        this.plantillaService = plantillaService;
    }

    @GetMapping
    public ResponseEntity<List<PlantillaResponseDTO>> listar() {
        return ResponseEntity.ok(plantillaService.listar());
    }

    @GetMapping("/{id}")
    public ResponseEntity<PlantillaResponseDTO> obtenerPorId(@PathVariable Integer id) {
        return ResponseEntity.ok(plantillaService.buscarPorId(id));
    }

    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMINISTRADOR')")
    @PostMapping
    public ResponseEntity<PlantillaResponseDTO> crear(@Valid @RequestBody PlantillaRequestDTO request) {
        return new ResponseEntity<>(plantillaService.crear(request), HttpStatus.CREATED);
    }

    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMINISTRADOR')")
    @PutMapping("/{id}")
    public ResponseEntity<PlantillaResponseDTO> actualizar(@PathVariable Integer id,
                                                           @Valid @RequestBody PlantillaRequestDTO request) {
        return ResponseEntity.ok(plantillaService.actualizar(id, request));
    }

    /**
     * Duplica una plantilla visible (global o propia) a la firma del
     * administrador para poder editarla sin tocar la global. El servicio
     * decide el alcance destino y responde 404 neutro si no es visible.
     */
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMINISTRADOR')")
    @PostMapping("/{id}/duplicar")
    public ResponseEntity<PlantillaResponseDTO> duplicar(@PathVariable Integer id) {
        return new ResponseEntity<>(plantillaService.duplicar(id), HttpStatus.CREATED);
    }

    /** Desactivación lógica: la plantilla deja de ofrecerse para generar. */
    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMINISTRADOR')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> desactivar(@PathVariable Integer id) {
        plantillaService.desactivar(id);
        return ResponseEntity.noContent().build();
    }
}
