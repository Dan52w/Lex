package com.example.lexcloud.service.impl;

import com.example.lexcloud.dto.request.ConfiguracionFlujosRequestDTO;
import com.example.lexcloud.dto.request.DuplicarFlujoRequestDTO;
import com.example.lexcloud.dto.request.EditarFlujoRequestDTO;
import com.example.lexcloud.dto.response.ConfiguracionFlujosResponseDTO;
import com.example.lexcloud.dto.response.FlujoDetalleResponseDTO;
import com.example.lexcloud.dto.response.FlujoResumenResponseDTO;
import com.example.lexcloud.entidades.ChecklistEtapa;
import com.example.lexcloud.entidades.EtapaFlujo;
import com.example.lexcloud.entidades.EventoPlazo;
import com.example.lexcloud.entidades.Firma;
import com.example.lexcloud.entidades.FlujoRama;
import com.example.lexcloud.entidades.PlazoEtapa;
import com.example.lexcloud.entidades.TipoChecklistItem;
import com.example.lexcloud.entidades.TipoTermino;
import com.example.lexcloud.entidades.TipoTransicion;
import com.example.lexcloud.entidades.TransicionEtapa;
import com.example.lexcloud.repositorios.CasoFlujo_Repository;
import com.example.lexcloud.repositorios.ChecklistEtapa_Repository;
import com.example.lexcloud.repositorios.EtapaFlujo_Repository;
import com.example.lexcloud.repositorios.Firma_Repository;
import com.example.lexcloud.repositorios.FlujoRama_Repository;
import com.example.lexcloud.repositorios.PlazoEtapa_Repository;
import com.example.lexcloud.repositorios.TransicionEtapa_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import com.example.lexcloud.service.AuditoriaSeguridadService;
import com.example.lexcloud.service.FlujoEditorService;
import com.example.lexcloud.util.Validaciones;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Editor de flujo de la firma (fase 3) + interruptor de plazos
 * automáticos (fase 2). Guardas: solo administrador (de firma o súper
 * admin) resuelto contra BD; copia de otra firma = 404 neutro; global
 * no editable/desactivable = 403 con mensaje claro (se duplica).
 * Auditoría fail-closed en duplicar/editar/desactivar/configuración,
 * mismo patrón que plantillas.
 */
@Service
@Transactional(readOnly = true)
public class FlujoEditorServiceImpl implements FlujoEditorService {

    private final FlujoRama_Repository flujoRepository;
    private final EtapaFlujo_Repository etapaRepository;
    private final TransicionEtapa_Repository transicionRepository;
    private final ChecklistEtapa_Repository checklistRepository;
    private final PlazoEtapa_Repository plazoRepository;
    private final CasoFlujo_Repository casoFlujoRepository;
    private final Firma_Repository firmaRepository;
    private final ContextoSeguridad contextoSeguridad;
    private final AuditoriaSeguridadService auditoriaService;

    public FlujoEditorServiceImpl(FlujoRama_Repository flujoRepository,
                                  EtapaFlujo_Repository etapaRepository,
                                  TransicionEtapa_Repository transicionRepository,
                                  ChecklistEtapa_Repository checklistRepository,
                                  PlazoEtapa_Repository plazoRepository,
                                  CasoFlujo_Repository casoFlujoRepository,
                                  Firma_Repository firmaRepository,
                                  ContextoSeguridad contextoSeguridad,
                                  AuditoriaSeguridadService auditoriaService) {
        this.flujoRepository = flujoRepository;
        this.etapaRepository = etapaRepository;
        this.transicionRepository = transicionRepository;
        this.checklistRepository = checklistRepository;
        this.plazoRepository = plazoRepository;
        this.casoFlujoRepository = casoFlujoRepository;
        this.firmaRepository = firmaRepository;
        this.contextoSeguridad = contextoSeguridad;
        this.auditoriaService = auditoriaService;
    }

    // ------------------------------------------------------------------
    // Configuración de plazos automáticos (fase 2)
    // ------------------------------------------------------------------

    @Override
    public ConfiguracionFlujosResponseDTO obtenerConfiguracion(Integer idFirma) {
        exigirAdminEditor();
        return aConfigDTO(resolverFirmaConfiguracion(idFirma));
    }

