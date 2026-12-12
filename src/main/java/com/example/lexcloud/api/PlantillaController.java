package com.example.lexcloud.api;

import com.example.lexcloud.dto.request.DuplicarPlantillaRequestDTO;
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
 * Plantillas de documento (V13; personales y tipografía en V14,
 * 11-dic-2026).
 *
 * <p>Lectura para personal de firma (globales + las de su firma + sus
 * personales; el servicio acota y el CLIENTE recibe 403 por la guarda
 * G1). Escrituras con doble capa: {@code @PreAuthorize} de personal de
 * firma aquí y validación de alcance contra la BD en el servicio
 * (global solo súper admin, de firma solo su administrador, personal
 * solo su dueño; alcance no permitido = 403, plantilla ajena = 404
 * neutro).</p>
 *
 * <p>La generación vive en {@code POST /api/casos/{id}/documentos/generar}
 * (CasoController), porque nace de un caso.</p>
 */
@RestController
@RequestMapping("/api/plantillas")
public class PlantillaController {

    /** Personal de firma (el CLIENTE queda fuera también por G1). */
    private static final String PERSONAL_DE_FIRMA =
            "hasAnyRole('SUPER_ADMIN', 'ADMINISTRADOR', 'ABOGADO', 'SECRETARIA')";

    private final PlantillaService plantillaService;

    public PlantillaController(PlantillaService plantillaService) {
        this.plantillaService = plantillaService;
    }

    /**
     * Listado visible. {@code ?idTipoCaso=} filtra por rama etiquetada
     * y {@code ?idCaso=} pone primero las recomendadas para la rama de
     * ese caso (selector de generación, fase 3).
     */
    @GetMapping
    public ResponseEntity<List<PlantillaResponseDTO>> listar(
            @RequestParam(required = false) Integer idTipoCaso,
            @RequestParam(required = false) Integer idCaso) {
        return ResponseEntity.ok(plantillaService.listar(idTipoCaso, idCaso));
    }

    @GetMapping("/{id}")
    public ResponseEntity<PlantillaResponseDTO> obtenerPorId(@PathVariable Integer id) {
        return ResponseEntity.ok(plantillaService.buscarPorId(id));
    }

    @PreAuthorize(PERSONAL_DE_FIRMA)
    @PostMapping
    public ResponseEntity<PlantillaResponseDTO> crear(@Valid @RequestBody PlantillaRequestDTO request) {
        return new ResponseEntity<>(plantillaService.crear(request), HttpStatus.CREATED);
    }

    @PreAuthorize(PERSONAL_DE_FIRMA)
    @PutMapping("/{id}")
    public ResponseEntity<PlantillaResponseDTO> actualizar(@PathVariable Integer id,
                                                           @Valid @RequestBody PlantillaRequestDTO request) {
        return ResponseEntity.ok(plantillaService.actualizar(id, request));
    }

    /**
     * Duplica una plantilla visible al alcance destino pedido en el
     * cuerpo opcional ({@code {"alcance":"PERSONAL"}}); sin cuerpo, el
     * defecto según rol (admin → su firma, abogado → personal propia).
     */
    @PreAuthorize(PERSONAL_DE_FIRMA)
    @PostMapping("/{id}/duplicar")
    public ResponseEntity<PlantillaResponseDTO> duplicar(
            @PathVariable Integer id,
            @RequestBody(required = false) DuplicarPlantillaRequestDTO request) {
        return new ResponseEntity<>(
                plantillaService.duplicar(id, request == null ? null : request.alcance()),
                HttpStatus.CREATED);
    }

    /** Desactivación lógica: la plantilla deja de ofrecerse para generar. */
    @PreAuthorize(PERSONAL_DE_FIRMA)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> desactivar(@PathVariable Integer id) {
        plantillaService.desactivar(id);
        return ResponseEntity.noContent().build();
    }
}
