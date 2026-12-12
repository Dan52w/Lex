package com.example.lexcloud.api;

import com.example.lexcloud.dto.request.CambiarEtapaRequestDTO;
import com.example.lexcloud.dto.request.ChecklistCasoRequestDTO;
import com.example.lexcloud.dto.request.ConfirmarPropuestasRequestDTO;
import com.example.lexcloud.dto.response.AgendaResponseDTO;
import com.example.lexcloud.dto.response.FlujoCasoResponseDTO;
import com.example.lexcloud.dto.response.FlujoResponseDTO;
import com.example.lexcloud.service.FlujoCasoService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Flujos por rama (V16). Sin {@code @PreAuthorize}: las guardas viven en
 * el servicio contra BD (CLIENTE 403, sin acceso al caso 404 neutro,
 * avanzar/asignar solo admin o Principal autorizado), igual que el
 * resto de endpoints de caso.
 */
@RestController
@RequestMapping("/api")
public class FlujoController {

    private final FlujoCasoService flujoCasoService;

    public FlujoController(FlujoCasoService flujoCasoService) {
        this.flujoCasoService = flujoCasoService;
    }

    /** Flujo aplicable a tipo+subtipo en la fecha (hoy si no viene). */
    @GetMapping("/flujos/aplicable")
    public ResponseEntity<FlujoResponseDTO> flujoAplicable(
            @RequestParam Integer idTipoCaso,
            @RequestParam(required = false) Integer idSubtipo,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha) {
        return ResponseEntity.ok(flujoCasoService.flujoAplicable(idTipoCaso, idSubtipo, fecha));
    }

    @GetMapping("/casos/{id}/flujo")
    public ResponseEntity<FlujoCasoResponseDTO> obtenerFlujo(@PathVariable Integer id) {
        return ResponseEntity.ok(flujoCasoService.obtenerFlujoCaso(id));
    }

    @PostMapping("/casos/{id}/flujo/asignar")
    public ResponseEntity<FlujoCasoResponseDTO> asignarFlujo(@PathVariable Integer id) {
        return ResponseEntity.ok(flujoCasoService.asignarFlujo(id));
    }

    @PostMapping("/casos/{id}/flujo/etapa")
    public ResponseEntity<FlujoCasoResponseDTO> cambiarEtapa(
            @PathVariable Integer id,
            @Valid @RequestBody CambiarEtapaRequestDTO request) {
        return ResponseEntity.ok(flujoCasoService.cambiarEtapa(id, request));
    }

    @PutMapping("/casos/{id}/flujo/checklist/{idItem}")
    public ResponseEntity<FlujoCasoResponseDTO> marcarChecklist(
            @PathVariable Integer id,
            @PathVariable Integer idItem,
            @Valid @RequestBody ChecklistCasoRequestDTO request) {
        return ResponseEntity.ok(flujoCasoService.marcarChecklist(id, idItem, request));
    }

    @GetMapping("/casos/{id}/flujo/propuestas")
    public ResponseEntity<List<FlujoCasoResponseDTO.PropuestaDTO>> propuestas(
            @PathVariable Integer id) {
        return ResponseEntity.ok(flujoCasoService.propuestas(id));
    }

    @PostMapping("/casos/{id}/flujo/propuestas/confirmar")
    public ResponseEntity<List<AgendaResponseDTO>> confirmarPropuestas(
            @PathVariable Integer id,
            @Valid @RequestBody ConfirmarPropuestasRequestDTO request) {
        return ResponseEntity.ok(flujoCasoService.confirmarPropuestas(id, request));
    }
}