    @Override
    @Transactional
    public ConfiguracionFlujosResponseDTO actualizarConfiguracion(
            ConfiguracionFlujosRequestDTO request) {
        exigirAdminEditor();
        Validaciones.requerirNoNulo(request, "request");
        if (request.crearPlazosAutomaticos() == null) {
            throw new IllegalArgumentException(
                    "Debe indicar si se crean plazos automáticos.");
        }
        Firma firma = resolverFirmaConfiguracion(request.idFirma());
        firma.setCrearPlazosAutomaticos(request.crearPlazosAutomaticos());
        firmaRepository.save(firma);
        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_CONFIG_FLUJOS,
                "FIRMA", firma.getId(), firma.getId(),
                "Plazos automáticos de flujo: "
                        + (request.crearPlazosAutomaticos() ? "activados" : "desactivados"));
        return aConfigDTO(firma);
    }

    private ConfiguracionFlujosResponseDTO aConfigDTO(Firma firma) {
        return new ConfiguracionFlujosResponseDTO(firma.getId(), firma.getNombre(),
                !Boolean.FALSE.equals(firma.getCrearPlazosAutomaticos()));
    }

    /**
     * Firma de la configuración: el admin de firma, la suya (pedir otra
     * = 403); el súper admin o admin bootstrap sin firma, la indicada
     * (sin indicar = 400; la del sistema no admite configuración).
     */
    private Firma resolverFirmaConfiguracion(Integer idFirmaSolicitada) {
        if (esGlobal()) {
            Integer idFirma = idFirmaSolicitada != null ? idFirmaSolicitada
                    : contextoSeguridad.idFirmaAutenticada().orElse(null);
            if (idFirma == null) {
                throw new IllegalArgumentException(
                        "Debe indicar la firma (idFirma).");
            }
            Firma firma = firmaRepository.findById(idFirma)
                    .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
            if (contextoSeguridad.esFirmaSistema(firma)) {
                throw new IllegalArgumentException(
                        "La firma del sistema no admite esta configuración.");
            }
            return firma;
        }
        Integer propia = contextoSeguridad.idFirmaAutenticadaRequerida();
        if (idFirmaSolicitada != null && !idFirmaSolicitada.equals(propia)) {
            throw new SecurityException(
                    "No tiene permisos para configurar otra firma.");
        }
        return firmaRepository.findById(propia)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
    }

    // ------------------------------------------------------------------
    // Listado y detalle
    // ------------------------------------------------------------------

    @Override
    public List<FlujoResumenResponseDTO> listarFlujos(Integer idTipoCaso) {
        exigirAdminEditor();
        List<FlujoRama> flujos = esGlobal()
                ? flujoRepository.findAllByOrderByIdAsc()
                : flujoRepository.findGlobalesYDeFirma(
                        contextoSeguridad.idFirmaAutenticadaRequerida());
        return flujos.stream()
                .filter(f -> idTipoCaso == null
                        || (f.getTipoCaso() != null
                                && idTipoCaso.equals(f.getTipoCaso().getId())))
                .map(this::aResumenDTO)
                .toList();
    }

    @Override
    public FlujoDetalleResponseDTO obtenerFlujo(Integer idFlujo) {
        exigirAdminEditor();
        return aDetalleDTO(cargarVisible(idFlujo));
    }

    // ------------------------------------------------------------------
    // Duplicar global -> copia de la firma
    // ------------------------------------------------------------------

    @Override
    @Transactional
    public FlujoDetalleResponseDTO duplicarFlujo(Integer idFlujo,
                                                 DuplicarFlujoRequestDTO request) {
        exigirAdminEditor();
        FlujoRama origen = cargarVisible(idFlujo);
        if (origen.getFirma() != null) {
            throw new IllegalArgumentException(
                    "Ese flujo ya es la copia de una firma; edítalo directamente "
                            + "en vez de duplicarlo.");
        }
        Firma destino = resolverFirmaConfiguracion(
                request != null ? request.idFirma() : null);
        Integer idSubtipo = origen.getSubtipoCaso() != null
                ? origen.getSubtipoCaso().getId() : null;
        if (flujoRepository.existeCopiaActiva(destino.getId(),
                origen.getTipoCaso().getId(), idSubtipo,
                origen.getVigenciaDesde(), origen.getVigenciaHasta())) {
            throw new IllegalStateException(
                    "La firma ya tiene una copia activa de este flujo; edítala "
                            + "o desactívala antes de duplicar de nuevo.");
        }
        FlujoRama copia = new FlujoRama();
        copia.setClave(claveCopiaLibre(origen.getClave(), destino.getId()));
        copia.setNombre(request != null && request.nombre() != null
                && !request.nombre().isBlank()
                ? request.nombre().trim() : origen.getNombre());
        copia.setTipoCaso(origen.getTipoCaso());
        copia.setSubtipoCaso(origen.getSubtipoCaso());
        copia.setVersionNormativa(origen.getVersionNormativa());
        copia.setVigenciaDesde(origen.getVigenciaDesde());
        copia.setVigenciaHasta(origen.getVigenciaHasta());
        copia.setFirma(destino);
        copia.setActivo(true);
        flujoRepository.save(copia);

        // Copia profunda: etapas, checklist, plazos y transiciones.
        Map<Integer, EtapaFlujo> etapasNuevas = new HashMap<>();
        for (EtapaFlujo etapaOrigen : etapaRepository
                .findByFlujo_IdOrderByOrdenAsc(origen.getId())) {
            EtapaFlujo etapa = new EtapaFlujo();
            etapa.setFlujo(copia);
            etapa.setClave(etapaOrigen.getClave());
            etapa.setNombre(etapaOrigen.getNombre());
            etapa.setOrden(etapaOrigen.getOrden());
            etapa.setEsTerminal(etapaOrigen.getEsTerminal());
            etapa.setEsSalidaAnticipada(etapaOrigen.getEsSalidaAnticipada());
            etapa.setDescripcion(etapaOrigen.getDescripcion());
            etapaRepository.save(etapa);
            etapasNuevas.put(etapaOrigen.getId(), etapa);

            for (ChecklistEtapa itemOrigen : checklistRepository
                    .findByEtapa_IdOrderByOrdenAsc(etapaOrigen.getId())) {
                ChecklistEtapa item = new ChecklistEtapa();
                item.setEtapa(etapa);
                item.setTexto(itemOrigen.getTexto());
                item.setTipo(itemOrigen.getTipo());
                item.setSugerido(itemOrigen.getSugerido());
                item.setOrden(itemOrigen.getOrden());
                checklistRepository.save(item);
            }
            for (PlazoEtapa plazoOrigen : plazoRepository
                    .findByEtapa_IdOrderByIdAsc(etapaOrigen.getId())) {
                PlazoEtapa plazo = new PlazoEtapa();
                plazo.setEtapa(etapa);
                plazo.setNombre(plazoOrigen.getNombre());
                plazo.setCantidad(plazoOrigen.getCantidad());
                plazo.setTipoTermino(plazoOrigen.getTipoTermino());
                plazo.setEvento(plazoOrigen.getEvento());
                plazo.setEsCaducidad(plazoOrigen.getEsCaducidad());
                plazo.setDescripcion(plazoOrigen.getDescripcion());
                plazoRepository.save(plazo);
            }
        }
        for (TransicionEtapa transicionOrigen : transicionRepository
                .findByEtapaOrigen_Flujo_Id(origen.getId())) {
            TransicionEtapa transicion = new TransicionEtapa();
            transicion.setEtapaOrigen(etapasNuevas.get(
                    transicionOrigen.getEtapaOrigen().getId()));
            transicion.setEtapaDestino(etapasNuevas.get(
                    transicionOrigen.getEtapaDestino().getId()));
            transicion.setTipo(transicionOrigen.getTipo());
            transicionRepository.save(transicion);
        }
        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_FLUJO_DUPLICADO,
                "FLUJO", copia.getId(), destino.getId(),
                "Flujo global «" + origen.getClave() + "» duplicado a la firma como «"
                        + copia.getClave() + "»");
        return aDetalleDTO(copia);
    }

    /** Clave libre para la copia: {@code <clave>-f<idFirma>} y sufijos. */
    private String claveCopiaLibre(String claveOrigen, Integer idFirma) {
        String base = claveOrigen + "-f" + idFirma;
        if (base.length() > 80) {
            base = base.substring(0, 80);
        }
        String candidata = base;
        for (int intento = 2; flujoRepository.findByClave(candidata).isPresent();
                intento++) {
            String sufijo = "-" + intento;
            candidata = base.substring(0, Math.min(base.length(), 80 - sufijo.length()))
                    + sufijo;
        }
        return candidata;
    }

    // ------------------------------------------------------------------
    // Editar / desactivar la copia propia
    // ------------------------------------------------------------------

    @Override
    @Transactional
    public FlujoDetalleResponseDTO editarFlujo(Integer idFlujo,
                                               EditarFlujoRequestDTO request) {
        exigirAdminEditor();
        Validaciones.requerirNoNulo(request, "request");
        FlujoRama flujo = cargarEditable(idFlujo);
        String nombre = Validaciones.requerirNoBlank(request.nombre(), "nombre").trim();
        if (request.etapas() == null || request.etapas().isEmpty()) {
            throw new IllegalArgumentException(
                    "El flujo debe tener al menos una etapa.");
        }
        if (request.etapas().size() > 60) {
            throw new IllegalArgumentException(
                    "Un flujo no puede tener más de 60 etapas.");
        }
        if (request.vigenciaDesde() != null && request.vigenciaHasta() != null
                && request.vigenciaDesde().isAfter(request.vigenciaHasta())) {
            throw new IllegalArgumentException(
                    "La vigencia desde no puede ser posterior a la vigencia hasta.");
        }

        List<EtapaFlujo> etapasActuales = etapaRepository
                .findByFlujo_IdOrderByOrdenAsc(flujo.getId());
        Map<Integer, EtapaFlujo> actualesPorId = new HashMap<>();
        etapasActuales.forEach(e -> actualesPorId.put(e.getId(), e));

        // --- Validación de etapas (antes de tocar la BD) ---
        record EtapaValidada(EditarFlujoRequestDTO.EtapaDTO dto, EtapaFlujo existente,
                             String clave, int orden, boolean terminal,
                             boolean salida) {}
        List<EtapaValidada> validadas = new ArrayList<>();
        Set<String> claves = new HashSet<>();
        Set<Integer> ordenes = new HashSet<>();
        Set<Integer> idsEnviados = new HashSet<>();
        int posicion = 0;
        for (EditarFlujoRequestDTO.EtapaDTO dto : request.etapas()) {
            posicion++;
            Validaciones.requerirNoNulo(dto, "etapa");
            String nombreEtapa = Validaciones
                    .requerirNoBlank(dto.nombre(), "nombre de etapa").trim();
            EtapaFlujo existente = null;
            if (dto.id() != null) {
                existente = actualesPorId.get(dto.id());
                if (existente == null) {
                    throw new EntityNotFoundException("Recurso no encontrado");
                }
                if (!idsEnviados.add(dto.id())) {
                    throw new IllegalArgumentException(
                            "La etapa " + dto.id() + " viene duplicada.");
                }
            }
            String clave = dto.clave() != null && !dto.clave().isBlank()
                    ? dto.clave().trim().toLowerCase(Locale.ROOT)
                    : existente != null ? existente.getClave()
                    : generarClave(nombreEtapa);
            if (!clave.matches("[a-z0-9][a-z0-9-]{0,79}")) {
                throw new IllegalArgumentException("La clave de etapa «" + clave
                        + "» solo admite minúsculas, dígitos y guiones.");
            }
            if (!claves.add(clave)) {
                throw new IllegalArgumentException(
                        "La clave de etapa «" + clave + "» viene duplicada.");
            }
            int orden = dto.orden() != null ? dto.orden() : posicion;
            if (orden < 1) {
                throw new IllegalArgumentException(
                        "El orden de la etapa «" + nombreEtapa + "» debe ser positivo.");
            }
            if (!ordenes.add(orden)) {
                throw new IllegalArgumentException(
                        "El orden " + orden + " viene duplicado entre etapas.");
            }
            boolean salida = Boolean.TRUE.equals(dto.esSalidaAnticipada());
            boolean terminal = salida || Boolean.TRUE.equals(dto.esTerminal());
            validarChecklist(dto, flujo);
            validarPlazos(dto, flujo);
            validadas.add(new EtapaValidada(dto, existente, clave, orden,
                    terminal, salida));
        }
        EtapaValidada inicial = validadas.stream()
                .min(Comparator.comparingInt(EtapaValidada::orden)).orElseThrow();
        if (inicial.terminal() || inicial.salida()) {
            throw new IllegalArgumentException(
                    "La etapa inicial (menor orden) no puede ser terminal ni "
                            + "salida anticipada.");
        }
        if (validadas.stream().noneMatch(EtapaValidada::terminal)) {
            throw new IllegalArgumentException(
                    "El flujo debe tener al menos una etapa terminal.");
        }
        // Etapas que se quitan: ninguna con casos parados en ella.
        for (EtapaFlujo actual : etapasActuales) {
            if (!idsEnviados.contains(actual.getId())
                    && casoFlujoRepository.countByEtapaActual_Id(actual.getId()) > 0) {
                throw new IllegalStateException("No se puede quitar la etapa «"
                        + actual.getNombre() + "»: hay casos en esa etapa.");
            }
        }

        // --- Validación de transiciones ---
        Map<String, EtapaValidada> porClave = new HashMap<>();
        validadas.forEach(v -> porClave.put(v.clave(), v));
        record TransicionValidada(String claveOrigen, String claveDestino,
                                  TipoTransicion tipo) {}
        List<TransicionValidada> transiciones = new ArrayList<>();
        if (request.transiciones() == null) {
            // Cadena lineal entre etapas que no son salida, en orden.
            List<EtapaValidada> cadena = validadas.stream()
                    .filter(v -> !v.salida())
                    .sorted(Comparator.comparingInt(EtapaValidada::orden))
                    .toList();
            for (int i = 0; i + 1 < cadena.size(); i++) {
                if (!cadena.get(i).terminal()) {
                    transiciones.add(new TransicionValidada(cadena.get(i).clave(),
                            cadena.get(i + 1).clave(), TipoTransicion.SIGUIENTE));
                }
            }
        } else {
            Set<String> pares = new HashSet<>();
            for (EditarFlujoRequestDTO.TransicionDTO dto : request.transiciones()) {
                Validaciones.requerirNoNulo(dto, "transición");
                String claveOrigen = dto.claveOrigen() != null
                        ? dto.claveOrigen().trim().toLowerCase(Locale.ROOT) : "";
                String claveDestino = dto.claveDestino() != null
                        ? dto.claveDestino().trim().toLowerCase(Locale.ROOT) : "";
                EtapaValidada origen = porClave.get(claveOrigen);
                EtapaValidada destino = porClave.get(claveDestino);
                if (origen == null || destino == null) {
                    throw new IllegalArgumentException(
                            "Transición con etapa inexistente: «" + claveOrigen
                                    + "» → «" + claveDestino + "».");
                }
                if (claveOrigen.equals(claveDestino)) {
                    throw new IllegalArgumentException(
                            "Una etapa no puede transicionar a sí misma.");
                }
                if (!pares.add(claveOrigen + ">" + claveDestino)) {
                    throw new IllegalArgumentException("Transición duplicada: «"
                            + claveOrigen + "» → «" + claveDestino + "».");
                }
                if (origen.terminal()) {
                    throw new IllegalArgumentException("La etapa terminal «"
                            + origen.dto().nombre()
                            + "» no puede tener transiciones salientes.");
                }
                TipoTransicion tipo = parseEnum(TipoTransicion.class, dto.tipo(),
                        TipoTransicion.SIGUIENTE, "tipo de transición");
                if (destino.salida()) {
                    tipo = TipoTransicion.SALIDA_ANTICIPADA;
                } else if (tipo == TipoTransicion.SALIDA_ANTICIPADA) {
                    throw new IllegalArgumentException(
                            "Una transición SALIDA_ANTICIPADA debe llegar a una "
                                    + "etapa marcada como salida anticipada.");
                }
                transiciones.add(new TransicionValidada(claveOrigen, claveDestino, tipo));
            }
        }

        // --- Aplicación ---
        flujo.setNombre(nombre);
        if (request.versionNormativa() != null) {
            flujo.setVersionNormativa(request.versionNormativa().isBlank()
                    ? null : request.versionNormativa().trim());
        }
        if (request.vigenciaDesde() != null) {
            flujo.setVigenciaDesde(request.vigenciaDesde());
        }
        if (request.vigenciaHasta() != null) {
            flujo.setVigenciaHasta(request.vigenciaHasta());
        }
        if (request.activo() != null) {
            flujo.setActivo(request.activo());
        }
        flujoRepository.save(flujo);

        // Transiciones fuera primero: referencian etapas que pueden irse.
        transicionRepository.deleteAll(
                transicionRepository.findByEtapaOrigen_Flujo_Id(flujo.getId()));
        transicionRepository.flush();

        Map<String, EtapaFlujo> etapasPorClave = new HashMap<>();
        for (EtapaValidada validada : validadas) {
            EtapaFlujo etapa = validada.existente() != null
                    ? validada.existente() : new EtapaFlujo();
            etapa.setFlujo(flujo);
            etapa.setClave(validada.clave());
            etapa.setNombre(validada.dto().nombre().trim());
            etapa.setOrden(validada.orden());
            etapa.setEsTerminal(validada.terminal());
            etapa.setEsSalidaAnticipada(validada.salida());
            etapa.setDescripcion(textoONulo(validada.dto().descripcion()));
            etapaRepository.save(etapa);
            etapasPorClave.put(validada.clave(), etapa);
        }
        etapaRepository.flush();

        // Checklist y plazos de cada etapa (reemplazo por etapa). Los
        // ids enviados en cualquier etapa se conservan aunque se muevan
        // de etapa: solo se borra lo que no viene en ninguna.
        Set<Integer> checklistEnviados = new HashSet<>();
        Set<Integer> plazosEnviados = new HashSet<>();
        for (EtapaValidada validada : validadas) {
            if (validada.dto().checklist() != null) {
                validada.dto().checklist().forEach(item -> {
                    if (item.id() != null) {
                        checklistEnviados.add(item.id());
                    }
                });
            }
            if (validada.dto().plazos() != null) {
                validada.dto().plazos().forEach(plazo -> {
                    if (plazo.id() != null) {
                        plazosEnviados.add(plazo.id());
                    }
                });
            }
        }
        for (EtapaValidada validada : validadas) {
            EtapaFlujo etapa = etapasPorClave.get(validada.clave());
            sincronizarChecklist(etapa, validada.dto().checklist(), checklistEnviados);
            sincronizarPlazos(etapa, validada.dto().plazos(), plazosEnviados);
        }
        // Etapas quitadas (sin casos, ya validado): su checklist/plazos
        // caen por cascada de BD; se borran explícito para JPA.
        for (EtapaFlujo actual : etapasActuales) {
            if (!idsEnviados.contains(actual.getId())) {
                checklistRepository.findByEtapa_IdOrderByOrdenAsc(actual.getId())
                        .stream()
                        .filter(item -> !checklistEnviados.contains(item.getId()))
                        .forEach(checklistRepository::delete);
                plazoRepository.findByEtapa_IdOrderByIdAsc(actual.getId())
                        .stream()
                        .filter(plazo -> !plazosEnviados.contains(plazo.getId()))
                        .forEach(plazoRepository::delete);
                etapaRepository.delete(actual);
            }
        }
        etapaRepository.flush();

        for (TransicionValidada transicion : transiciones) {
            TransicionEtapa fila = new TransicionEtapa();
            fila.setEtapaOrigen(etapasPorClave.get(transicion.claveOrigen()));
            fila.setEtapaDestino(etapasPorClave.get(transicion.claveDestino()));
            fila.setTipo(transicion.tipo());
            transicionRepository.save(fila);
        }
        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_FLUJO_EDITADO,
                "FLUJO", flujo.getId(),
                flujo.getFirma() != null ? flujo.getFirma().getId() : null,
                "Flujo «" + flujo.getClave() + "» editado: " + validadas.size()
                        + " etapa(s), " + transiciones.size() + " transición(es)");
        return aDetalleDTO(flujo);
    }

    private void validarChecklist(EditarFlujoRequestDTO.EtapaDTO dto, FlujoRama flujo) {
        if (dto.checklist() == null) {
            return;
        }
        Set<String> textos = new HashSet<>();
        for (EditarFlujoRequestDTO.ChecklistDTO item : dto.checklist()) {
            Validaciones.requerirNoNulo(item, "ítem de checklist");
            String texto = Validaciones.requerirNoBlank(item.texto(), "texto del ítem")
                    .trim();
            if (!textos.add(texto.toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("Ítem de checklist duplicado en «"
                        + dto.nombre() + "»: «" + texto + "».");
            }
            parseEnum(TipoChecklistItem.class, item.tipo(),
                    TipoChecklistItem.ACTUACION, "tipo de ítem de checklist");
            if (item.id() != null) {
                ChecklistEtapa existente = checklistRepository.findById(item.id())
                        .orElseThrow(() -> new EntityNotFoundException(
                                "Recurso no encontrado"));
                if (existente.getEtapa() == null || existente.getEtapa().getFlujo() == null
                        || !flujo.getId().equals(existente.getEtapa().getFlujo().getId())) {
                    throw new EntityNotFoundException("Recurso no encontrado");
                }
            }
        }
    }

    private void validarPlazos(EditarFlujoRequestDTO.EtapaDTO dto, FlujoRama flujo) {
        if (dto.plazos() == null) {
            return;
        }
        Set<String> nombres = new HashSet<>();
        for (EditarFlujoRequestDTO.PlazoDTO plazo : dto.plazos()) {
            Validaciones.requerirNoNulo(plazo, "plazo");
            String nombre = Validaciones.requerirNoBlank(plazo.nombre(), "nombre del plazo")
                    .trim();
            if (!nombres.add(nombre.toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("Plazo duplicado en «"
                        + dto.nombre() + "»: «" + nombre + "».");
            }
            if (plazo.cantidad() != null && plazo.cantidad() < 1) {
                throw new IllegalArgumentException("La cantidad del plazo «" + nombre
                        + "» debe ser positiva (o vacía si es manual).");
            }
            parseEnum(TipoTermino.class, plazo.tipoTermino(), null, "tipo de término");
            parseEnum(EventoPlazo.class, plazo.evento(), null, "evento del plazo");
            if (plazo.id() != null) {
                PlazoEtapa existente = plazoRepository.findById(plazo.id())
                        .orElseThrow(() -> new EntityNotFoundException(
                                "Recurso no encontrado"));
                if (existente.getEtapa() == null || existente.getEtapa().getFlujo() == null
                        || !flujo.getId().equals(existente.getEtapa().getFlujo().getId())) {
                    throw new EntityNotFoundException("Recurso no encontrado");
                }
            }
        }
    }

    private void sincronizarChecklist(EtapaFlujo etapa,
                                      List<EditarFlujoRequestDTO.ChecklistDTO> pedidos,
                                      Set<Integer> idsEnviadosEnElFlujo) {
        List<ChecklistEtapa> actuales = checklistRepository
                .findByEtapa_IdOrderByOrdenAsc(etapa.getId());
        Map<Integer, ChecklistEtapa> porId = new HashMap<>();
        actuales.forEach(i -> porId.put(i.getId(), i));
        Set<Integer> conservados = new HashSet<>();
        int posicion = 0;
        for (EditarFlujoRequestDTO.ChecklistDTO dto
                : pedidos != null ? pedidos : List.<EditarFlujoRequestDTO.ChecklistDTO>of()) {
            posicion++;
            ChecklistEtapa item = dto.id() != null && porId.containsKey(dto.id())
                    ? porId.get(dto.id())
                    : dto.id() != null
                            ? checklistRepository.findById(dto.id()).orElseThrow(
                                    () -> new EntityNotFoundException(
                                            "Recurso no encontrado"))
                            : new ChecklistEtapa();
            item.setEtapa(etapa);
            item.setTexto(dto.texto().trim());
            item.setTipo(parseEnum(TipoChecklistItem.class, dto.tipo(),
                    TipoChecklistItem.ACTUACION, "tipo de ítem de checklist"));
            item.setSugerido(dto.sugerido() == null || dto.sugerido());
            item.setOrden(dto.orden() != null ? dto.orden() : posicion);
            checklistRepository.save(item);
            conservados.add(item.getId());
        }
        actuales.stream()
                .filter(i -> !conservados.contains(i.getId())
                        && !idsEnviadosEnElFlujo.contains(i.getId()))
                .forEach(checklistRepository::delete);
        checklistRepository.flush();
    }

    private void sincronizarPlazos(EtapaFlujo etapa,
                                   List<EditarFlujoRequestDTO.PlazoDTO> pedidos,
                                   Set<Integer> idsEnviadosEnElFlujo) {
        List<PlazoEtapa> actuales = plazoRepository.findByEtapa_IdOrderByIdAsc(etapa.getId());
        Map<Integer, PlazoEtapa> porId = new HashMap<>();
        actuales.forEach(plazo -> porId.put(plazo.getId(), plazo));
        Set<Integer> conservados = new HashSet<>();
        for (EditarFlujoRequestDTO.PlazoDTO dto
                : pedidos != null ? pedidos : List.<EditarFlujoRequestDTO.PlazoDTO>of()) {
            PlazoEtapa plazo = dto.id() != null && porId.containsKey(dto.id())
                    ? porId.get(dto.id())
                    : dto.id() != null
                            ? plazoRepository.findById(dto.id()).orElseThrow(
                                    () -> new EntityNotFoundException(
                                            "Recurso no encontrado"))
                            : new PlazoEtapa();
            plazo.setEtapa(etapa);
            plazo.setNombre(dto.nombre().trim());
            plazo.setCantidad(dto.cantidad());
            plazo.setTipoTermino(parseEnum(TipoTermino.class, dto.tipoTermino(),
                    null, "tipo de término"));
            plazo.setEvento(parseEnum(EventoPlazo.class, dto.evento(),
                    null, "evento del plazo"));
            plazo.setEsCaducidad(Boolean.TRUE.equals(dto.esCaducidad()));
            plazo.setDescripcion(textoONulo(dto.descripcion()));
            plazoRepository.save(plazo);
            conservados.add(plazo.getId());
        }
        actuales.stream()
                .filter(plazo -> !conservados.contains(plazo.getId())
                        && !idsEnviadosEnElFlujo.contains(plazo.getId()))
                .forEach(plazoRepository::delete);
        plazoRepository.flush();
    }

    @Override
    @Transactional
    public void desactivarFlujo(Integer idFlujo) {
        exigirAdminEditor();
        FlujoRama flujo = cargarEditable(idFlujo);
        if (!Boolean.TRUE.equals(flujo.getActivo())) {
            return; // idempotente, sin auditoría duplicada
        }
        flujo.setActivo(false);
        flujoRepository.save(flujo);
        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_FLUJO_DESACTIVADO,
                "FLUJO", flujo.getId(),
                flujo.getFirma() != null ? flujo.getFirma().getId() : null,
                "Copia de flujo «" + flujo.getClave() + "» desactivada; los casos "
                        + "nuevos vuelven al flujo global");
    }

    // ------------------------------------------------------------------
    // Guardas y DTOs
    // ------------------------------------------------------------------

    /** Solo administrador (firma o súper admin); CLIENTE y personal: 403. */
    private void exigirAdminEditor() {
        contextoSeguridad.exigirPersonalDeFirma();
        if (!contextoSeguridad.esAdmin()) {
            throw new SecurityException(
                    "Solo un administrador de la firma puede gestionar los flujos.");
        }
    }

    /** Súper admin o admin bootstrap sin firma: alcance global. */
    private boolean esGlobal() {
        return contextoSeguridad.esSuperAdmin()
                || (contextoSeguridad.esAdmin()
                        && contextoSeguridad.idFirmaAutenticada().isEmpty());
    }

    /** Flujo visible en el editor: global, copia propia o cualquiera (súper). */
    private FlujoRama cargarVisible(Integer idFlujo) {
        Validaciones.requerirId(idFlujo, "id");
        FlujoRama flujo = flujoRepository.findById(idFlujo)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        if (esGlobal() || flujo.getFirma() == null) {
            return flujo;
        }
        Integer propia = contextoSeguridad.idFirmaAutenticadaRequerida();
        if (propia.equals(flujo.getFirma().getId())) {
            return flujo;
        }
        throw new EntityNotFoundException("Recurso no encontrado");
    }

    /** Copia editable: la propia (o cualquiera, súper). Global: 403 claro. */
    private FlujoRama cargarEditable(Integer idFlujo) {
        FlujoRama flujo = cargarVisible(idFlujo);
        if (flujo.getFirma() == null) {
            throw new SecurityException(
                    "El flujo global no se puede editar ni desactivar; "
                            + "duplícalo a tu firma y edita la copia.");
        }
        return flujo;
    }

    private FlujoResumenResponseDTO aResumenDTO(FlujoRama flujo) {
        return new FlujoResumenResponseDTO(
                flujo.getId(), flujo.getClave(), flujo.getNombre(),
                flujo.getTipoCaso() != null ? flujo.getTipoCaso().getId() : null,
                flujo.getTipoCaso() != null ? flujo.getTipoCaso().getNombre() : null,
                flujo.getSubtipoCaso() != null ? flujo.getSubtipoCaso().getId() : null,
                flujo.getSubtipoCaso() != null ? flujo.getSubtipoCaso().getNombre() : null,
                flujo.getVersionNormativa(), flujo.getVigenciaDesde(),
                flujo.getVigenciaHasta(),
                flujo.getFirma() == null ? "GLOBAL" : "FIRMA",
                flujo.getFirma() != null ? flujo.getFirma().getId() : null,
                flujo.getFirma() != null ? flujo.getFirma().getNombre() : null,
                flujo.getActivo(),
                (int) etapaRepository.countByFlujo_Id(flujo.getId()));
    }

    private FlujoDetalleResponseDTO aDetalleDTO(FlujoRama flujo) {
        List<FlujoDetalleResponseDTO.EtapaDTO> etapas = etapaRepository
                .findByFlujo_IdOrderByOrdenAsc(flujo.getId()).stream()
                .map(etapa -> new FlujoDetalleResponseDTO.EtapaDTO(
                        etapa.getId(), etapa.getClave(), etapa.getNombre(),
                        etapa.getOrden(), etapa.getEsTerminal(),
                        etapa.getEsSalidaAnticipada(), etapa.getDescripcion(),
                        checklistRepository.findByEtapa_IdOrderByOrdenAsc(etapa.getId())
                                .stream()
                                .map(item -> new FlujoDetalleResponseDTO.ChecklistDTO(
                                        item.getId(), item.getTexto(),
                                        item.getTipo() != null ? item.getTipo().name() : null,
                                        item.getSugerido(), item.getOrden()))
                                .toList(),
                        plazoRepository.findByEtapa_IdOrderByIdAsc(etapa.getId()).stream()
                                .map(plazo -> new FlujoDetalleResponseDTO.PlazoDTO(
                                        plazo.getId(), plazo.getNombre(),
                                        plazo.getCantidad(),
                                        plazo.getTipoTermino() != null
                                                ? plazo.getTipoTermino().name() : null,
                                        plazo.getEvento() != null
                                                ? plazo.getEvento().name() : null,
                                        plazo.getEsCaducidad(), plazo.getDescripcion()))
                                .toList()))
                .toList();
        List<FlujoDetalleResponseDTO.TransicionDTO> transiciones = transicionRepository
                .findByEtapaOrigen_Flujo_Id(flujo.getId()).stream()
                .map(t -> new FlujoDetalleResponseDTO.TransicionDTO(
                        t.getId(),
                        t.getEtapaOrigen().getId(), t.getEtapaOrigen().getClave(),
                        t.getEtapaDestino().getId(), t.getEtapaDestino().getClave(),
                        t.getTipo() != null ? t.getTipo().name() : null))
                .toList();
        FlujoResumenResponseDTO resumen = aResumenDTO(flujo);
        return new FlujoDetalleResponseDTO(
                resumen.id(), resumen.clave(), resumen.nombre(),
                resumen.idTipoCaso(), resumen.nombreRama(),
                resumen.idSubtipo(), resumen.nombreSubtipo(),
                resumen.versionNormativa(), resumen.vigenciaDesde(),
                resumen.vigenciaHasta(), resumen.alcance(),
                resumen.idFirma(), resumen.nombreFirma(), resumen.activo(),
                etapas, transiciones);
    }

    /** Enum desde texto (mayúsculas); null usa el defecto o es 400 si no hay. */
    private static <E extends Enum<E>> E parseEnum(Class<E> tipo, String valor,
                                                   E defecto, String campo) {
        if (valor == null || valor.isBlank()) {
            if (defecto != null) {
                return defecto;
            }
            throw new IllegalArgumentException("Debe indicar el " + campo + ".");
        }
        try {
            return Enum.valueOf(tipo, valor.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("El " + campo + " «" + valor
                    + "» no es válido.");
        }
    }

    /** Clave slug desde el nombre de una etapa nueva (sin tildes). */
    static String generarClave(String nombre) {
        String sinTildes = Normalizer.normalize(nombre, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        String clave = sinTildes.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        if (clave.isEmpty()) {
            clave = "etapa";
        }
        return clave.length() > 80 ? clave.substring(0, 80) : clave;
    }

    private static String textoONulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}
