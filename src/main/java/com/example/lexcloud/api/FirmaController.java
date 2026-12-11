package com.example.lexcloud.api;

import com.example.lexcloud.dto.request.FirmaRequestDTO;
import com.example.lexcloud.dto.response.AdministradorFirmaResponseDTO;
import com.example.lexcloud.dto.response.FirmaResponseDTO;
import com.example.lexcloud.service.FirmaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/firmas")
public class FirmaController {

    private final FirmaService firmaService;

    public FirmaController(FirmaService firmaService) {
        this.firmaService = firmaService;
    }

    // 1. Registrar una nueva firma
    // Fusión Fase 1A (B3): crear y editar firmas es SOLO súper admin
    // (la guarda vive también en el servicio; doble capa, mismo criterio).
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PostMapping
    public ResponseEntity<FirmaResponseDTO> guardar(@Valid @RequestBody FirmaRequestDTO request) {
        return new ResponseEntity<>(firmaService.guardar(request), HttpStatus.CREATED);
    }

    // 1b. P0-B2: listado base de firmas (selector de firma del front).
    // Solo admin (la guarda vive en el servicio).
    @PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('ADMINISTRADOR')")
    @GetMapping
    public ResponseEntity<List<FirmaResponseDTO>> listarTodas(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(firmaService.listarTodas(page, size));
    }

    // 2. Buscar una firma por su NIT (Útil para login o validaciones)
    @GetMapping("/nit/{nit}")
    public ResponseEntity<FirmaResponseDTO> buscarPorNit(@PathVariable String nit) {
        return firmaService.buscarPorNit(nit)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // 3. Buscar por ID
    @GetMapping("/{id}")
    public ResponseEntity<FirmaResponseDTO> buscarPorId(@PathVariable Integer id) {
        return firmaService.buscarPorId(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // 3b. V5: administradores de una firma (solo súper admin, guarda en el
    // servicio). La usa la sección "Súper admin" del front.
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @GetMapping("/{id}/administradores")
    public ResponseEntity<List<AdministradorFirmaResponseDTO>> listarAdministradores(
            @PathVariable Integer id,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(firmaService.listarAdministradoresPorFirma(id, page, size));
    }

    // 4. Listar firmas por nombre (Búsqueda de texto)
    @GetMapping("/buscar/{nombre}")
    public ResponseEntity<List<FirmaResponseDTO>> listarPorNombre(@PathVariable String nombre,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(firmaService.listarPorNombre(nombre, page, size));
    }

    // 5. Actualizar datos de la firma
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PutMapping("/{id}")
    public ResponseEntity<FirmaResponseDTO> actualizar(
            @PathVariable Integer id,
            @Valid @RequestBody FirmaRequestDTO request) {
        return ResponseEntity.ok(firmaService.actualizar(id, request));
    }
}