package com.example.lexcloud.api;

import com.example.lexcloud.dto.request.LiquidacionExportRequestDTO;
import com.example.lexcloud.service.ExportacionExcelService;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * Exportación a Excel (Fase 2A-1).
 *
 * <p>Sin {@code @PreAuthorize}: cualquier usuario autenticado puede
 * exportar, pero SOLO su alcance (el servicio acota por firma o por
 * vínculo; nunca sale un caso de otra firma). La auditoría es
 * fail-closed en el servicio.</p>
 *
 * <p>La exportación de liquidaciones es POST porque la cuantía no vive
 * en la entidad Caso y hay que enviarla por cuerpo, una por caso.</p>
 */
@RestController
@RequestMapping("/api/exportaciones")
public class ExportacionController {

    private static final String TIPO_EXCEL =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final ExportacionExcelService exportacionService;

    public ExportacionController(ExportacionExcelService exportacionService) {
        this.exportacionService = exportacionService;
    }

    private ResponseEntity<byte[]> comoXlsx(byte[] bytes, String nombreArchivo) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(TIPO_EXCEL))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(nombreArchivo)
                                .build().toString())
                .body(bytes);
    }

    @GetMapping("/casos.xlsx")
    public ResponseEntity<byte[]> exportarCasos() {
        byte[] bytes = exportacionService.exportarCasos();
        return comoXlsx(bytes, "casos-lexcloud-" + LocalDate.now() + ".xlsx");
    }

    @PostMapping(value = "/liquidaciones.xlsx", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<byte[]> exportarLiquidaciones(
            @Valid @RequestBody List<LiquidacionExportRequestDTO> lineas) {
        byte[] bytes = exportacionService.exportarLiquidaciones(lineas);
        return comoXlsx(bytes, "liquidaciones-lexcloud-" + LocalDate.now() + ".xlsx");
    }
}
