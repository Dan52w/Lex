package com.example.lexcloud.service;

import com.example.lexcloud.dto.request.LiquidacionExportRequestDTO;
import com.example.lexcloud.dto.response.LiquidacionResponseDTO;
import com.example.lexcloud.entidades.Caso;
import com.example.lexcloud.repositorios.Caso_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import jakarta.validation.Valid;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Exportación a Excel (.xlsx) con Apache POI (Fase 2A-1).
 *
 * <p><b>Alcance por firma (nunca se exporta lo de otra firma):</b></p>
 * <ul>
 *   <li>Súper admin (o admin bootstrap sin firma resoluble): todos los
 *       casos activos, salvo el raíz (id 1).</li>
 *   <li>Administrador de firma: todos los casos activos de SU firma.</li>
 *   <li>Abogado, secretaría y demás personal no-admin (con o sin firma
 *       resoluble): solo sus casos con vínculo AUTORIZADO (la misma
 *       consulta que {@code /mis-casos}). Endurecido el 11-dic-2026:
 *       antes cualquier personal con firma exportaba TODOS los casos de
 *       la firma, incluidos los de colegas sin vínculo propio, en
 *       contradicción con {@code verificarAccesoACaso}.</li>
 * </ul>
 * <p>La exportación de liquidaciones recibe la lista {@code (idCaso,
 * cuantía)} por cuerpo porque la cuantía no vive en la entidad Caso; cada
 * línea pasa por {@code BaremoService.calcularLiquidacionPorCaso}, así que
 * un caso de otra firma responde 404 neutro antes de calcular. Máximo
 * 500 líneas por petición.</p>
 *
 * <p><b>Auditoría fail-closed:</b> como la descarga de documentos, el
 * archivo solo se entrega si la constancia quedó en
 * {@code auditoria_seguridad} (acción {@code EXPORTACION_EXCEL}). La
 * constancia se escribe con
 * {@code AuditoriaSeguridadService.registrarAislado} (transacción
 * propia, {@code REQUIRES_NEW}): estos métodos corren en transacción
 * de solo lectura y un {@code registrar} normal se uniría a ella y la
 * fila se perdería en silencio al hacer commit (hueco G-B, Fase
 * 2A-FIX). Si la inserción aislada falla, la excepción se propaga y el
 * archivo no se entrega.</p>
 *
 * <p><b>Límite conocido:</b> el libro se construye entero en memoria
 * (XSSF, no streaming). Con firmas de unos pocos miles de casos no hay
 * problema; si una firma crece mucho más, habrá que paginar o pasar a
 * SXSSF antes de exportar.</p>
 */
@Service
public class ExportacionExcelService {

    /** Máximo de liquidaciones por petición de exportación. */
    public static final int MAX_LIQUIDACIONES_POR_EXPORTACION = 500;

    /** OWASP: máximo de casos (filas) por exportación a Excel. */
    public static final int MAX_CASOS_POR_EXPORTACION = 5000;

    private final Caso_Repository casoRepository;
    private final BaremoService baremoService;
    private final ContextoSeguridad contextoSeguridad;
    private final AuditoriaSeguridadService auditoriaService;

    public ExportacionExcelService(Caso_Repository casoRepository,
                                   BaremoService baremoService,
                                   ContextoSeguridad contextoSeguridad,
                                   AuditoriaSeguridadService auditoriaService) {
        this.casoRepository = casoRepository;
        this.baremoService = baremoService;
        this.contextoSeguridad = contextoSeguridad;
        this.auditoriaService = auditoriaService;
    }

