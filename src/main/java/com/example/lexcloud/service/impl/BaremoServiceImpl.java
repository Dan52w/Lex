package com.example.lexcloud.service.impl;

import com.example.lexcloud.dto.request.BaremoRequestDTO;
import com.example.lexcloud.dto.request.BaremoTramoRequestDTO;
import com.example.lexcloud.dto.response.BaremoResponseDTO;
import com.example.lexcloud.dto.response.BaremoTramoResponseDTO;
import com.example.lexcloud.dto.response.LiquidacionResponseDTO;
import com.example.lexcloud.entidades.Baremo;
import com.example.lexcloud.entidades.Baremo_Tramo;
import com.example.lexcloud.entidades.Caso;
import com.example.lexcloud.entidades.Tipo_Caso;
import com.example.lexcloud.repositorios.BaremoTramo_Repository;
import com.example.lexcloud.repositorios.Baremo_Repository;
import com.example.lexcloud.repositorios.Caso_Repository;
import com.example.lexcloud.repositorios.TipoCaso_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import com.example.lexcloud.service.AuditoriaSeguridadService;
import com.example.lexcloud.service.BaremoService;
import com.example.lexcloud.service.CalculadoraLiquidacion;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Baremos configurables y cálculo de liquidación (V7, Fase 2A-1).
 *
 * <p><b>Seguridad (doble capa, como en Fase 1):</b> el controlador exige
 * {@code SUPER_ADMIN} o {@code ADMINISTRADOR} con {@code @PreAuthorize} y
 * aquí {@link #exigirAdmin()} vuelve a comprobarlo contra la base de datos
 * (flag {@code es_admin}, no el nombre del rol en el JWT). Las lecturas
 * (listar, buscar, liquidar) no exigen admin: cualquier usuario autenticado
 * con acceso al caso puede consultar su liquidación, como en el resto de
 * lecturas de catálogo de la Fase 1.</p>
 *
 * <p><b>Baremos globales:</b> el baremo cuelga del tipo de caso, no de una
 * firma. Un ADMINISTRADOR de firma que edita un baremo lo cambia para
 * TODAS las firmas: es la decisión del lote (el baremo es catálogo global,
 * como {@code tipo_casos}). Si Daniel quiere acotarlo, el candado es
 * cambiar el {@code @PreAuthorize} a solo {@code SUPER_ADMIN}.</p>
 *
 * <p><b>Auditoría:</b> las escrituras son fail-closed (si la auditoría
 * falla, la operación se revierte, mismo patrón que crear firma o
 * descargar documento). La consulta de liquidación es best-effort: es
 * una lectura y un fallo de auditoría no debe convertirla en un 500.</p>
 *
 * <p><b>La cuantía no vive en Caso:</b> la entidad {@code Caso} no tiene
 * columna de cuantía, así que la liquidación la recibe por parámetro en
 * cada consulta (y la exportación de liquidaciones, por cuerpo). Añadir
 * la columna sería una V8 + cambio de front, fuera de este lote.</p>
 */
@Service
public class BaremoServiceImpl implements BaremoService {

    private static final Logger log = LoggerFactory.getLogger(BaremoServiceImpl.class);

    private final Baremo_Repository baremoRepository;
    private final BaremoTramo_Repository tramoRepository;
    private final TipoCaso_Repository tipoCasoRepository;
    private final Caso_Repository casoRepository;
    private final ContextoSeguridad contextoSeguridad;
    private final AuditoriaSeguridadService auditoriaService;

    public BaremoServiceImpl(Baremo_Repository baremoRepository,
                             BaremoTramo_Repository tramoRepository,
                             TipoCaso_Repository tipoCasoRepository,
                             Caso_Repository casoRepository,
                             ContextoSeguridad contextoSeguridad,
                             AuditoriaSeguridadService auditoriaService) {
        this.baremoRepository = baremoRepository;
        this.tramoRepository = tramoRepository;
        this.tipoCasoRepository = tipoCasoRepository;
        this.casoRepository = casoRepository;
        this.contextoSeguridad = contextoSeguridad;
        this.auditoriaService = auditoriaService;
    }

    /** Solo administradores (de firma o súper admin) gestionan baremos. */
    private void exigirAdmin() {
        if (!contextoSeguridad.esAdmin()) {
            throw new SecurityException("Solo un administrador puede gestionar baremos.");
        }
    }

    private Baremo exigirBaremo(Integer id) {
        return baremoRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
    }

    private Tipo_Caso exigirTipoCaso(Integer idTipoCaso) {
        return tipoCasoRepository.findById(idTipoCaso)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
    }

    private void validarVigencia(LocalDate desde, LocalDate hasta) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new IllegalArgumentException(
                    "La vigencia desde no puede ser posterior a la vigencia hasta.");
        }
    }

    private void validarTramo(BaremoTramoRequestDTO request) {
        if (request.hasta() != null && request.hasta().compareTo(request.desde()) <= 0) {
            throw new IllegalArgumentException("El valor 'hasta' debe ser mayor que 'desde'.");
        }
    }

    /**
     * Dos tramos se solapan si el inicio de uno cae antes del fin del otro
     * en ambos sentidos ({@code hasta == null} = infinito). El tramo que se
     * está actualizando se excluye de la comparación.
     */
    private void exigirSinSolape(Integer idBaremo, Integer idTramoExcluido,
                                 BigDecimal desde, BigDecimal hasta) {
        for (Baremo_Tramo existente : tramoRepository.findByBaremoIdOrderByDesdeAsc(idBaremo)) {
            if (idTramoExcluido != null && idTramoExcluido.equals(existente.getId())) {
                continue;
            }
            boolean empiezaAntesDelFinExistente = existente.getHasta() == null
                    || desde.compareTo(existente.getHasta()) < 0;
            boolean existenteEmpiezaAntesDeMiFin = hasta == null
                    || existente.getDesde().compareTo(hasta) < 0;
            if (empiezaAntesDelFinExistente && existenteEmpiezaAntesDeMiFin) {
                throw new IllegalStateException(
                        "El tramo se solapa con un tramo existente del mismo baremo.");
            }
        }
    }

    private BaremoTramoResponseDTO aTramoResponse(Baremo_Tramo tramo) {
        return new BaremoTramoResponseDTO(tramo.getId(),
                tramo.getBaremo() != null ? tramo.getBaremo().getId() : null,
                tramo.getDesde(), tramo.getHasta(),
                tramo.getPorcentaje(), tramo.getTopeMaximo());
    }

    private BaremoResponseDTO aResponse(Baremo baremo) {
        List<BaremoTramoResponseDTO> tramos = tramoRepository
                .findByBaremoIdOrderByDesdeAsc(baremo.getId()).stream()
                .map(this::aTramoResponse)
                .toList();
        return new BaremoResponseDTO(baremo.getId(),
                baremo.getTipoCaso() != null ? baremo.getTipoCaso().getId() : null,
                baremo.getTipoCaso() != null ? baremo.getTipoCaso().getNombre() : null,
                baremo.getDescripcion(), baremo.getVigenciaDesde(),
                baremo.getVigenciaHasta(), baremo.getActivo(), tramos);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BaremoResponseDTO> listarBaremos() {
        return baremoRepository.findAll().stream().map(this::aResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public BaremoResponseDTO buscarBaremoPorId(Integer id) {
        return aResponse(exigirBaremo(id));
    }

    @Override
    @Transactional
    public BaremoResponseDTO crearBaremo(BaremoRequestDTO request) {
        exigirAdmin();
        Tipo_Caso tipoCaso = exigirTipoCaso(request.idTipoCaso());
        if (baremoRepository.existsByTipoCasoId(request.idTipoCaso())) {
            throw new IllegalStateException("Ya existe un baremo para este tipo de caso.");
        }
        validarVigencia(request.vigenciaDesde(), request.vigenciaHasta());
        Baremo baremo = new Baremo();
        baremo.setTipoCaso(tipoCaso);
        baremo.setDescripcion(request.descripcion());
        baremo.setVigenciaDesde(request.vigenciaDesde());
        baremo.setVigenciaHasta(request.vigenciaHasta());
        baremo.setActivo(request.activo() == null ? true : request.activo());
        Baremo guardado = baremoRepository.save(baremo);
        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_BAREMO_CREADO,
                "BAREMO", guardado.getId(), null,
                "Baremo creado para tipo de caso: " + tipoCaso.getNombre());
        return aResponse(guardado);
    }

    @Override
    @Transactional
    public BaremoResponseDTO actualizarBaremo(Integer id, BaremoRequestDTO request) {
        exigirAdmin();
        Baremo baremo = exigirBaremo(id);
        Tipo_Caso tipoCaso = exigirTipoCaso(request.idTipoCaso());
        if (!tipoCaso.getId().equals(baremo.getTipoCaso().getId())
                && baremoRepository.existsByTipoCasoId(request.idTipoCaso())) {
            throw new IllegalStateException("Ya existe un baremo para este tipo de caso.");
        }
        validarVigencia(request.vigenciaDesde(), request.vigenciaHasta());
        baremo.setTipoCaso(tipoCaso);
        baremo.setDescripcion(request.descripcion());
        baremo.setVigenciaDesde(request.vigenciaDesde());
        baremo.setVigenciaHasta(request.vigenciaHasta());
        if (request.activo() != null) {
            baremo.setActivo(request.activo());
        }
        Baremo guardado = baremoRepository.save(baremo);
        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_BAREMO_ACTUALIZADO,
                "BAREMO", guardado.getId(), null,
                "Baremo actualizado para tipo de caso: " + tipoCaso.getNombre());
        return aResponse(guardado);
    }

    @Override
    @Transactional
    public void eliminarBaremo(Integer id) {
        exigirAdmin();
        Baremo baremo = exigirBaremo(id);
        String tipoNombre = baremo.getTipoCaso() != null ? baremo.getTipoCaso().getNombre() : null;
        baremoRepository.delete(baremo);
        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_BAREMO_ELIMINADO,
                "BAREMO", id, null,
                "Baremo eliminado (tipo de caso: " + tipoNombre + ", tramos en cascada)");
    }

    @Override
    @Transactional
    public BaremoTramoResponseDTO crearTramo(Integer idBaremo, BaremoTramoRequestDTO request) {
        exigirAdmin();
        Baremo baremo = exigirBaremo(idBaremo);
        validarTramo(request);
        exigirSinSolape(idBaremo, null, request.desde(), request.hasta());
        Baremo_Tramo tramo = new Baremo_Tramo();
        tramo.setBaremo(baremo);
        tramo.setDesde(request.desde());
        tramo.setHasta(request.hasta());
        tramo.setPorcentaje(request.porcentaje());
        tramo.setTopeMaximo(request.topeMaximo());
        Baremo_Tramo guardado = tramoRepository.save(tramo);
        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_TRAMO_CREADO,
                "BAREMO_TRAMO", guardado.getId(), null,
                "Tramo creado en baremo " + idBaremo + ": [" + request.desde()
                        + ", " + request.hasta() + ") " + request.porcentaje() + "%");
        return aTramoResponse(guardado);
    }

    @Override
    @Transactional
    public BaremoTramoResponseDTO actualizarTramo(Integer idBaremo, Integer idTramo,
                                                  BaremoTramoRequestDTO request) {
        exigirAdmin();
        exigirBaremo(idBaremo);
        Baremo_Tramo tramo = tramoRepository.findById(idTramo)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        if (tramo.getBaremo() == null || !idBaremo.equals(tramo.getBaremo().getId())) {
            throw new EntityNotFoundException("Recurso no encontrado");
        }
        validarTramo(request);
        exigirSinSolape(idBaremo, idTramo, request.desde(), request.hasta());
        tramo.setDesde(request.desde());
        tramo.setHasta(request.hasta());
        tramo.setPorcentaje(request.porcentaje());
        tramo.setTopeMaximo(request.topeMaximo());
        Baremo_Tramo guardado = tramoRepository.save(tramo);
        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_TRAMO_ACTUALIZADO,
                "BAREMO_TRAMO", guardado.getId(), null,
                "Tramo actualizado en baremo " + idBaremo + ": [" + request.desde()
                        + ", " + request.hasta() + ") " + request.porcentaje() + "%");
        return aTramoResponse(guardado);
    }

    @Override
    @Transactional
    public void eliminarTramo(Integer idBaremo, Integer idTramo) {
        exigirAdmin();
        exigirBaremo(idBaremo);
        Baremo_Tramo tramo = tramoRepository.findById(idTramo)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        if (tramo.getBaremo() == null || !idBaremo.equals(tramo.getBaremo().getId())) {
            throw new EntityNotFoundException("Recurso no encontrado");
        }
        tramoRepository.delete(tramo);
        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_TRAMO_ELIMINADO,
                "BAREMO_TRAMO", idTramo, null,
                "Tramo eliminado del baremo " + idBaremo);
    }

    @Override
    @Transactional(readOnly = true)
    public LiquidacionResponseDTO calcularLiquidacionPorCaso(Integer idCaso, BigDecimal cuantia) {
        // Primero el acceso (404 neutro sin acceso, antes de tocar baremos):
        // un usuario sin acceso al caso no debe saber si tiene baremo.
        contextoSeguridad.verificarAccesoACaso(idCaso);
        Caso caso = casoRepository.findById(idCaso)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        Tipo_Caso tipoCaso = caso.getSubtipo_Caso() != null
                ? caso.getSubtipo_Caso().getTipoCaso() : null;
        if (tipoCaso == null) {
            throw new EntityNotFoundException("Recurso no encontrado");
        }
        Baremo baremo = baremoRepository.findByTipoCasoId(tipoCaso.getId())
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        if (!Boolean.TRUE.equals(baremo.getActivo())) {
            throw new IllegalStateException("El baremo del tipo de caso está inactivo.");
        }
        LocalDate hoy = LocalDate.now();
        if ((baremo.getVigenciaDesde() != null && hoy.isBefore(baremo.getVigenciaDesde()))
                || (baremo.getVigenciaHasta() != null && hoy.isAfter(baremo.getVigenciaHasta()))) {
            throw new IllegalStateException("El baremo del tipo de caso está fuera de vigencia.");
        }
        List<Baremo_Tramo> tramos = tramoRepository.findByBaremoIdOrderByDesdeAsc(baremo.getId());
        CalculadoraLiquidacion.ResultadoLiquidacion resultado =
                CalculadoraLiquidacion.calcular(cuantia, tramos);
        LiquidacionResponseDTO respuesta = new LiquidacionResponseDTO(
                caso.getId(), caso.getTitulo(), caso.getRadicadoInterno(),
                tipoCaso.getNombre(), cuantia, baremo.getId(),
                resultado.tramo().getId(), resultado.tramo().getDesde(),
                resultado.tramo().getHasta(), resultado.porcentaje(),
                resultado.honorarioBruto(), resultado.topeMaximo(),
                resultado.topeAplicado(), resultado.honorario());
        // Best-effort (lectura): si la auditoría falla, la consulta igual
        // se responde; el fallo queda en log, no se convierte en 500.
        // Se usa registrarAislado (transacción propia, REQUIRES_NEW):
        // este método corre en transacción de solo lectura y un
        // registrar normal se uniría a ella y la fila se perdería en
        // silencio al hacer commit (hueco G-C, Fase 2A-FIX; mismo
        // mecanismo que la exportación, G-B).
        try {
            Integer idFirma = caso.getFirma() != null ? caso.getFirma().getId() : null;
            auditoriaService.registrarAislado(
                    AuditoriaSeguridadService.ACCION_LIQUIDACION_CONSULTADA,
                    "LIQUIDACION", caso.getId(), idFirma,
                    "Liquidación consultada: cuantía " + cuantia
                            + ", honorario " + resultado.honorario());
        } catch (RuntimeException e) {
            log.warn("No se pudo auditar la consulta de liquidación del caso {}: {}",
                    idCaso, e.getMessage());
        }
        return respuesta;
    }
}
