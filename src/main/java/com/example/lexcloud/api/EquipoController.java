package com.example.lexcloud.api;

import com.example.lexcloud.dto.response.EquipoResponseDTO;
import com.example.lexcloud.service.EquipoService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Equipo completo de la firma (V15, 11-dic-2026): administrador,
 * abogados y secretaria activos, tengan o no registro de abogado.
 * La página Equipo del front usaba {@code GET /api/abogados}, que
 * deja fuera a la secretaria y exige rol admin; este listado lo
 * puede consultar cualquier personal de la firma (la secretaria
 * también) y el CLIENTE recibe 403 (doble capa: {@code @PreAuthorize}
 * aquí y guarda G1 en el servicio).
 *
 * <p>Alcance: sin {@code idFirma}, el personal ve su firma y el
 * súper admin ve todas (con {@code idFirma} en cada fila); con
 * {@code ?idFirma=} se pide una firma concreta (otra firma siendo
 * personal de una firma: 403).</p>
 */
@RestController
@RequestMapping("/api/equipo")
public class EquipoController {

    /** Personal de firma (el CLIENTE queda fuera también por G1). */
    private static final String PERSONAL_DE_FIRMA =
            "hasAnyRole('SUPER_ADMIN', 'ADMINISTRADOR', 'ABOGADO', 'SECRETARIA')";

    private final EquipoService equipoService;

    public EquipoController(EquipoService equipoService) {
        this.equipoService = equipoService;
    }

    @PreAuthorize(PERSONAL_DE_FIRMA)
    @GetMapping
    public ResponseEntity<List<EquipoResponseDTO>> listarEquipo(
            @RequestParam(required = false) Integer idFirma,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {
        return ResponseEntity.ok(equipoService.listarEquipo(idFirma, page, size));
    }
}
