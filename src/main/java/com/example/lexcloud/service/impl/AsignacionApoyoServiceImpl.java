package com.example.lexcloud.service.impl;

import com.example.lexcloud.dto.request.AplicarCasosApoyoRequestDTO;
import com.example.lexcloud.dto.request.AsignacionApoyoRequestDTO;
import com.example.lexcloud.dto.response.AplicarCasosApoyoResponseDTO;
import com.example.lexcloud.dto.response.AsignacionApoyoResponseDTO;
import com.example.lexcloud.entidades.Abogado;
import com.example.lexcloud.entidades.AsignacionApoyo;
import com.example.lexcloud.entidades.Caso;
import com.example.lexcloud.entidades.Estado;
import com.example.lexcloud.entidades.EstadoVinculo;
import com.example.lexcloud.entidades.Persona;
import com.example.lexcloud.entidades.Vinculo;
import com.example.lexcloud.entidades.Vinculo_Caso;
import com.example.lexcloud.repositorios.Abogado_Repository;
import com.example.lexcloud.repositorios.AsignacionApoyo_Repository;
import com.example.lexcloud.repositorios.Persona_Repository;
import com.example.lexcloud.repositorios.VinculoCaso_Repository;
import com.example.lexcloud.repositorios.Vinculo_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import com.example.lexcloud.service.AsignacionApoyoService;
import com.example.lexcloud.service.AuditoriaSeguridadService;
import com.example.lexcloud.service.HistorialCambioService;
import com.example.lexcloud.service.NotificacionService;
import com.example.lexcloud.util.Validaciones;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class AsignacionApoyoServiceImpl implements AsignacionApoyoService {

    private static final Logger log = LoggerFactory.getLogger(AsignacionApoyoServiceImpl.class);

    // Acciones de auditoría (VARCHAR(60), fail-closed: misma transacción
    // que la operación; sin constancia no hay asignación).
    static final String ACCION_ASIGNACION_APOYO_CREADA = "ASIGNACION_APOYO_CREADA";
    static final String ACCION_ASIGNACION_APOYO_DESACTIVADA = "ASIGNACION_APOYO_DESACTIVADA";
    static final String ACCION_ASIGNACION_APOYO_APLICADA = "ASIGNACION_APOYO_APLICADA_CASOS";

    /** Nombre del tipo de vínculo que crea aplicar-casos (sembrado por V15). */
    private static final String VINCULO_APOYO = "Apoyo";

    /**
     * Estados terminales de un caso: mismo criterio A4 de
     * CasoServiceImpl.ESTADOS_TERMINALES (duplicado a propósito para no
     * crear dependencia entre servicios, como NOMBRE_SIN_VINCULO allí).
     * ACTIVOS = casos del abogado menos estos estados.
     */
    private static final Set<String> ESTADOS_TERMINALES = Set.of(
            "TERMINADO", "CERRADO", "FINALIZADO", "ARCHIVADO");

    /** Alcances de aplicar-casos. */
    private enum Alcance { TODOS, ACTIVOS, NINGUNO }

    private final AsignacionApoyo_Repository asignacionRepository;
    private final Persona_Repository personaRepository;
    private final Abogado_Repository abogadoRepository;
    private final VinculoCaso_Repository vinculoCasoRepository;
    private final Vinculo_Repository vinculoRepository;
    private final ContextoSeguridad contextoSeguridad;
    private final AuditoriaSeguridadService auditoriaService;
    private final NotificacionService notificacionService;
    private final HistorialCambioService historialCambioService;

    public AsignacionApoyoServiceImpl(AsignacionApoyo_Repository asignacionRepository,
                                      Persona_Repository personaRepository,
                                      Abogado_Repository abogadoRepository,
                                      VinculoCaso_Repository vinculoCasoRepository,
                                      Vinculo_Repository vinculoRepository,
                                      ContextoSeguridad contextoSeguridad,
                                      AuditoriaSeguridadService auditoriaService,
                                      NotificacionService notificacionService,
                                      HistorialCambioService historialCambioService) {
        this.asignacionRepository = asignacionRepository;
        this.personaRepository = personaRepository;
        this.abogadoRepository = abogadoRepository;
        this.vinculoCasoRepository = vinculoCasoRepository;
        this.vinculoRepository = vinculoRepository;
        this.contextoSeguridad = contextoSeguridad;
        this.auditoriaService = auditoriaService;
        this.notificacionService = notificacionService;
        this.historialCambioService = historialCambioService;
    }

    @Override
    @Transactional
    public AsignacionApoyoResponseDTO crear(AsignacionApoyoRequestDTO request) {
        Validaciones.requerirNoNulo(request, "request");
        Validaciones.requerirId(request.idPersonaApoyo(), "idPersonaApoyo");
        Validaciones.requerirId(request.idAbogado(), "idAbogado");
        contextoSeguridad.exigirPersonalDeFirma();
        // Solo admin (de la firma destino, verificado abajo) o súper
        // admin. El 403 por rol va ANTES de cargar nada: no es oráculo.
        if (!contextoSeguridad.esAdmin()) {
            throw new SecurityException(
                    "Solo un administrador puede crear asignaciones de apoyo.");
        }

        Abogado abogado = abogadoRepository.findById(request.idAbogado())
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        // Admin de OTRA firma: 404 neutro (verificarAccesoAAbogado);
        // súper admin y admin bootstrap pasan como en el resto.
        contextoSeguridad.verificarAccesoAAbogado(abogado);
        if (abogado.getFirma() == null || contextoSeguridad.esFirmaSistema(abogado.getFirma())) {
            throw new IllegalArgumentException("El abogado no pertenece a una firma operativa.");
        }
        Integer idFirma = abogado.getFirma().getId();
        if (!Boolean.TRUE.equals(abogado.getActivo())
                || abogado.getPersona() == null
                || !Boolean.TRUE.equals(abogado.getPersona().getActivo())) {
            throw new IllegalArgumentException("El abogado apoyado no está activo.");
        }

        Persona apoyo = personaRepository.findById(request.idPersonaApoyo())
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        if (!Boolean.TRUE.equals(apoyo.getActivo())) {
            throw new IllegalArgumentException("La persona de apoyo no está activa.");
        }
        String rolApoyo = apoyo.getRol() != null ? apoyo.getRol().getNombre() : null;
        if (rolApoyo == null
                || !("SECRETARIA".equalsIgnoreCase(rolApoyo.trim())
                        || "ABOGADO".equalsIgnoreCase(rolApoyo.trim()))) {
            throw new IllegalArgumentException(
                    "La persona de apoyo debe ser SECRETARIA o ABOGADO de la firma.");
        }
        // Misma firma que el abogado destino (resuelta como en el resto:
        // abogado activo manda, si no personas.id_firma).
        Optional<Integer> firmaApoyo = contextoSeguridad.resolverIdFirmaDePersona(apoyo.getId());
        if (firmaApoyo.isEmpty() || !idFirma.equals(firmaApoyo.get())) {
            throw new IllegalArgumentException(
                    "La persona de apoyo no pertenece a la firma del abogado.");
        }
        if (apoyo.getId().equals(abogado.getPersona().getId())) {
            throw new IllegalArgumentException(
                    "Nadie puede asignarse como apoyo de sí mismo.");
        }
        if (asignacionRepository.existsByPersonaApoyo_IdAndAbogado_IdAndActivoTrue(
                apoyo.getId(), abogado.getId())) {
            throw new IllegalStateException(
                    "Ya existe una asignación de apoyo activa entre esta persona y este abogado.");
        }

        AsignacionApoyo asignacion = new AsignacionApoyo();
        asignacion.setPersonaApoyo(apoyo);
        asignacion.setAbogado(abogado);
        asignacion.setFirma(abogado.getFirma());
        asignacion.setActivo(true);
        asignacion.setCreadoEn(LocalDateTime.now());
        AsignacionApoyo guardada;
        try {
            guardada = asignacionRepository.save(asignacion);
        } catch (DataIntegrityViolationException ex) {
            // Carrera contra el índice único parcial de activa.
            throw new IllegalStateException(
                    "Ya existe una asignación de apoyo activa entre esta persona y este abogado.", ex);
        }

        String nombreApoyo = nombreCompleto(apoyo);
        String nombreAbogado = nombreCompleto(abogado.getPersona());
        auditoriaService.registrar(ACCION_ASIGNACION_APOYO_CREADA,
                "ASIGNACION_APOYO", guardada.getId(), idFirma,
                "Asignación de apoyo creada: persona " + apoyo.getId()
                        + " (" + rolApoyo.trim().toUpperCase(Locale.ROOT) + ") apoya al abogado "
                        + abogado.getId() + " (persona " + abogado.getPersona().getId() + ").");
        // Best-effort tras el commit: la notificación (REQUIRES_NEW) no
        // debe quedar confirmada si la creación revierte después.
        Integer idPersonaAbogado = abogado.getPersona().getId();
        notificarTrasCommit(() -> {
            notificar(idPersonaAbogado, "Nueva persona de apoyo",
                    "Se te asignó a " + nombreApoyo
                            + " como apoyo. Decide a qué casos darle acceso.");
            notificar(apoyo.getId(), "Asignación de apoyo",
                    "Se te asignó como apoyo de " + nombreAbogado
                            + ". Recibirás acceso a los casos que decida compartir contigo.");
        });
        return aResponse(guardada);
    }

    @Override
    @Transactional
    public void desactivar(Integer id) {
        Validaciones.requerirId(id, "id");
        contextoSeguridad.exigirPersonalDeFirma();
        if (!contextoSeguridad.esAdmin()) {
            throw new SecurityException(
                    "Solo un administrador puede desactivar asignaciones de apoyo.");
        }
        AsignacionApoyo asignacion = asignacionRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        // Admin de otra firma: 404 neutro, como en crear.
        contextoSeguridad.verificarAccesoAAbogado(asignacion.getAbogado());
        if (!Boolean.TRUE.equals(asignacion.getActivo())) {
            throw new IllegalStateException("La asignación de apoyo ya está desactivada.");
        }
        // Desactivar NO quita los vínculos ya creados (decisión V15: se
        // retiran a mano desde el caso, para no cortar acceso sin aviso).
        asignacion.setActivo(false);
        asignacion.setDesactivadoEn(LocalDateTime.now());
        asignacionRepository.save(asignacion);

        String nombreApoyo = nombreCompleto(asignacion.getPersonaApoyo());
        String nombreAbogado = nombreCompleto(asignacion.getAbogado().getPersona());
        auditoriaService.registrar(ACCION_ASIGNACION_APOYO_DESACTIVADA,
                "ASIGNACION_APOYO", asignacion.getId(),
                asignacion.getFirma() != null ? asignacion.getFirma().getId() : null,
                "Asignación de apoyo desactivada: persona "
                        + asignacion.getPersonaApoyo().getId()
                        + " ya no apoya al abogado " + asignacion.getAbogado().getId()
                        + ". Los vínculos a casos ya creados se conservan.");
        Integer idPersonaAbogado = asignacion.getAbogado().getPersona().getId();
        Integer idPersonaApoyo = asignacion.getPersonaApoyo().getId();
        notificarTrasCommit(() -> {
            notificar(idPersonaAbogado, "Asignación de apoyo desactivada",
                    nombreApoyo + " ya no es tu persona de apoyo. "
                            + "Los accesos a casos ya otorgados se conservan.");
            notificar(idPersonaApoyo, "Asignación de apoyo desactivada",
                    "Ya no eres persona de apoyo de " + nombreAbogado + ". "
                            + "Los accesos a casos ya otorgados se conservan.");
        });
    }

    @Override
    public List<AsignacionApoyoResponseDTO> listar(Integer idFirma) {
        contextoSeguridad.exigirPersonalDeFirma();
        List<AsignacionApoyo> asignaciones;
        if (contextoSeguridad.esSuperAdmin()) {
            asignaciones = idFirma != null
                    ? asignacionRepository.findByFirmaId(idFirma)
                    : asignacionRepository.findTodas();
        } else if (contextoSeguridad.esAdmin()) {
            // Un idFirma explícito de otra firma es 403 (verificarMismaFirma);
            // el alcance real siempre es la firma propia.
            if (idFirma != null) {
                contextoSeguridad.verificarMismaFirma(idFirma);
            }
            Optional<Integer> propia = contextoSeguridad.idFirmaAutenticada();
            if (propia.isPresent()) {
                asignaciones = asignacionRepository.findByFirmaId(propia.get());
            } else {
                // Admin bootstrap sin firma resoluble: global, como en
                // el resto de guardas (o la firma pedida).
                asignaciones = idFirma != null
                        ? asignacionRepository.findByFirmaId(idFirma)
                        : asignacionRepository.findTodas();
            }
        } else {
            // Abogado destino o persona de apoyo: las suyas.
            asignaciones = asignacionRepository.findMias(
                    contextoSeguridad.idPersonaAutenticada());
        }
        return asignaciones.stream().map(AsignacionApoyoServiceImpl::aResponse).toList();
    }

    @Override
    @Transactional
    public AplicarCasosApoyoResponseDTO aplicarCasos(Integer id,
                                                     AplicarCasosApoyoRequestDTO request) {
        Validaciones.requerirId(id, "id");
        Validaciones.requerirNoNulo(request, "request");
        Alcance alcance = parsearAlcance(request.alcance());
        contextoSeguridad.exigirPersonalDeFirma();

        AsignacionApoyo asignacion = asignacionRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        // Decisión de Daniel (2026-12-12): el alcance lo elige SOLO el
        // abogado apoyado — puede tener un caso secreto que su jefe
        // desconoce — o el súper admin. El administrador de la firma
        // asigna la pareja, pero aplicar alcance le da 403. Quien no es
        // destino ni admin recibe 404 neutro (no se confirma que exista).
        Integer yo = contextoSeguridad.idPersonaAutenticada();
        boolean soyDestino = asignacion.getAbogado().getPersona() != null
                && yo.equals(asignacion.getAbogado().getPersona().getId());
        if (!soyDestino && !contextoSeguridad.esSuperAdmin()) {
            if (contextoSeguridad.esAdmin()) {
                throw new SecurityException(
                        "El alcance de casos lo elige el abogado apoyado, no el administrador.");
            }
            throw new EntityNotFoundException("Recurso no encontrado");
        }
        if (!Boolean.TRUE.equals(asignacion.getActivo())) {
            throw new IllegalArgumentException(
                    "La asignación de apoyo está desactivada; no se puede aplicar a casos.");
        }

        // OWASP: salvo admin, los permisos concedidos se recortan por
        // intersección con los del vínculo del abogado destino en cada
        // caso (ver vincularCasos): nadie delega más de lo que tiene.
        boolean esAdminActor = contextoSeguridad.esSuperAdmin();
        boolean puedeEditar = !Boolean.FALSE.equals(request.puedeEditar());
        boolean puedeDocumentos = !Boolean.FALSE.equals(request.puedeDocumentos());
        boolean puedeAgendar = !Boolean.FALSE.equals(request.puedeAgendar());
        Persona apoyo = asignacion.getPersonaApoyo();
        String nombreApoyo = nombreCompleto(apoyo);
        String nombreAbogado = nombreCompleto(asignacion.getAbogado().getPersona());

        int vinculados = 0;
        if (alcance != Alcance.NINGUNO) {
            vinculados = vincularCasos(asignacion, alcance,
                    puedeEditar, puedeDocumentos, puedeAgendar, esAdminActor);
        }
        // Bajar el alcance retira los vínculos 'Apoyo' que sobren (solo
        // esos: Principal/Co-Abogado manuales nunca se tocan).
        int retirados = retirarVinculosSobrantes(asignacion, alcance);

        auditoriaService.registrar(ACCION_ASIGNACION_APOYO_APLICADA,
                "ASIGNACION_APOYO", asignacion.getId(),
                asignacion.getFirma() != null ? asignacion.getFirma().getId() : null,
                "Asignación de apoyo aplicada a casos: alcance " + alcance.name()
                        + ", vínculos 'Apoyo' nuevos: " + vinculados
                        + ", vínculos 'Apoyo' retirados: " + retirados
                        + " (persona de apoyo " + apoyo.getId()
                        + ", abogado " + asignacion.getAbogado().getId()
                        + "; permisos editar=" + puedeEditar
                        + ", documentos=" + puedeDocumentos
                        + ", agendar=" + puedeAgendar
                        + (esAdminActor ? ""
                                : "; recortados por intersección con el vínculo "
                                        + "del abogado destino en cada caso")
                        + ").");
        int totalVinculados = vinculados;
        int totalRetirados = retirados;
        notificarTrasCommit(() -> notificar(apoyo.getId(), "Acceso a casos como apoyo",
                "Alcance " + alcance.name() + " como apoyo de " + nombreAbogado
                        + ": " + totalVinculados + " caso(s) nuevo(s) vinculado(s), "
                        + totalRetirados + " acceso(s) retirado(s)."));
        return new AplicarCasosApoyoResponseDTO(vinculados, retirados, alcance.name());
    }

    /**
     * Crea los vínculos 'Apoyo' AUTORIZADO en los casos del abogado
     * destino según el alcance. No pisa vínculos existentes de la
     * persona de apoyo (en cualquier estado) ni casos inactivos o el
     * caso raíz; el cliente del vínculo nuevo es el del vínculo del
     * abogado en ese caso (vinculo_casos exige id_cliente).
     */
    private int vincularCasos(AsignacionApoyo asignacion, Alcance alcance,
                              boolean puedeEditar, boolean puedeDocumentos,
                              boolean puedeAgendar, boolean esAdminActor) {
        Persona apoyo = asignacion.getPersonaApoyo();
        Integer idPersonaAbogado = asignacion.getAbogado().getPersona().getId();
        List<Vinculo_Caso> vinculosAbogado = vinculoCasoRepository
                .findByPersonaFirma_IdAndEstado(idPersonaAbogado, EstadoVinculo.AUTORIZADO);

        // Un vínculo por caso: con datos viejos multi-cliente el abogado
        // puede tener varios en el mismo caso; se prefiere uno con
        // cliente (el vínculo nuevo lo necesita).
        Map<Integer, Vinculo_Caso> porCaso = new LinkedHashMap<>();
        for (Vinculo_Caso vc : vinculosAbogado) {
            if (vc.getCaso() == null || vc.getCaso().getId() == null) {
                continue;
            }
            Vinculo_Caso previo = porCaso.get(vc.getCaso().getId());
            if (previo == null || (previo.getCliente() == null && vc.getCliente() != null)) {
                porCaso.put(vc.getCaso().getId(), vc);
            }
        }

        int vinculados = 0;
        Vinculo tipoApoyo = null;
        for (Vinculo_Caso vinculoAbogado : porCaso.values()) {
            Caso caso = vinculoAbogado.getCaso();
            // Caso raíz e inactivos nunca reciben vínculos nuevos (M29:
            // no se vincula a un caso inactivo), tampoco en TODOS.
            if (caso.getId() == 1 || !Boolean.TRUE.equals(caso.getActivo())) {
                continue;
            }
            if (alcance == Alcance.ACTIVOS && esTerminal(caso.getEstado())) {
                continue;
            }
            if (vinculoAbogado.getCliente() == null) {
                continue;
            }
            // Ya vinculado (en cualquier estado): no se pisa ni se revive.
            if (vinculoCasoRepository.existsByPersonaFirma_IdAndCaso_Id(
                    apoyo.getId(), caso.getId())) {
                continue;
            }
            if (tipoApoyo == null) {
                // Tipo 'Apoyo' sembrado por V15; su ausencia es 404 de
                // catálogo, como 'Co-Abogado' en la asignación por distrito.
                tipoApoyo = vinculoRepository.findByNombre(VINCULO_APOYO)
                        .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
            }
            Vinculo_Caso nuevo = new Vinculo_Caso();
            nuevo.setPersonaFirma(apoyo);
            nuevo.setCliente(vinculoAbogado.getCliente());
            nuevo.setCaso(caso);
            nuevo.setVinculo(tipoApoyo);
            // AUTORIZADO: quien aplica (abogado destino o admin) es quien
            // puede autorizar, igual que la asignación por distrito.
            nuevo.setEstado(EstadoVinculo.AUTORIZADO);
            // OWASP: intersección con el vínculo del abogado destino en
            // ESTE caso, salvo admin. El Principal autorizado no está
            // limitado por sus flags (GuardaPermisosVinculo), así que su
            // intersección es lo pedido.
            boolean sinRecorte = esAdminActor || esPrincipal(vinculoAbogado);
            nuevo.setPuedeEditar(puedeEditar && (sinRecorte
                    || !Boolean.FALSE.equals(vinculoAbogado.getPuedeEditar())));
            nuevo.setPuedeDocumentos(puedeDocumentos && (sinRecorte
                    || !Boolean.FALSE.equals(vinculoAbogado.getPuedeDocumentos())));
            nuevo.setPuedeAgendar(puedeAgendar && (sinRecorte
                    || !Boolean.FALSE.equals(vinculoAbogado.getPuedeAgendar())));
            try {
                vinculoCasoRepository.save(nuevo);
            } catch (DataIntegrityViolationException ex) {
                throw new IllegalStateException(
                        "Ya existe un vínculo entre esta persona, el cliente y el caso.", ex);
            }
            // Historial visible del caso, misma transacción: quién entró
            // como apoyo y de quién.
            historialCambioService.registrarEnCaso(caso,
                    "Se vinculó a " + nombreCompleto(apoyo) + " como apoyo de "
                            + nombreCompleto(asignacion.getAbogado().getPersona()) + ".");
            vinculados++;
        }
        return vinculados;
    }


    /**
     * Retira los vínculos 'Apoyo' AUTORIZADO de la persona de apoyo en
     * casos del abogado destino que quedan fuera del alcance elegido.
     * Solo toca vínculos tipo 'Apoyo' en casos donde el destino tiene
     * vínculo AUTORIZADO (un 'Apoyo' creado por otro abogado en un caso
     * ajeno a este destino no se retira); Principal/Co-Abogado manuales
     * nunca se tocan. Historial visible por caso retirado.
     */
    private int retirarVinculosSobrantes(AsignacionApoyo asignacion, Alcance alcance) {
        Persona apoyo = asignacion.getPersonaApoyo();
        Integer idPersonaAbogado = asignacion.getAbogado().getPersona().getId();
        Set<Integer> casosDestino = new HashSet<>();
        Set<Integer> casosDeseados = new HashSet<>();
        for (Vinculo_Caso vc : vinculoCasoRepository
                .findByPersonaFirma_IdAndEstado(idPersonaAbogado, EstadoVinculo.AUTORIZADO)) {
            Caso caso = vc.getCaso();
            if (caso == null || caso.getId() == null) {
                continue;
            }
            casosDestino.add(caso.getId());
            if (alcance == Alcance.NINGUNO || caso.getId() == 1
                    || !Boolean.TRUE.equals(caso.getActivo())) {
                continue;
            }
            if (alcance == Alcance.ACTIVOS && esTerminal(caso.getEstado())) {
                continue;
            }
            casosDeseados.add(caso.getId());
        }
        int retirados = 0;
        for (Vinculo_Caso vc : vinculoCasoRepository
                .findByPersonaFirma_IdAndEstado(apoyo.getId(), EstadoVinculo.AUTORIZADO)) {
            Caso caso = vc.getCaso();
            if (caso == null || caso.getId() == null
                    || !casosDestino.contains(caso.getId())
                    || casosDeseados.contains(caso.getId())
                    || vc.getVinculo() == null || vc.getVinculo().getNombre() == null
                    || !VINCULO_APOYO.equalsIgnoreCase(vc.getVinculo().getNombre().trim())) {
                continue;
            }
            vinculoCasoRepository.delete(vc);
            historialCambioService.registrarEnCaso(caso,
                    "Se retiró el acceso de apoyo de " + nombreCompleto(apoyo)
                            + " (apoyo de "
                            + nombreCompleto(asignacion.getAbogado().getPersona())
                            + ") por cambio de alcance a " + alcance.name() + ".");
            retirados++;
        }
        return retirados;
    }

    private static boolean esPrincipal(Vinculo_Caso vc) {
        return vc.getVinculo() != null && vc.getVinculo().getNombre() != null
                && VinculoCaso_Repository.VINCULO_PRINCIPAL
                        .equalsIgnoreCase(vc.getVinculo().getNombre().trim());
    }

    private static Alcance parsearAlcance(String alcance) {
        if (alcance == null || alcance.isBlank()) {
            throw new IllegalArgumentException(
                    "Debe indicar el alcance: TODOS, ACTIVOS o NINGUNO.");
        }
        try {
            return Alcance.valueOf(alcance.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException(
                    "Alcance no válido: use TODOS, ACTIVOS o NINGUNO.");
        }
    }

    /** Verdadero si el estado pertenece al conjunto terminal (A4). */
    private static boolean esTerminal(Estado estado) {
        return estado != null && estado.getNombre() != null
                && ESTADOS_TERMINALES.contains(
                        estado.getNombre().trim().toUpperCase(Locale.ROOT));
    }

    private static String nombreCompleto(Persona persona) {
        if (persona == null) {
            return "Sin nombre";
        }
        String nombre = persona.getNombre() != null ? persona.getNombre().trim() : "";
        String apellido = persona.getApellido() != null ? persona.getApellido().trim() : "";
        String completo = (nombre + " " + apellido).trim();
        return completo.isEmpty() ? "Sin nombre" : completo;
    }

    private static AsignacionApoyoResponseDTO aResponse(AsignacionApoyo a) {
        Persona apoyo = a.getPersonaApoyo();
        Abogado abogado = a.getAbogado();
        Persona personaAbogado = abogado != null ? abogado.getPersona() : null;
        return new AsignacionApoyoResponseDTO(
                a.getId(),
                apoyo != null ? apoyo.getId() : null,
                nombreCompleto(apoyo),
                apoyo != null && apoyo.getRol() != null ? apoyo.getRol().getNombre() : null,
                abogado != null ? abogado.getId() : null,
                personaAbogado != null ? personaAbogado.getId() : null,
                nombreCompleto(personaAbogado),
                a.getFirma() != null ? a.getFirma().getId() : null,
                Boolean.TRUE.equals(a.getActivo()),
                a.getCreadoEn(),
                a.getDesactivadoEn());
    }

    /** Notificación en app best-effort: un fallo se loguea, nunca revierte. */
    private void notificar(Integer idPersonaDestino, String titulo, String mensaje) {
        try {
            notificacionService.notificar(idPersonaDestino,
                    NotificacionService.TIPO_ASIGNACION_APOYO, titulo, mensaje, null);
        } catch (RuntimeException e) {
            log.warn("No se pudo notificar la asignación de apoyo a la persona {}: {}",
                    idPersonaDestino, e.getMessage());
        }
    }

    /**
     * Ejecuta las notificaciones tras el commit (mismo patrón que la
     * generación desde plantilla): dentro de la transacción, la
     * notificación (REQUIRES_NEW) quedaría confirmada aunque la
     * operación revirtiera después. Sin sincronización activa (tests
     * unitarios sin transacción), se ejecuta de inmediato.
     */
    private void notificarTrasCommit(Runnable notificaciones) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            notificaciones.run();
                        }
                    });
        } else {
            notificaciones.run();
        }
    }
}