    /** Casos que el usuario autenticado puede exportar, según su alcance. */
    private List<Caso> casosAlcanzables() {
        // Fase 2B-FIX (G1): la exportación es personal de firma; sin esta
        // guarda un CLIENTE exportaba TODOS los casos activos de su firma
        // (esta vía no pasa por verificarAccesoACaso).
        contextoSeguridad.exigirPersonalDeFirma();
        if (contextoSeguridad.esSuperAdmin()
                || (contextoSeguridad.esAdmin()
                && contextoSeguridad.idFirmaAutenticada().isEmpty())) {
            return casoRepository.findActivosExcluyendoRaiz();
        }
        // Solo el administrador exporta la firma entera; el resto del
        // personal exporta únicamente sus casos con vínculo AUTORIZADO
        // (mismo criterio que verificarAccesoACaso desde el 11-dic-2026).
        if (contextoSeguridad.esAdmin()) {
            Optional<Integer> firma = contextoSeguridad.idFirmaAutenticada();
            if (firma.isPresent()) {
                return casoRepository.findActivosPorFirma(firma.get());
            }
        }
        return casoRepository.findCasosAutorizadosPorPersona(
                contextoSeguridad.idPersonaAutenticada(), Pageable.unpaged());
    }

    /** Firma de alcance para la auditoría (null = global / súper admin). */
    private Integer idFirmaAlcance() {
        return contextoSeguridad.idFirmaAutenticada().orElse(null);
    }

    private CellStyle estiloCabecera(XSSFWorkbook libro) {
        Font fuente = libro.createFont();
        fuente.setBold(true);
        CellStyle estilo = libro.createCellStyle();
        estilo.setFont(fuente);
        return estilo;
    }

    private CellStyle estiloMoneda(XSSFWorkbook libro) {
        DataFormat formato = libro.createDataFormat();
        CellStyle estilo = libro.createCellStyle();
        estilo.setDataFormat(formato.getFormat("#,##0.00"));
        return estilo;
    }

    private void escribirCabecera(Sheet hoja, CellStyle estilo, String... columnas) {
        Row fila = hoja.createRow(0);
        for (int i = 0; i < columnas.length; i++) {
            Cell celda = fila.createCell(i);
            celda.setCellValue(columnas[i]);
            celda.setCellStyle(estilo);
        }
    }

    private void autoAjustar(Sheet hoja, int columnas) {
        for (int i = 0; i < columnas; i++) {
            hoja.autoSizeColumn(i);
        }
    }

    private static void texto(Row fila, int columna, String valor) {
        fila.createCell(columna).setCellValue(valor == null ? "" : valor);
    }

    private static void numero(Row fila, int columna, BigDecimal valor, CellStyle estilo) {
        Cell celda = fila.createCell(columna);
        if (valor != null) {
            celda.setCellValue(valor.doubleValue());
            celda.setCellStyle(estilo);
        }
    }

    private static String nombreTipo(Caso caso) {
        if (caso.getSubtipo_Caso() == null || caso.getSubtipo_Caso().getTipoCaso() == null) {
            return "";
        }
        return caso.getSubtipo_Caso().getTipoCaso().getNombre();
    }

    private static String nombreSubtipo(Caso caso) {
        return caso.getSubtipo_Caso() == null ? "" : caso.getSubtipo_Caso().getNombre();
    }

    private static String nombreEstado(Caso caso) {
        return caso.getEstado() == null ? "" : caso.getEstado().getNombre();
    }

    @Transactional(readOnly = true)
    public byte[] exportarCasos() {
        List<Caso> casos = casosAlcanzables();
        // OWASP: tope de filas con error claro. El libro se construye
        // entero en memoria (XSSF): sin tope, exportar un alcance enorme
        // (p. ej. el súper admin con todas las firmas) agotaba la
        // memoria del contenedor. No se trunca en silencio: truncar
        // entregaría un Excel incompleto que parece completo.
        if (casos.size() > MAX_CASOS_POR_EXPORTACION) {
            throw new IllegalStateException(
                    "La exportación supera el máximo de " + MAX_CASOS_POR_EXPORTACION
                            + " casos (" + casos.size() + " en tu alcance). "
                            + "Reduce el alcance o pide la exportación por firma.");
        }
        try (XSSFWorkbook libro = new XSSFWorkbook();
             ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            CellStyle cabecera = estiloCabecera(libro);
            Sheet hoja = libro.createSheet("Casos");
            escribirCabecera(hoja, cabecera, "ID", "Título", "Radicado interno",
                    "Radicado judicial", "Estado", "Subtipo", "Tipo de caso",
                    "Fecha inicio", "Activo", "ID firma");
            int filaNum = 1;
            for (Caso caso : casos) {
                Row fila = hoja.createRow(filaNum++);
                fila.createCell(0).setCellValue(caso.getId());
                texto(fila, 1, caso.getTitulo());
                texto(fila, 2, caso.getRadicadoInterno());
                texto(fila, 3, caso.getRadicadoJudicial());
                texto(fila, 4, nombreEstado(caso));
                texto(fila, 5, nombreSubtipo(caso));
                texto(fila, 6, nombreTipo(caso));
                texto(fila, 7, caso.getFecha_Inicio() == null
                        ? "" : caso.getFecha_Inicio().toString());
                fila.createCell(8).setCellValue(Boolean.TRUE.equals(caso.getActivo()));
                fila.createCell(9).setCellValue(
                        caso.getFirma() == null ? 0 : caso.getFirma().getId());
            }
            autoAjustar(hoja, 10);
            libro.write(salida);
            byte[] bytes = salida.toByteArray();
            auditoriaService.registrarAislado(AuditoriaSeguridadService.ACCION_EXPORTACION_EXCEL,
                    "EXPORTACION", null, idFirmaAlcance(),
                    "Exportación Excel de casos: " + casos.size() + " filas");
            return bytes;
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo generar el archivo Excel.", e);
        }
    }

