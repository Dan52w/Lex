package com.example.lexcloud.api;

import com.example.lexcloud.dto.request.CambiarEtapaRequestDTO;
import com.example.lexcloud.dto.request.CamposRamaRequestDTO;
import com.example.lexcloud.dto.request.ChecklistCasoRequestDTO;
import com.example.lexcloud.dto.request.ConfiguracionFlujosRequestDTO;
import com.example.lexcloud.dto.request.ConfirmarPropuestasRequestDTO;
import com.example.lexcloud.dto.request.DuplicarFlujoRequestDTO;
import com.example.lexcloud.dto.request.EditarFlujoRequestDTO;
import com.example.lexcloud.dto.request.FechasCasoRequestDTO;
import com.example.lexcloud.dto.response.AgendaResponseDTO;
import com.example.lexcloud.dto.response.CamposRamaResponseDTO;
import com.example.lexcloud.dto.response.ConfiguracionFlujosResponseDTO;
import com.example.lexcloud.dto.response.FlujoCasoResponseDTO;
import com.example.lexcloud.dto.response.FlujoDetalleResponseDTO;
import com.example.lexcloud.dto.response.FlujoResponseDTO;
import com.example.lexcloud.dto.response.FlujoResumenResponseDTO;
import com.example.lexcloud.service.CamposRamaService;
import com.example.lexcloud.service.FlujoCasoService;
import com.example.lexcloud.service.FlujoEditorService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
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
 * Flujos por rama (V16; plazos automáticos y campos de rama en V18;
 * editor de la firma en fase 3). Sin {@code @PreAuthorize}: las guardas
 * viven en el servicio contra BD (CLIENTE 403, sin acceso al caso 404
 * neutro, avanzar/asignar solo admin o Principal autorizado, editor y
 * configuración solo administrador), igual que el resto de endpoints
 * de caso.
 */
@RestController
@RequestMapping("/api")
public class FlujoController {

    private final FlujoCasoService flujoCasoService;
    private final FlujoEditorService flujoEditorService;
    private final CamposRamaService camposRamaService;

    public FlujoController(FlujoCasoService flujoCasoService,
                           FlujoEditorService flujoEditorService,
                           CamposRamaService camposRamaService) {
        this.flujoCasoService = flujoCasoService;
        this.flujoEditorService = flujoEditorService;
        this.camposRamaService = camposRamaService;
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

    // ------------------------------------------------------------------
    // Fase 2: fechas disparadoras y campos extra de la rama
    // ------------------------------------------------------------------

    /** Registra fechas disparadoras y crea sus plazos automáticos. */
    @PutMapping("/casos/{id}/flujo/fechas")
    public ResponseEntity<FlujoCasoResponseDTO> registrarFechas(
            @PathVariable Integer id,
            @Valid @RequestBody FechasCasoRequestDTO request) {
        return ResponseEntity.ok(flujoCasoService.registrarFechas(id, request));
    }

    @GetMapping("/casos/{id}/campos-rama")
    public ResponseEntity<CamposRamaResponseDTO> obtenerCamposRama(
            @PathVariable Integer id) {
        return ResponseEntity.ok(camposRamaService.obtenerCampos(id));
    }

    @PutMapping("/casos/{id}/campos-rama")
    public ResponseEntity<CamposRamaResponseDTO> guardarCamposRama(
            @PathVariable Integer id,
            @Valid @RequestBody CamposRamaRequestDTO request) {
        return ResponseEntity.ok(camposRamaService.guardarCampos(id, request));
    }

    // ------------------------------------------------------------------
    // Fase 2/3: configuración de la firma y editor de flujos (admin)
    // ------------------------------------------------------------------

    @GetMapping("/firmas/mi-firma/configuracion-flujos")
    public ResponseEntity<ConfiguracionFlujosResponseDTO> obtenerConfiguracion(
            @RequestParam(required = false) Integer idFirma) {
        return ResponseEntity.ok(flujoEditorService.obtenerConfiguracion(idFirma));
    }

    @PutMapping("/firmas/mi-firma/configuracion-flujos")
    public ResponseEntity<ConfiguracionFlujosResponseDTO> actualizarConfiguracion(
            @Valid @RequestBody ConfiguracionFlujosRequestDTO request) {
        return ResponseEntity.ok(
                flujoEditorService.actualizarConfiguracion(request));
    }

    /** Globales + copias de mi firma (súper admin: todas). */
    @GetMapping("/flujos")
    public ResponseEntity<List<FlujoResumenResponseDTO>> listarFlujos(
            @RequestParam(required = false) Integer idTipoCaso) {
        return ResponseEntity.ok(flujoEditorService.listarFlujos(idTipoCaso));
    }

    @GetMapping("/flujos/{id}")
    public ResponseEntity<FlujoDetalleResponseDTO> obtenerFlujoEditor(
            @PathVariable Integer id) {
        return ResponseEntity.ok(flujoEditorService.obtenerFlujo(id));
    }

    /** Copia profunda de un flujo global a mi firma. */
    @PostMapping("/flujos/{id}/duplicar")
    public ResponseEntity<FlujoDetalleResponseDTO> duplicarFlujo(
            @PathVariable Integer id,
            @RequestBody(required = false) DuplicarFlujoRequestDTO request) {
        return new ResponseEntity<>(
                flujoEditorService.duplicarFlujo(id, request), HttpStatus.CREATED);
    }

    /** Edita la copia propia; el global responde 403. */
    @PutMapping("/flujos/{id}")
    public ResponseEntity<FlujoDetalleResponseDTO> editarFlujo(
            @PathVariable Integer id,
            @Valid @RequestBody EditarFlujoRequestDTO request) {
        return ResponseEntity.ok(flujoEditorService.editarFlujo(id, request));
    }

    /** Desactiva la copia propia; el global responde 403. */
    @DeleteMapping("/flujos/{id}")
    public ResponseEntity<Void> desactivarFlujo(@PathVariable Integer id) {
        flujoEditorService.desactivarFlujo(id);
        return ResponseEntity.noContent().build();
    }
}
