package com.example.lexcloud.service.impl;

import com.example.lexcloud.dto.request.CambiarEtapaRequestDTO;
import com.example.lexcloud.dto.request.ChecklistCasoRequestDTO;
import com.example.lexcloud.dto.request.ConfirmarPropuestasRequestDTO;
import com.example.lexcloud.dto.request.FechasCasoRequestDTO;
import com.example.lexcloud.dto.response.AgendaResponseDTO;
import com.example.lexcloud.dto.response.FlujoCasoResponseDTO;
import com.example.lexcloud.dto.response.FlujoResponseDTO;
import com.example.lexcloud.entidades.Abogado;
import com.example.lexcloud.entidades.Agenda;
import com.example.lexcloud.entidades.Caso;
import com.example.lexcloud.entidades.CasoChecklist;
import com.example.lexcloud.entidades.CasoFlujo;
import com.example.lexcloud.entidades.ChecklistEtapa;
import com.example.lexcloud.entidades.EstadoVinculo;
import com.example.lexcloud.entidades.EtapaFlujo;
import com.example.lexcloud.entidades.FlujoRama;
import com.example.lexcloud.entidades.Historial_Cambio;
import com.example.lexcloud.entidades.Persona;
import com.example.lexcloud.entidades.PlazoEtapa;
import com.example.lexcloud.entidades.Tipo_Agenda;
import com.example.lexcloud.entidades.TransicionEtapa;
import com.example.lexcloud.entidades.Vinculo_Caso;
import com.example.lexcloud.repositorios.Abogado_Repository;
import com.example.lexcloud.repositorios.Agenda_Repository;
import com.example.lexcloud.repositorios.CasoChecklist_Repository;
import com.example.lexcloud.repositorios.CasoFlujo_Repository;
import com.example.lexcloud.repositorios.Caso_Repository;
import com.example.lexcloud.repositorios.ChecklistEtapa_Repository;
import com.example.lexcloud.repositorios.EtapaFlujo_Repository;
import com.example.lexcloud.repositorios.FlujoRama_Repository;
import com.example.lexcloud.repositorios.HistorialCambio_Repository;
import com.example.lexcloud.repositorios.Persona_Repository;
import com.example.lexcloud.repositorios.PlazoEtapa_Repository;
import com.example.lexcloud.repositorios.PlazoFlujoDescartado_Repository;
import com.example.lexcloud.repositorios.SubtipoCaso_Repository;
import com.example.lexcloud.repositorios.TipoAgenda_Repository;
import com.example.lexcloud.repositorios.TransicionEtapa_Repository;
import com.example.lexcloud.repositorios.VinculoCaso_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import com.example.lexcloud.service.AuditoriaSeguridadService;
import com.example.lexcloud.service.CalculadorPlazos;
import com.example.lexcloud.service.FlujoCasoService;
import com.example.lexcloud.service.NotificacionService;
import com.example.lexcloud.util.Validaciones;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Flujos por rama (V16). Guardas, como el resto del backend:
 * {@code verificarAccesoACaso} primero (CLIENTE 403, sin acceso 404
 * neutro), avanzar/retroceder/asignar solo admin o Principal autorizado
 * ({@code exigirAdminOPrincipalAutorizado}, que no acota firma: por eso
 * va DESPUÉS de verificar el acceso), checklist con permiso de editar y
 * confirmar propuestas con permiso de agendar si es apoyo
 * ({@link GuardaPermisosVinculo}).
 *
 * <p>Fase 2 (V18): con el interruptor de la firma activo (defecto), los
 * plazos plantilla calculables se crean solos como agendas al entrar a
 * una etapa o al registrar la fecha disparadora en el caso, con aviso
 * al Principal; sin duplicados (una agenda activa por plazo y caso) y
 * sin resucitar los que el abogado desactivó (tombstone). Con el
 * interruptor apagado todo sigue como propuestas de la fase 1.</p>
 *
 * <p>Las agendas de vencimiento se crean directo en {@code agendas}
 * (tipo «Vencimiento», sembrado en V16) para que las alertas existentes
 * (V12: 3 días / 1 día / hoy) las recojan. No pasan por
 * {@code AgendaServiceImpl.guardar}: un vencimiento no es una cita —
 * puede caer en fecha pasada (caducidad ya vencida al radicar) y varios
 * pueden compartir hora, así que no aplican la fecha-futura ni la doble
 * reserva. La hora del vencimiento en términos de días es 17:00
 * (fin de jornada judicial); en HORAS, la hora exacta calculada.</p>
 */
@Service
@Transactional(readOnly = true)
public class FlujoCasoServiceImpl implements FlujoCasoService {

    private static final ZoneId ZONA_BOGOTA = ZoneId.of("America/Bogota");
    private static final LocalTime HORA_VENCIMIENTO = LocalTime.of(17, 0);
    private static final String TIPO_AGENDA_VENCIMIENTO = "Vencimiento";

    private static final Logger log = LoggerFactory.getLogger(FlujoCasoServiceImpl.class);

    private final FlujoRama_Repository flujoRepository;
    private final EtapaFlujo_Repository etapaRepository;
    private final TransicionEtapa_Repository transicionRepository;
    private final ChecklistEtapa_Repository checklistEtapaRepository;
    private final PlazoEtapa_Repository plazoRepository;
    private final CasoFlujo_Repository casoFlujoRepository;
    private final CasoChecklist_Repository casoChecklistRepository;
    private final Caso_Repository casoRepository;
    private final Persona_Repository personaRepository;
    private final Abogado_Repository abogadoRepository;
    private final Agenda_Repository agendaRepository;
    private final TipoAgenda_Repository tipoAgendaRepository;
    private final VinculoCaso_Repository vinculoCasoRepository;
    private final HistorialCambio_Repository historialCambioRepository;
    private final SubtipoCaso_Repository subtipoCasoRepository;
    private final ContextoSeguridad contextoSeguridad;
    private final GuardaPermisosVinculo guardaPermisosVinculo;
    private final AuditoriaSeguridadService auditoriaService;
    private final PlazoFlujoDescartado_Repository plazoDescartadoRepository;
    private final NotificacionService notificacionService;