    @Transactional(readOnly = true)
    public byte[] exportarLiquidaciones(@Valid List<LiquidacionExportRequestDTO> lineas) {
        if (lineas == null || lineas.isEmpty()) {
            throw new IllegalArgumentException("La lista de liquidaciones no puede estar vacía.");
        }
        if (lineas.size() > MAX_LIQUIDACIONES_POR_EXPORTACION) {
            throw new IllegalArgumentException("Máximo " + MAX_LIQUIDACIONES_POR_EXPORTACION
                    + " liquidaciones por exportación.");
        }
        // Cada línea se liquida con su guarda de acceso: un caso de otra
        // firma aborta la exportación con 404 neutro (nada se entrega).
        List<LiquidacionResponseDTO> liquidaciones = lineas.stream()
                .map(l -> baremoService.calcularLiquidacionPorCaso(l.idCaso(), l.cuantia()))
                .toList();
        try (XSSFWorkbook libro = new XSSFWorkbook();
             ByteArrayOutputStream salida = new ByteArrayOutputStream()) {
            CellStyle cabecera = estiloCabecera(libro);
            CellStyle moneda = estiloMoneda(libro);
            Sheet hoja = libro.createSheet("Liquidaciones");
            escribirCabecera(hoja, cabecera, "ID caso", "Título", "Radicado interno",
                    "Tipo de caso", "Cuantía (COP)", "Tramo desde (COP)",
                    "Tramo hasta (COP)", "Porcentaje %", "Honorario bruto (COP)",
                    "Tope máximo (COP)", "Tope aplicado", "Honorario a cobrar (COP)");
            int filaNum = 1;
            for (LiquidacionResponseDTO l : liquidaciones) {
                Row fila = hoja.createRow(filaNum++);
                fila.createCell(0).setCellValue(l.idCaso());
                texto(fila, 1, l.tituloCaso());
                texto(fila, 2, l.radicadoInterno());
                texto(fila, 3, l.tipoCasoNombre());
                numero(fila, 4, l.cuantia(), moneda);
                numero(fila, 5, l.tramoDesde(), moneda);
                numero(fila, 6, l.tramoHasta(), moneda);
                numero(fila, 7, l.porcentaje(), moneda);
                numero(fila, 8, l.honorarioBruto(), moneda);
                numero(fila, 9, l.topeMaximo(), moneda);
                fila.createCell(10).setCellValue(l.topeAplicado() ? "Sí" : "No");
                numero(fila, 11, l.honorario(), moneda);
            }
            autoAjustar(hoja, 12);
            libro.write(salida);
            byte[] bytes = salida.toByteArray();
            auditoriaService.registrarAislado(AuditoriaSeguridadService.ACCION_EXPORTACION_EXCEL,
                    "EXPORTACION", null, idFirmaAlcance(),
                    "Exportación Excel de liquidaciones: " + liquidaciones.size() + " filas");
            return bytes;
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo generar el archivo Excel.", e);
        }
    }
}
