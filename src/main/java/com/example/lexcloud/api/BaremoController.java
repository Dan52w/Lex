package com.example.lexcloud.api;

import com.example.lexcloud.dto.request.BaremoRequestDTO;
import com.example.lexcloud.dto.request.BaremoTramoRequestDTO;
import com.example.lexcloud.dto.response.BaremoResponseDTO;
import com.example.lexcloud.dto.response.BaremoTramoResponseDTO;
import com.example.lexcloud.dto.response.LiquidacionResponseDTO;
import com.example.lexcloud.service.BaremoService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

/**
 * Baremos configurables y liquidación por caso (V7, Fase 2A-1).
 *
 * <p>Escrituras solo-admin ({@code SUPER_ADMIN} o {@code ADMINISTRADOR};
 * el servicio vuelve a exigir admin contra la BD, doble capa como en
 * Fase 1). Las lecturas quedan abiertas a cualquier usuario autenticado;
 * la liquidación, además, verifica el acceso al caso en el servicio
 * (404 neutro sin acceso).</p>
 *
 * <p>La cuantía se pasa por parámetro porque la entidad Caso no tiene
 * columna de cuantía: {@code GET /api/baremos/liquidacion/caso/{id}?cuantia=25000000}.</p>
 */
@RestController
@RequestMapping("/api/baremos")
@Validated
public class BaremoController {

    private final BaremoService baremoService;

    public BaremoController(BaremoService baremoService) {
        this.baremoService = baremoService;
    }

    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMINISTRADOR')")
    @PostMapping
    public ResponseEntity<BaremoResponseDTO> crear(@Valid @RequestBody BaremoRequestDTO request) {
        BaremoResponseDTO nuevo = baremoService.crearBaremo(request);
        return new ResponseEntity<>(nuevo, HttpStatus.CREATED);
    }

    @GetMapping
    public ResponseEntity<List<BaremoResponseDTO>> listar() {
        return ResponseEntity.ok(baremoService.listarBaremos());
    }

    @GetMapping("/{id}")
    public ResponseEntity<BaremoResponseDTO> obtenerPorId(@PathVariable Integer id) {
        return ResponseEntity.ok(baremoService.buscarBaremoPorId(id));
    }

    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMINISTRADOR')")
    @PutMapping("/{id}")
    public ResponseEntity<BaremoResponseDTO> actualizar(@PathVariable Integer id,
                                                        @Valid @RequestBody BaremoRequestDTO request) {
        return ResponseEntity.ok(baremoService.actualizarBaremo(id, request));
    }

    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMINISTRADOR')")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Integer id) {
        baremoService.eliminarBaremo(id);
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMINISTRADOR')")
    @PostMapping("/{idBaremo}/tramos")
    public ResponseEntity<BaremoTramoResponseDTO> crearTramo(@PathVariable Integer idBaremo,
                                                             @Valid @RequestBody BaremoTramoRequestDTO request) {
        BaremoTramoResponseDTO nuevo = baremoService.crearTramo(idBaremo, request);
        return new ResponseEntity<>(nuevo, HttpStatus.CREATED);
    }

    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMINISTRADOR')")
    @PutMapping("/{idBaremo}/tramos/{idTramo}")
    public ResponseEntity<BaremoTramoResponseDTO> actualizarTramo(@PathVariable Integer idBaremo,
                                                                  @PathVariable Integer idTramo,
                                                                  @Valid @RequestBody BaremoTramoRequestDTO request) {
        return ResponseEntity.ok(baremoService.actualizarTramo(idBaremo, idTramo, request));
    }

    @PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMINISTRADOR')")
    @DeleteMapping("/{idBaremo}/tramos/{idTramo}")
    public ResponseEntity<Void> eliminarTramo(@PathVariable Integer idBaremo,
                                              @PathVariable Integer idTramo) {
        baremoService.eliminarTramo(idBaremo, idTramo);
        return ResponseEntity.noContent().build();
    }

    // Liquidación calculada de un caso (abogado de la firma o admin; el
    // servicio verifica el acceso al caso y responde 404 sin acceso).
    @GetMapping("/liquidacion/caso/{idCaso}")
    public ResponseEntity<LiquidacionResponseDTO> liquidacionPorCaso(
            @PathVariable Integer idCaso,
            @RequestParam @DecimalMin(value = "0", inclusive = false,
                    message = "La cuantía debe ser mayor que cero") BigDecimal cuantia) {
        return ResponseEntity.ok(baremoService.calcularLiquidacionPorCaso(idCaso, cuantia));
    }
}