    public FlujoCasoServiceImpl(FlujoRama_Repository flujoRepository,
                                EtapaFlujo_Repository etapaRepository,
                                TransicionEtapa_Repository transicionRepository,
                                ChecklistEtapa_Repository checklistEtapaRepository,
                                PlazoEtapa_Repository plazoRepository,
                                CasoFlujo_Repository casoFlujoRepository,
                                CasoChecklist_Repository casoChecklistRepository,
                                Caso_Repository casoRepository,
                                Persona_Repository personaRepository,
                                Abogado_Repository abogadoRepository,
                                Agenda_Repository agendaRepository,
                                TipoAgenda_Repository tipoAgendaRepository,
                                VinculoCaso_Repository vinculoCasoRepository,
                                HistorialCambio_Repository historialCambioRepository,
                                SubtipoCaso_Repository subtipoCasoRepository,
                                ContextoSeguridad contextoSeguridad,
                                GuardaPermisosVinculo guardaPermisosVinculo,
                                AuditoriaSeguridadService auditoriaService,
                                PlazoFlujoDescartado_Repository plazoDescartadoRepository,
                                NotificacionService notificacionService) {
        this.flujoRepository = flujoRepository;
        this.etapaRepository = etapaRepository;
        this.transicionRepository = transicionRepository;
        this.checklistEtapaRepository = checklistEtapaRepository;
        this.plazoRepository = plazoRepository;
        this.casoFlujoRepository = casoFlujoRepository;
        this.casoChecklistRepository = casoChecklistRepository;
        this.casoRepository = casoRepository;
        this.personaRepository = personaRepository;
        this.abogadoRepository = abogadoRepository;
        this.agendaRepository = agendaRepository;
        this.tipoAgendaRepository = tipoAgendaRepository;
        this.vinculoCasoRepository = vinculoCasoRepository;
        this.historialCambioRepository = historialCambioRepository;
        this.subtipoCasoRepository = subtipoCasoRepository;
        this.contextoSeguridad = contextoSeguridad;
        this.guardaPermisosVinculo = guardaPermisosVinculo;
        this.auditoriaService = auditoriaService;
        this.plazoDescartadoRepository = plazoDescartadoRepository;
        this.notificacionService = notificacionService;
    }

    // ------------------------------------------------------------------
    // Resolución del flujo aplicable
    // ------------------------------------------------------------------

    @Override
    public Optional<FlujoRama> resolverFlujo(Integer idTipoCaso, Integer idSubtipo,
                                             Integer idFirma, LocalDate fecha) {
        if (idTipoCaso == null) {
            return Optional.empty();
        }
        LocalDate fechaEfectiva = fecha != null ? fecha : LocalDate.now(ZONA_BOGOTA);
        List<FlujoRama> candidatos = flujoRepository.findCandidatos(
                idTipoCaso, idSubtipo, idFirma, fechaEfectiva);
        return elegirCandidato(candidatos, idSubtipo);
    }

    /**
     * Preferencia entre candidatos ya filtrados por vigencia: copia de
     * la firma sobre global; flujo del subtipo exacto sobre general de
     * rama; a igualdad, vigencia_desde más reciente (versión normativa
     * nueva) y luego menor id (determinista).
     */
    static Optional<FlujoRama> elegirCandidato(List<FlujoRama> candidatos, Integer idSubtipo) {
        if (candidatos == null || candidatos.isEmpty()) {
            return Optional.empty();
        }
        Comparator<FlujoRama> preferencia = Comparator
                .comparing((FlujoRama f) -> f.getFirma() != null ? 0 : 1)
                .thenComparing(f -> esSubtipoExacto(f, idSubtipo) ? 0 : 1)
                .thenComparing(FlujoRama::getVigenciaDesde,
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(FlujoRama::getId,
                        Comparator.nullsLast(Comparator.naturalOrder()));
        return candidatos.stream().min(preferencia);
    }

    private static boolean esSubtipoExacto(FlujoRama flujo, Integer idSubtipo) {
        return idSubtipo != null && flujo.getSubtipoCaso() != null
                && idSubtipo.equals(flujo.getSubtipoCaso().getId());
    }

    @Override
    public FlujoResponseDTO flujoAplicable(Integer idTipoCaso, Integer idSubtipo, LocalDate fecha) {
        contextoSeguridad.exigirPersonalDeFirma();
        Validaciones.requerirId(idTipoCaso, "idTipoCaso");
        if (idSubtipo != null) {
            // Par tipo/subtipo incoherente: 404, no el general de otro tipo.
            boolean coherente = subtipoCasoRepository.findById(idSubtipo)
                    .map(subtipo -> subtipo.getTipoCaso() != null
                            && idTipoCaso.equals(subtipo.getTipoCaso().getId()))
                    .orElse(false);
            if (!coherente) {
                throw new EntityNotFoundException("Recurso no encontrado");
            }
        }
        Integer idFirma = contextoSeguridad.idFirmaAutenticada().orElse(null);
        FlujoRama flujo = resolverFlujo(idTipoCaso, idSubtipo, idFirma, fecha)
                .orElseThrow(() -> new EntityNotFoundException(
                        "No hay un flujo aplicable para ese tipo y subtipo de caso."));
        return aFlujoDTO(flujo);
    }

    // ------------------------------------------------------------------
    // Estado del flujo del caso
    // ------------------------------------------------------------------

    @Override
    public FlujoCasoResponseDTO obtenerFlujoCaso(Integer idCaso) {
        contextoSeguridad.verificarAccesoACaso(idCaso);
        Caso caso = cargarCaso(idCaso);
        return casoFlujoRepository.findByCaso_Id(idCaso)
                .map(cf -> construirDTO(caso, cf, null))
                .orElseGet(() -> new FlujoCasoResponseDTO(
                        false, null, null, List.of(), List.of(), List.of(), false, false));
    }

    @Override
    @Transactional
    public FlujoCasoResponseDTO asignarFlujo(Integer idCaso) {
        contextoSeguridad.verificarAccesoACaso(idCaso);
        contextoSeguridad.exigirAdminOPrincipalAutorizado(idCaso);
        Caso caso = cargarCaso(idCaso);
        if (!Boolean.TRUE.equals(caso.getActivo())) {
            throw new IllegalArgumentException("No se puede asignar flujo a un caso inactivo.");
        }
        if (casoFlujoRepository.existsByCaso_Id(idCaso)) {
            throw new IllegalStateException("El caso ya tiene un flujo asignado.");
        }
        FlujoRama flujo = resolverFlujoDeCaso(caso)
                .orElseThrow(() -> new EntityNotFoundException(
                        "No hay un flujo aplicable para la rama de este caso."));
        EtapaFlujo primera = primeraEtapa(flujo);
        Integer yo = contextoSeguridad.idPersonaAutenticada();
        CasoFlujo casoFlujo = new CasoFlujo();
        casoFlujo.setCaso(caso);
        casoFlujo.setFlujo(flujo);
        casoFlujo.setEtapaActual(primera);
        casoFlujo.setEntroEn(OffsetDateTime.now(ZONA_BOGOTA));
        casoFlujo.setAsignadoPor(personaRepository.findById(yo).orElse(null));
        casoFlujoRepository.save(casoFlujo);

        registrarHistorial(caso, yo, "Flujo asignado: «" + flujo.getNombre()
                + "», etapa inicial «" + primera.getNombre() + "».");
        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_FLUJO_ASIGNADO,
                "CASO", caso.getId(),
                caso.getFirma() != null ? caso.getFirma().getId() : null,
                "Flujo «" + flujo.getClave() + "» asignado, etapa «" + primera.getClave() + "»");
        crearPlazosAutomaticos(caso, casoFlujo, yo, true);
        return construirDTO(caso, casoFlujo, null);
    }

    @Override
    @Transactional
    public FlujoCasoResponseDTO cambiarEtapa(Integer idCaso, CambiarEtapaRequestDTO request) {
        Validaciones.requerirNoNulo(request, "request");
        Validaciones.requerirId(request.idEtapaDestino(), "idEtapaDestino");
        contextoSeguridad.verificarAccesoACaso(idCaso);
        contextoSeguridad.exigirAdminOPrincipalAutorizado(idCaso);
        Caso caso = cargarCaso(idCaso);
        CasoFlujo casoFlujo = casoFlujoRepository.findByCaso_Id(idCaso)
                .orElseThrow(() -> new IllegalStateException(
                        "El caso no tiene flujo asignado; asígnalo primero."));
        EtapaFlujo actual = casoFlujo.getEtapaActual();
        EtapaFlujo destino = etapaRepository.findById(request.idEtapaDestino())
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        if (destino.getFlujo() == null
                || !destino.getFlujo().getId().equals(casoFlujo.getFlujo().getId())) {
            throw new IllegalArgumentException(
                    "La etapa destino no pertenece al flujo de este caso.");
        }
        if (destino.getId().equals(actual.getId())) {
            throw new IllegalArgumentException("El caso ya está en esa etapa.");
        }
        boolean porTransicion = transicionRepository.findByEtapaOrigen_Id(actual.getId())
                .stream()
                .anyMatch(t -> t.getEtapaDestino() != null
                        && destino.getId().equals(t.getEtapaDestino().getId()));
        // Retroceso libre (corrección) solo a etapas del trámite, no a
        // salidas anticipadas: a una salida se llega por su transición.
        boolean esRetroceso = destino.getOrden() < actual.getOrden()
                && !Boolean.TRUE.equals(destino.getEsSalidaAnticipada());
        if (!porTransicion && !esRetroceso) {
            throw new IllegalArgumentException(
                    "No se puede pasar de «" + actual.getNombre() + "» a «"
                            + destino.getNombre() + "»: no es una transición del flujo.");
        }
        // Aviso, no bloqueo: el checklist sugerido de la etapa que se
        // deja puede ir incompleto y el avance procede igual.
        boolean checklistIncompleto = checklistIncompleto(caso, actual);

        Integer yo = contextoSeguridad.idPersonaAutenticada();
        casoFlujo.setEtapaActual(destino);
        casoFlujo.setEntroEn(OffsetDateTime.now(ZONA_BOGOTA));
        casoFlujo.setAsignadoPor(personaRepository.findById(yo).orElse(null));
        casoFlujoRepository.save(casoFlujo);

        registrarHistorial(caso, yo, "Etapa del flujo «" + casoFlujo.getFlujo().getNombre()
                + "»: «" + actual.getNombre() + "» → «" + destino.getNombre() + "»."
                + (checklistIncompleto
                        ? " (Checklist de la etapa anterior incompleto.)" : ""));
        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_ETAPA_CAMBIO,
                "CASO", caso.getId(),
                caso.getFirma() != null ? caso.getFirma().getId() : null,
                "Etapa «" + actual.getClave() + "» -> «" + destino.getClave()
                        + "» en flujo «" + casoFlujo.getFlujo().getClave() + "»");
        crearPlazosAutomaticos(caso, casoFlujo, yo, false);
        return construirDTO(caso, casoFlujo, checklistIncompleto);
    }

    @Override
    @Transactional
    public FlujoCasoResponseDTO marcarChecklist(Integer idCaso, Integer idItem,
                                                ChecklistCasoRequestDTO request) {
        Validaciones.requerirNoNulo(request, "request");
        Validaciones.requerirId(idItem, "idItem");
        if (request.hecho() == null) {
            throw new IllegalArgumentException("Debe indicar si el ítem está hecho.");
        }
        contextoSeguridad.verificarAccesoACaso(idCaso);
        guardaPermisosVinculo.exigirPuedeEditar(idCaso);
        Caso caso = cargarCaso(idCaso);
        CasoFlujo casoFlujo = casoFlujoRepository.findByCaso_Id(idCaso)
                .orElseThrow(() -> new IllegalStateException(
                        "El caso no tiene flujo asignado; asígnalo primero."));
        ChecklistEtapa item = checklistEtapaRepository.findById(idItem)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        if (item.getEtapa() == null || item.getEtapa().getFlujo() == null
                || !item.getEtapa().getFlujo().getId().equals(casoFlujo.getFlujo().getId())) {
            // Ítem de otro flujo: 404 neutro, como recurso ajeno.
            throw new EntityNotFoundException("Recurso no encontrado");
        }
        Integer yo = contextoSeguridad.idPersonaAutenticada();
        CasoChecklist marca = casoChecklistRepository
                .findByCaso_IdAndItem_Id(idCaso, idItem)
                .orElseGet(() -> {
                    CasoChecklist nueva = new CasoChecklist();
                    nueva.setCaso(caso);
                    nueva.setItem(item);
                    return nueva;
                });
        marca.setHecho(request.hecho());
        if (Boolean.TRUE.equals(request.hecho())) {
            marca.setHechoPor(personaRepository.findById(yo).orElse(null));
            marca.setHechoEn(OffsetDateTime.now(ZONA_BOGOTA));
        } else {
            marca.setHechoPor(null);
            marca.setHechoEn(null);
        }
        marca.setNota(request.nota());
        casoChecklistRepository.save(marca);
        return construirDTO(caso, casoFlujo, null);
    }

    // ------------------------------------------------------------------
    // Propuestas de plazos
    // ------------------------------------------------------------------

    @Override
    public List<FlujoCasoResponseDTO.PropuestaDTO> propuestas(Integer idCaso) {
        contextoSeguridad.verificarAccesoACaso(idCaso);
        Caso caso = cargarCaso(idCaso);
        return casoFlujoRepository.findByCaso_Id(idCaso)
                .map(cf -> propuestasDeEtapa(caso, cf))
                .orElseGet(List::of);
    }

    @Override
    @Transactional
    public List<AgendaResponseDTO> confirmarPropuestas(
            Integer idCaso, ConfirmarPropuestasRequestDTO request) {
        Validaciones.requerirNoNulo(request, "request");
        if (request.propuestas() == null || request.propuestas().isEmpty()) {
            throw new IllegalArgumentException("Debe confirmar al menos una propuesta.");
        }
        // OWASP: tope también en el servicio (el @Size del DTO solo actúa
        // si el controlador valida): sin tope, una petición creaba
        // agendas en masa.
        if (request.propuestas().size() > 50) {
            throw new IllegalArgumentException(
                    "No se pueden confirmar más de 50 propuestas por petición.");
        }
        contextoSeguridad.verificarAccesoACaso(idCaso);
        guardaPermisosVinculo.exigirPuedeAgendar(idCaso);
        Caso caso = cargarCaso(idCaso);
        CasoFlujo casoFlujo = casoFlujoRepository.findByCaso_Id(idCaso)
                .orElseThrow(() -> new IllegalStateException(
                        "El caso no tiene flujo asignado; asígnalo primero."));
        Abogado abogado = resolverAbogadoVencimientos(caso)
                .orElseThrow(() -> new IllegalArgumentException(
                        "No hay un abogado principal activo para agendar los vencimientos."));
        Tipo_Agenda tipoVencimiento = tipoAgendaVencimiento();

        List<AgendaResponseDTO> creadas = new java.util.ArrayList<>();
        java.util.Set<Integer> plazosConfirmados = new java.util.HashSet<>();
        for (ConfirmarPropuestasRequestDTO.Item item : request.propuestas()) {
            if (item.idPlazo() != null && !plazosConfirmados.add(item.idPlazo())) {
                throw new IllegalArgumentException(
                        "La propuesta " + item.idPlazo() + " viene duplicada.");
            }
            Validaciones.requerirId(item.idPlazo(), "idPlazo");
            if (item.fechaVencimiento() == null) {
                throw new IllegalArgumentException("Debe indicar la fecha de vencimiento.");
            }
            PlazoEtapa plazo = plazoRepository.findById(item.idPlazo())
                    .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
            // OWASP: solo plazos de la etapa ACTUAL del caso (las
            // propuestas que la UI ofrece son las de esa etapa). Antes
            // bastaba que el plazo fuera de cualquier etapa del flujo:
            // se podían agendar vencimientos de etapas futuras o ya
            // superadas. 404 neutro, como el plazo de otro flujo.
            if (plazo.getEtapa() == null || casoFlujo.getEtapaActual() == null
                    || !plazo.getEtapa().getId()
                            .equals(casoFlujo.getEtapaActual().getId())) {
                throw new EntityNotFoundException("Recurso no encontrado");
            }
            // Fase 2: sin duplicados. Si el plazo ya tiene agenda activa
            // en el caso (automática o confirmada antes) se devuelve esa
            // misma en vez de crear otra. Confirmar a mano un plazo
            // descartado lo revive: se quita el tombstone.
            Optional<Agenda> yaAgendada = agendaRepository
                    .findByCaso_IdAndIdPlazoEtapa(idCaso, plazo.getId()).stream()
                    .filter(a -> Boolean.TRUE.equals(a.getActiva()))
                    .findFirst();
            if (yaAgendada.isPresent()) {
                creadas.add(aAgendaDTO(yaAgendada.get()));
                continue;
            }
            plazoDescartadoRepository
                    .findByCaso_IdAndPlazoEtapa_Id(idCaso, plazo.getId())
                    .ifPresent(plazoDescartadoRepository::delete);
            Agenda agenda = crearAgendaVencimiento(caso, abogado, tipoVencimiento,
                    plazo, casoFlujo.getFlujo(), item.fechaVencimiento());
            creadas.add(aAgendaDTO(agenda));
        }
        registrarHistorial(caso, contextoSeguridad.idPersonaAutenticada(),
                "Vencimientos agendados desde el flujo: " + creadas.size()
                        + " agenda(s) para " + nombrePersona(abogado.getPersona()) + ".");
        return creadas;
    }

    // ------------------------------------------------------------------
    // Creación de caso: primera etapa + caducidad automática
    // ------------------------------------------------------------------

    @Override
    @Transactional
    public void asignarFlujoAlCrearCaso(Caso caso, Integer idPersonaCreador) {
        Optional<FlujoRama> flujo = resolverFlujoDeCaso(caso);
        if (flujo.isEmpty()) {
            return; // Sin flujo aplicable el caso se crea igual.
        }
        Optional<EtapaFlujo> primera = etapaRepository
                .findFirstByFlujo_IdOrderByOrdenAsc(flujo.get().getId());
        if (primera.isEmpty()) {
            return;
        }
        CasoFlujo casoFlujo = new CasoFlujo();
        casoFlujo.setCaso(caso);
        casoFlujo.setFlujo(flujo.get());
        casoFlujo.setEtapaActual(primera.get());
        casoFlujo.setEntroEn(OffsetDateTime.now(ZONA_BOGOTA));
        casoFlujo.setAsignadoPor(idPersonaCreador != null
                ? personaRepository.findById(idPersonaCreador).orElse(null) : null);
        casoFlujoRepository.save(casoFlujo);
        crearPlazosAutomaticos(caso, casoFlujo, idPersonaCreador, true);
    }

    // ------------------------------------------------------------------
    // Fechas disparadoras (fase 2)
    // ------------------------------------------------------------------

    @Override
    @Transactional
    public FlujoCasoResponseDTO registrarFechas(Integer idCaso,
                                                FechasCasoRequestDTO request) {
        Validaciones.requerirNoNulo(request, "request");
        contextoSeguridad.verificarAccesoACaso(idCaso);
        guardaPermisosVinculo.exigirPuedeEditar(idCaso);
        Caso caso = cargarCaso(idCaso);
        if (!Boolean.TRUE.equals(caso.getActivo())) {
            throw new IllegalArgumentException(
                    "No se pueden registrar fechas en un caso inactivo.");
        }
        List<String> cambios = new ArrayList<>();
        if (request.fechaHecho() != null
                && !request.fechaHecho().equals(caso.getFechaHecho())) {
            caso.setFechaHecho(request.fechaHecho());
            cambios.add("hecho " + request.fechaHecho());
        }
        if (request.fechaNotificacion() != null
                && !request.fechaNotificacion().equals(caso.getFechaNotificacion())) {
            caso.setFechaNotificacion(request.fechaNotificacion());
            cambios.add("notificación " + request.fechaNotificacion());
        }
        if (request.fechaAudiencia() != null
                && !request.fechaAudiencia().equals(caso.getFechaAudiencia())) {
            caso.setFechaAudiencia(request.fechaAudiencia());
            cambios.add("audiencia " + request.fechaAudiencia());
        }
        if (request.fechaEjecutoria() != null
                && !request.fechaEjecutoria().equals(caso.getFechaEjecutoria())) {
            caso.setFechaEjecutoria(request.fechaEjecutoria());
            cambios.add("ejecutoria " + request.fechaEjecutoria());
        }
        Integer yo = contextoSeguridad.idPersonaAutenticada();
        if (!cambios.isEmpty()) {
            casoRepository.save(caso);
            registrarHistorial(caso, yo, "Fechas del flujo actualizadas: "
                    + String.join(", ", cambios) + ".");
        }
        Optional<CasoFlujo> casoFlujo = casoFlujoRepository.findByCaso_Id(idCaso);
        if (casoFlujo.isEmpty()) {
            return new FlujoCasoResponseDTO(
                    false, null, null, List.of(), List.of(), List.of(), false, false);
        }
        // Con caducidad de todo el flujo: registrar el hecho/notificación
        // temprano agenda la caducidad aunque su etapa aún no sea la actual.
        crearPlazosAutomaticos(caso, casoFlujo.get(), yo, true);
        return construirDTO(caso, casoFlujo.get(), null);
    }

    @Override
    @Transactional
    public void alActualizarFechasCaso(Caso caso, Integer idPersonaActor) {
        try {
            casoFlujoRepository.findByCaso_Id(caso.getId())
                    .ifPresent(cf -> crearPlazosAutomaticos(
                            caso, cf, idPersonaActor, true));
        } catch (RuntimeException e) {
            log.warn("Caso {}: no se pudieron crear plazos automáticos tras "
                    + "actualizar fechas: {}", caso.getId(), e.getMessage());
        }
    }

    @Override
    @Transactional
    public void alAutorizarPrincipal(Caso caso, Integer idPersonaActor) {
        try {
            casoFlujoRepository.findByCaso_Id(caso.getId())
                    .ifPresent(cf -> crearPlazosAutomaticos(
                            caso, cf, idPersonaActor, true));
        } catch (RuntimeException e) {
            log.warn("Caso {}: no se pudieron crear plazos automáticos tras "
                    + "autorizar al Principal: {}", caso.getId(), e.getMessage());
        }
    }

    // ------------------------------------------------------------------
    // Motor de plazos automáticos (fase 2)
    // ------------------------------------------------------------------

    /**
     * Crea como agendas los plazos plantilla calculables de la etapa
     * actual (ENTRADA_ETAPA y eventos cuya fecha disparadora ya esté en
     * el caso) y, si {@code incluirCaducidadTodoFlujo}, también los de
     * caducidad/prescripción de todo el flujo fechables (la caducidad
     * no espera a llegar a su etapa). Reglas:
     *
     * <ul>
     *   <li>Interruptor de la firma apagado: no crea nada (propuestas
     *       de fase 1).</li>
     *   <li>Sin duplicados: plazo con agenda (activa o inactiva) en el
     *       caso o con tombstone de descartado no se recrea.</li>
     *   <li>La agenda nace a nombre del Principal autorizado (o de
     *       quien actúa si no hay Principal abogado activo) y se avisa
     *       al Principal por notificación en app tras el commit.</li>
     *   <li>Best-effort: si falta abogado o tipo de agenda se registra
     *       en log y la operación principal (avanzar, asignar, crear)
     *       sigue; la propuesta queda visible para confirmarla a mano.</li>
     * </ul>
     */
    private List<Agenda> crearPlazosAutomaticos(Caso caso, CasoFlujo casoFlujo,
                                                Integer idPersonaActor,
                                                boolean incluirCaducidadTodoFlujo) {
        try {
            if (caso.getFirma() != null
                    && Boolean.FALSE.equals(caso.getFirma().getCrearPlazosAutomaticos())) {
                return List.of();
            }
            List<PlazoEtapa> porCrear = plazosPendientes(
                    caso, casoFlujo, incluirCaducidadTodoFlujo);
            if (porCrear.isEmpty()) {
                return List.of();
            }
            Optional<Abogado> abogado = resolverAbogadoVencimientos(caso, idPersonaActor);
            if (abogado.isEmpty()) {
                log.warn("Caso {}: plazos automáticos sin crear, no hay abogado "
                        + "principal activo de la firma.", caso.getId());
                return List.of();
            }
            Tipo_Agenda tipo = tipoAgendaVencimiento();
            List<Agenda> creadas = new ArrayList<>();
            for (PlazoEtapa plazo : porCrear) {
                creadas.add(crearAgendaVencimiento(caso, abogado.get(), tipo,
                        plazo, casoFlujo.getFlujo(),
                        fechaSugerida(plazo, caso, casoFlujo)));
            }
            Integer idHistorial = idPersonaActor != null ? idPersonaActor
                    : abogado.get().getPersona() != null
                            ? abogado.get().getPersona().getId() : null;
            if (idHistorial != null) {
                try {
                    registrarHistorial(caso, idHistorial,
                            "Vencimientos automáticos del flujo creados: "
                                    + creadas.size() + " agenda(s) para "
                                    + nombrePersona(abogado.get().getPersona()) + " ("
                                    + String.join("; ", porCrear.stream()
                                            .map(PlazoEtapa::getNombre).toList())
                                    + ").");
                } catch (RuntimeException e) {
                    // El historial no debe impedir el aviso al Principal:
                    // las agendas ya están creadas.
                    log.warn("Caso {}: historial de plazos automáticos no "
                            + "registrado: {}", caso.getId(), e.getMessage());
                }
            }
            notificarPlazosCreados(caso, abogado.get(), porCrear, creadas);
            return creadas;
        } catch (RuntimeException e) {
            log.warn("Caso {}: no se pudieron crear los plazos automáticos: {}",
                    caso.getId(), e.getMessage());
            return List.of();
        }
    }

    /**
     * Plazos plantilla calculables aún sin agenda ni tombstone: los de
     * la etapa actual y, si se pide, la caducidad de todo el flujo.
     * Misma selección que crea el motor automático; también alimenta
     * el aviso «plazos pendientes sin Principal» del DTO.
     */
    private List<PlazoEtapa> plazosPendientes(Caso caso, CasoFlujo casoFlujo,
                                              boolean incluirCaducidadTodoFlujo) {
        Map<Integer, PlazoEtapa> candidatos = new LinkedHashMap<>();
        for (PlazoEtapa plazo : plazoRepository
                .findByEtapa_IdOrderByIdAsc(casoFlujo.getEtapaActual().getId())) {
            if (fechaSugerida(plazo, caso, casoFlujo) != null) {
                candidatos.put(plazo.getId(), plazo);
            }
        }
        if (incluirCaducidadTodoFlujo) {
            for (PlazoEtapa plazo : plazoRepository
                    .findByEtapa_Flujo_IdAndEsCaducidadTrueOrderByIdAsc(
                            casoFlujo.getFlujo().getId())) {
                if (fechaSugerida(plazo, caso, casoFlujo) != null) {
                    candidatos.putIfAbsent(plazo.getId(), plazo);
                }
            }
        }
        return candidatos.values().stream()
                .filter(plazo -> agendaRepository
                        .findByCaso_IdAndIdPlazoEtapa(caso.getId(), plazo.getId())
                        .isEmpty())
                .filter(plazo -> !plazoDescartadoRepository
                        .existsByCaso_IdAndPlazoEtapa_Id(caso.getId(), plazo.getId()))
                .toList();
    }

    /**
     * Hay plazos automáticos calculables sin agendar y el caso no
     * tiene abogado Principal autorizado que los reciba (típico: lo
     * creó el administrador). Con el interruptor de la firma apagado
     * no hay pendientes automáticos: todo es propuesta manual.
     */
    private boolean plazosPendientesSinPrincipal(Caso caso, CasoFlujo casoFlujo) {
        if (caso.getFirma() != null
                && Boolean.FALSE.equals(caso.getFirma().getCrearPlazosAutomaticos())) {
            return false;
        }
        if (principalAbogadoActivo(caso).isPresent()) {
            return false;
        }
        return !plazosPendientes(caso, casoFlujo, true).isEmpty();
    }

    /** Principal autorizado del caso que además es abogado activo de la firma. */
    private Optional<Abogado> principalAbogadoActivo(Caso caso) {
        for (Vinculo_Caso principal : vinculoCasoRepository.findPrincipalesDelCaso(
                caso.getId(), EstadoVinculo.AUTORIZADO,
                VinculoCaso_Repository.VINCULO_PRINCIPAL)) {
            if (principal.getPersonaFirma() != null) {
                Optional<Abogado> abogado = abogadoActivoDePersona(
                        principal.getPersonaFirma().getId(), caso);
                if (abogado.isPresent()) {
                    return abogado;
                }
            }
        }
        return Optional.empty();
    }

    /**
     * Aviso en app al Principal (persona del abogado que recibió las
     * agendas) de los vencimientos automáticos creados. Tras el commit,
     * como la notificación de documento generado: dentro de la
     * transacción quedaría confirmada aunque la operación revirtiera.
     */
    private void notificarPlazosCreados(Caso caso, Abogado abogado,
                                        List<PlazoEtapa> plazos, List<Agenda> agendas) {
        if (abogado.getPersona() == null) {
            return;
        }
        Integer idPrincipal = abogado.getPersona().getId();
        DateTimeFormatter formato = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        StringBuilder detalle = new StringBuilder();
        for (int i = 0; i < plazos.size(); i++) {
            if (detalle.length() > 0) {
                detalle.append("; ");
            }
            detalle.append(plazos.get(i).getNombre())
                    .append(" vence el ")
                    .append(formato.format(agendas.get(i).getFechaExp()));
        }
        String titulo = "Vencimientos automáticos en el caso «"
                + (caso.getTitulo() != null ? caso.getTitulo() : "sin título") + "»";
        String mensaje = "El flujo del caso agendó " + agendas.size()
                + " vencimiento(s): " + detalle + ".";
        Runnable notificar = () -> {
            try {
                notificacionService.notificar(idPrincipal,
                        NotificacionService.TIPO_PLAZO_FLUJO_CREADO,
                        titulo.length() > 200 ? titulo.substring(0, 200) : titulo,
                        mensaje.length() > 2000 ? mensaje.substring(0, 2000) : mensaje,
                        caso.getId());
            } catch (RuntimeException e) {
                log.warn("No se pudo notificar plazos automáticos del caso {}: {}",
                        caso.getId(), e.getMessage());
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            notificar.run();
                        }
                    });
        } else {
            notificar.run();
        }
    }

    // ------------------------------------------------------------------
    // Construcción de DTOs y propuestas
    // ------------------------------------------------------------------

    private FlujoCasoResponseDTO construirDTO(Caso caso, CasoFlujo casoFlujo,
                                              Boolean checklistIncompletoForzado) {
        EtapaFlujo actual = casoFlujo.getEtapaActual();
        List<FlujoCasoResponseDTO.ChecklistItemDTO> checklist =
                checklistDeEtapa(caso, actual);
        boolean incompleto = checklistIncompletoForzado != null
                ? checklistIncompletoForzado
                : checklist.stream().anyMatch(i -> Boolean.TRUE.equals(i.sugerido()) && !i.hecho());
        List<FlujoCasoResponseDTO.TransicionDTO> transiciones =
                transicionRepository.findByEtapaOrigen_Id(actual.getId()).stream()
                        .map(t -> new FlujoCasoResponseDTO.TransicionDTO(
                                t.getEtapaDestino().getId(),
                                t.getEtapaDestino().getNombre(),
                                t.getTipo() != null ? t.getTipo().name() : null))
                        .toList();
        return new FlujoCasoResponseDTO(
                true,
                aFlujoDTO(casoFlujo.getFlujo()),
                aEtapaDTO(actual),
                checklist,
                transiciones,
                propuestasDeEtapa(caso, casoFlujo),
                incompleto,
                plazosPendientesSinPrincipal(caso, casoFlujo));
    }

    private List<FlujoCasoResponseDTO.ChecklistItemDTO> checklistDeEtapa(Caso caso, EtapaFlujo etapa) {
        List<ChecklistEtapa> items = checklistEtapaRepository
                .findByEtapa_IdOrderByOrdenAsc(etapa.getId());
        if (items.isEmpty()) {
            return List.of();
        }
        Map<Integer, CasoChecklist> marcas = casoChecklistRepository
                .findByCaso_IdAndItem_IdIn(caso.getId(),
                        items.stream().map(ChecklistEtapa::getId).toList())
                .stream()
                .collect(Collectors.toMap(m -> m.getItem().getId(), Function.identity(),
                        (primera, segunda) -> primera));
        return items.stream().map(item -> {
            CasoChecklist marca = marcas.get(item.getId());
            boolean hecho = marca != null && Boolean.TRUE.equals(marca.getHecho());
            return new FlujoCasoResponseDTO.ChecklistItemDTO(
                    item.getId(), item.getTexto(),
                    item.getTipo() != null ? item.getTipo().name() : null,
                    item.getSugerido(), hecho,
                    hecho && marca.getHechoPor() != null
                            ? nombrePersona(marca.getHechoPor()) : null,
                    hecho && marca.getHechoEn() != null
                            ? marca.getHechoEn().atZoneSameInstant(ZONA_BOGOTA).toLocalDateTime()
                            : null,
                    marca != null ? marca.getNota() : null);
        }).toList();
    }

    private boolean checklistIncompleto(Caso caso, EtapaFlujo etapa) {
        return checklistDeEtapa(caso, etapa).stream()
                .anyMatch(i -> Boolean.TRUE.equals(i.sugerido()) && !i.hecho());
    }

    private List<FlujoCasoResponseDTO.PropuestaDTO> propuestasDeEtapa(Caso caso, CasoFlujo casoFlujo) {
        return plazoRepository.findByEtapa_IdOrderByIdAsc(casoFlujo.getEtapaActual().getId())
                .stream()
                .map(plazo -> new FlujoCasoResponseDTO.PropuestaDTO(
                        plazo.getId(), plazo.getNombre(), plazo.getCantidad(),
                        plazo.getTipoTermino() != null ? plazo.getTipoTermino().name() : null,
                        plazo.getEvento() != null ? plazo.getEvento().name() : null,
                        plazo.getEsCaducidad(),
                        fechaSugerida(plazo, caso, casoFlujo),
                        plazo.getDescripcion(),
                        agendaRepository
                                .findByCaso_IdAndIdPlazoEtapa(caso.getId(), plazo.getId())
                                .stream()
                                .anyMatch(a -> Boolean.TRUE.equals(a.getActiva())),
                        plazoDescartadoRepository.existsByCaso_IdAndPlazoEtapa_Id(
                                caso.getId(), plazo.getId())))
                .toList();
    }

    /**
     * Fecha sugerida de una propuesta: ENTRADA_ETAPA desde entro_en y
     * HECHO/NOTIFICACION/AUDIENCIA/EJECUTORIA desde las fechas del caso
     * (V18); MANUAL o fecha sin registrar no se pueden fechar (null).
     * En términos de días vence a las 17:00; en HORAS, a la hora exacta
     * (si el evento solo trae fecha, se toma 00:00: conservador, vence
     * antes).
     */
    private LocalDateTime fechaSugerida(PlazoEtapa plazo, Caso caso, CasoFlujo casoFlujo) {
        if (plazo.getCantidad() == null || plazo.getEvento() == null
                || plazo.getTipoTermino() == null) {
            return null;
        }
        return switch (plazo.getEvento()) {
            case ENTRADA_ETAPA -> {
                LocalDateTime entrada = casoFlujo.getEntroEn()
                        .atZoneSameInstant(ZONA_BOGOTA).toLocalDateTime();
                yield plazo.getTipoTermino() == com.example.lexcloud.entidades.TipoTermino.HORAS
                        ? CalculadorPlazos.calcular(entrada, plazo.getCantidad(), plazo.getTipoTermino())
                        : vencimientoDesdeFecha(entrada.toLocalDate(),
                                plazo.getCantidad(), plazo.getTipoTermino());
            }
            case HECHO, NOTIFICACION, AUDIENCIA, EJECUTORIA -> {
                LocalDate fechaEvento = switch (plazo.getEvento()) {
                    case HECHO -> caso.getFechaHecho();
                    case NOTIFICACION -> caso.getFechaNotificacion();
                    case AUDIENCIA -> caso.getFechaAudiencia();
                    default -> caso.getFechaEjecutoria();
                };
                yield fechaEvento != null
                        ? vencimientoDesdeFecha(fechaEvento,
                                plazo.getCantidad(), plazo.getTipoTermino())
                        : null;
            }
            case MANUAL -> null;
        };
    }

    private LocalDateTime vencimientoDesdeFecha(LocalDate fechaEvento, int cantidad,
                                                com.example.lexcloud.entidades.TipoTermino tipo) {
        if (tipo == com.example.lexcloud.entidades.TipoTermino.HORAS) {
            return CalculadorPlazos.calcular(
                    fechaEvento.atStartOfDay(), cantidad, tipo);
        }
        return CalculadorPlazos.calcular(fechaEvento, cantidad, tipo)
                .atTime(HORA_VENCIMIENTO);
    }

    private FlujoResponseDTO aFlujoDTO(FlujoRama flujo) {
        List<FlujoResponseDTO.EtapaDTO> etapas = etapaRepository
                .findByFlujo_IdOrderByOrdenAsc(flujo.getId()).stream()
                .map(this::aEtapaDTO)
                .toList();
        return new FlujoResponseDTO(flujo.getId(), flujo.getClave(), flujo.getNombre(),
                flujo.getVersionNormativa(), etapas);
    }

    private FlujoResponseDTO.EtapaDTO aEtapaDTO(EtapaFlujo etapa) {
        return new FlujoResponseDTO.EtapaDTO(etapa.getId(), etapa.getClave(),
                etapa.getNombre(), etapa.getOrden(), etapa.getEsTerminal(),
                etapa.getEsSalidaAnticipada());
    }

    // ------------------------------------------------------------------
    // Agendas de vencimiento
    // ------------------------------------------------------------------

    private Agenda crearAgendaVencimiento(Caso caso, Abogado abogado, Tipo_Agenda tipo,
                                          PlazoEtapa plazo, FlujoRama flujo,
                                          LocalDateTime vencimiento) {
        Agenda agenda = new Agenda();
        agenda.setActiva(true);
        agenda.setDescripcion("Vencimiento: " + plazo.getNombre()
                + " — " + flujo.getNombre()
                + (plazo.getEtapa() != null ? " / " + plazo.getEtapa().getNombre() : "")
                + (plazo.getDescripcion() != null ? ". " + plazo.getDescripcion() : ""));
        agenda.setFechaExp(vencimiento);
        agenda.setOrigen("FLUJO");
        agenda.setIdPlazoEtapa(plazo.getId());
        agenda.setAbogado(abogado);
        agenda.setTipo_Agenda(tipo);
        agenda.setCaso(caso);
        return agendaRepository.save(agenda);
    }

    private AgendaResponseDTO aAgendaDTO(Agenda agenda) {
        return new AgendaResponseDTO(
                agenda.getId(),
                agenda.getTipo_Agenda() != null ? agenda.getTipo_Agenda().getId() : null,
                agenda.getTipo_Agenda() != null ? agenda.getTipo_Agenda().getNombre() : null,
                agenda.getActiva(),
                agenda.getAbogado() != null ? agenda.getAbogado().getId() : null,
                agenda.getAbogado() != null ? nombrePersona(agenda.getAbogado().getPersona()) : null,
                agenda.getCaso() != null ? agenda.getCaso().getId() : null,
                agenda.getCaso() != null ? agenda.getCaso().getTitulo() : null,
                agenda.getDescripcion(),
                agenda.getFechaExp(),
                agenda.getOrigen(),
                agenda.getIdPlazoEtapa());
    }

    private Tipo_Agenda tipoAgendaVencimiento() {
        return tipoAgendaRepository.findByNombre(TIPO_AGENDA_VENCIMIENTO)
                .orElseThrow(() -> new IllegalStateException(
                        "Falta el tipo de agenda «Vencimiento» (migración V16)."));
    }

    /**
     * Abogado que recibe los vencimientos: el Principal autorizado del
     * caso si es abogado activo de la firma; si no, quien confirma si
     * es abogado activo de la firma.
     */
    private Optional<Abogado> resolverAbogadoVencimientos(Caso caso) {
        return resolverAbogadoVencimientos(caso, null);
    }

    /**
     * Igual, pero el respaldo es la persona indicada (el creador del
     * caso o quien movió la etapa) en vez de leer la sesión: al crear
     * el caso el vínculo Principal ya existe, pero si el creador no
     * quedó como Principal abogado activo, él recibe los vencimientos.
     */
    private Optional<Abogado> resolverAbogadoVencimientos(Caso caso,
                                                          Integer idPersonaRespaldo) {
        Optional<Abogado> principal = principalAbogadoActivo(caso);
        if (principal.isPresent()) {
            return principal;
        }
        Integer respaldo = idPersonaRespaldo != null ? idPersonaRespaldo
                : contextoSeguridad.idPersonaAutenticada();
        return abogadoActivoDePersona(respaldo, caso);
    }

    private Optional<Abogado> abogadoActivoDePersona(Integer idPersona, Caso caso) {
        return abogadoRepository.findByPersonaIdActivo(idPersona)
                .filter(abogado -> caso.getFirma() == null || abogado.getFirma() == null
                        || caso.getFirma().getId().equals(abogado.getFirma().getId()));
    }

    // ------------------------------------------------------------------
    // Utilidades
    // ------------------------------------------------------------------

    private Optional<FlujoRama> resolverFlujoDeCaso(Caso caso) {
        if (caso.getSubtipo_Caso() == null || caso.getSubtipo_Caso().getTipoCaso() == null) {
            return Optional.empty();
        }
        return resolverFlujo(
                caso.getSubtipo_Caso().getTipoCaso().getId(),
                caso.getSubtipo_Caso().getId(),
                caso.getFirma() != null ? caso.getFirma().getId() : null,
                caso.getFecha_Inicio());
    }

    private EtapaFlujo primeraEtapa(FlujoRama flujo) {
        return etapaRepository.findFirstByFlujo_IdOrderByOrdenAsc(flujo.getId())
                .orElseThrow(() -> new IllegalStateException(
                        "El flujo «" + flujo.getNombre() + "» no tiene etapas."));
    }

    private Caso cargarCaso(Integer idCaso) {
        return casoRepository.findById(idCaso)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
    }

    private void registrarHistorial(Caso caso, Integer idPersona, String descripcion) {
        Persona persona = personaRepository.findById(idPersona)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        Historial_Cambio historial = new Historial_Cambio();
        historial.setCaso(caso);
        historial.setPersona(persona);
        historial.setDescripcion(descripcion);
        historial.setFecha(LocalDate.now(ZONA_BOGOTA));
        historialCambioRepository.save(historial);
    }

    private static String nombrePersona(Persona persona) {
        if (persona == null) {
            return null;
        }
        String nombre = persona.getNombre() != null ? persona.getNombre().trim() : "";
        String apellido = persona.getApellido() != null ? persona.getApellido().trim() : "";
        return (nombre + " " + apellido).trim();
    }
}
