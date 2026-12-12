package com.example.lexcloud.service.impl;

import com.example.lexcloud.dto.mappers.CasoMapper;
import com.example.lexcloud.dto.request.CasoRequestDTO;
import com.example.lexcloud.dto.response.AsignacionDistritoResponseDTO;
import com.example.lexcloud.dto.response.CasoResponseDTO;
import com.example.lexcloud.entidades.*;
import com.example.lexcloud.repositorios.*;
import com.example.lexcloud.security.service.ContextoSeguridad;
import com.example.lexcloud.service.AuditoriaSeguridadService;
import com.example.lexcloud.service.CasoService;
import com.example.lexcloud.service.FlujoCasoService;
import com.example.lexcloud.service.GeneradorRadicados;
import com.example.lexcloud.service.NotificacionService;
import com.example.lexcloud.util.BusquedaUtil;
import com.example.lexcloud.util.Paginacion;
import com.example.lexcloud.util.Validaciones;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class CasoServiceImpl implements CasoService {

    /** Zona horaria de operación (B6). */
    private static final ZoneId ZONA_BOGOTA = ZoneId.of("America/Bogota");

    /**
     * Estados terminales de un caso (A4). Un caso no puede crearse en uno de
     * estos estados ni salir de uno de ellos. Nombres en mayúsculas; la
     * comparación normaliza a mayúsculas para no depender del case del seed.
     */
    private static final Set<String> ESTADOS_TERMINALES = Set.of(
            "TERMINADO", "CERRADO", "FINALIZADO", "ARCHIVADO");

    private final Caso_Repository casoRepository;
    private final Estado_Repository estadoRepository;
    private final SubtipoCaso_Repository subtipoRepository;
    private final Persona_Repository personaRepository;
    private final Abogado_Repository abogadoRepository;
    private final VinculoCaso_Repository vinculoCasoRepository;
    private final Vinculo_Repository vinculoRepository;
    private final Cliente_Repository clienteRepository;
    private final HistorialCambio_Repository historialCambioRepository;
    private final Firma_Repository firmaRepository;
    private final CasoMapper casoMapper;
    private final ContextoSeguridad contextoSeguridad;
    private final GeneradorRadicados generadorRadicados;
    private final AuditoriaSeguridadService auditoriaService;
    private final NotificacionService notificacionService;
    private final GuardaPermisosVinculo guardaPermisosVinculo;
    private final FlujoCasoService flujoCasoService;
    private final CasoFlujo_Repository casoFlujoRepository;

    private static final Logger log = LoggerFactory.getLogger(CasoServiceImpl.class);

    public CasoServiceImpl(Caso_Repository casoRepository,
                           Estado_Repository estadoRepository,
                           SubtipoCaso_Repository subtipoRepository,
                           Persona_Repository personaRepository,
                           Abogado_Repository abogadoRepository,
                           VinculoCaso_Repository vinculoCasoRepository,
                           HistorialCambio_Repository historialCambioRepository,
                           Vinculo_Repository vinculoRepository,
                           Cliente_Repository clienteRepository,
                           Firma_Repository firmaRepository,
                           CasoMapper casoMapper,
                           ContextoSeguridad contextoSeguridad,
                           GeneradorRadicados generadorRadicados,
                           AuditoriaSeguridadService auditoriaService,
                           NotificacionService notificacionService,
                           GuardaPermisosVinculo guardaPermisosVinculo,
                           FlujoCasoService flujoCasoService,
                           CasoFlujo_Repository casoFlujoRepository) {
        this.casoRepository = casoRepository;
        this.estadoRepository = estadoRepository;
        this.subtipoRepository = subtipoRepository;
        this.personaRepository = personaRepository;
        this.abogadoRepository = abogadoRepository;
        this.vinculoCasoRepository = vinculoCasoRepository;
        this.historialCambioRepository = historialCambioRepository;
        this.vinculoRepository = vinculoRepository;
        this.clienteRepository = clienteRepository;
        this.firmaRepository = firmaRepository;
        this.casoMapper = casoMapper;
        this.contextoSeguridad = contextoSeguridad;
        this.generadorRadicados = generadorRadicados;
        this.auditoriaService = auditoriaService;
        this.notificacionService = notificacionService;
        this.guardaPermisosVinculo = guardaPermisosVinculo;
        this.flujoCasoService = flujoCasoService;
        this.casoFlujoRepository = casoFlujoRepository;
    }

    @Override
    @Transactional
    public CasoResponseDTO guardar(CasoRequestDTO request) {
        Validaciones.requerirNoNulo(request, "request");
        // V15: crear casos es solo de SUPER_ADMIN, ADMINISTRADOR o
        // ABOGADO. SECRETARIA (y CLIENTE) reciben 403. Doble capa con el
        // @PreAuthorize de CasoController: aquí el rol se resuelve contra
        // BD, no contra el JWT, que puede quedar desactualizado tras un
        // cambio de rol. Va ANTES de resolver firma o cargar nada.
        exigirRolQueCreaCasos();
        // P0-B2 + N11: idFirma opcional, resuelta por el método central
        // (explícita > token). Sin firma resoluble la creación se rechaza
        // con 400 claro.
        Integer idFirma = contextoSeguridad.resolverIdFirmaEfectiva(request.idFirma());
        if (idFirma == null) {
            throw new IllegalArgumentException("No tienes una firma asignada; selecciona una firma");
        }
        Validaciones.requerirId(request.idCliente(), "idCliente");
        Validaciones.requerirId(request.idSubtipo(), "idSubtipo");
        // idEstado puede venir null: sin estado indicado el caso nace
        // SIN DEFINIR (A4). idCasoPadre es opcional (null = caso raíz padre).

        // El caso se radica en la firma del usuario autenticado.
        contextoSeguridad.verificarMismaFirma(idFirma);

        // C6: el cliente se carga y se verifica ANTES del primer save.
        Cliente cliente = clienteRepository.findById(request.idCliente())
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        contextoSeguridad.verificarAccesoACliente(cliente);
        // OWASP: el cliente debe ser de la firma en la que se radica el
        // caso. verificarAccesoACliente deja pasar al súper admin y al
        // admin bootstrap con clientes de cualquier firma: sin esto se
        // podía crear un caso en la firma A con el cliente de la B.
        // 404 neutro, como el resto de incoherencias de firma al crear.
        if (cliente.getFirma() == null || !idFirma.equals(cliente.getFirma().getId())) {
            throw new EntityNotFoundException("Recurso no encontrado");
        }
        if (!Boolean.TRUE.equals(cliente.getActivo())) {
            throw new IllegalArgumentException("El cliente no está activo.");
        }

        Caso caso = casoMapper.toEntity(request);
        // Fase 2B-1: el mapper copia el distrito tal cual; se normaliza
        // (trim; blanco = NULL) antes del primer insert.
        caso.setDistritoJudicial(Validaciones.normalizarTextoOpcional(request.distritoJudicial()));

        // A4: no se puede crear un caso en estado terminal. Sin idEstado el
        // caso nace en el estado inicial SIN DEFINIR.
        Estado estado;
        if (request.idEstado() != null) {
            estado = estadoRepository.findById(request.idEstado())
                    .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
            if (esTerminal(estado)) {
                throw new IllegalArgumentException("No se puede crear un caso en un estado terminal.");
            }
        } else {
            estado = estadoRepository.findByNombre("SIN DEFINIR")
                    .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        }
        caso.setEstado(estado);
        caso.setSubtipo_Caso(subtipoRepository.findById(request.idSubtipo())
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado")));

        // C6: el padre se verifica ANTES del primer save. verificarAccesoACaso
        // ya rechaza el caso raíz como padre explícito. Sin padre indicado el
        // padre es el caso raíz del sistema, como antes.
        Caso padre;
        if (request.idCasoPadre() != null) {
            contextoSeguridad.verificarAccesoACaso(request.idCasoPadre());
            padre = casoRepository.findById(request.idCasoPadre())
                    .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
            if (padre.getFirma() == null || !idFirma.equals(padre.getFirma().getId())) {
                throw new EntityNotFoundException("Recurso no encontrado");
            }
            if (!Boolean.TRUE.equals(padre.getActivo())) {
                throw new IllegalArgumentException("El caso padre no está activo.");
            }
        } else {
            padre = casoRepository.findById(1)
                    .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        }
        caso.setCasoPadre(padre);

        caso.setFirma(firmaRepository.findById(idFirma)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado")));
        // N6: la firma del sistema no admite casos (es la firma contenedor
        // del caso raíz, no una firma operativa).
        if (contextoSeguridad.esFirmaSistema(caso.getFirma())) {
            throw new IllegalArgumentException("La firma del sistema no admite casos.");
        }

        // C5 + M11: radicados desde la secuencia, ANTES del primer insert y
        // con UN solo save. El DTO no trae radicado interno (el mapper lo
        // ignora), así que el interno siempre se genera. El judicial: si
        // viene (23 dígitos, lo exige el DTO) se comprueba unicidad pre-save;
        // si no viene, se deriva del mismo número de secuencia. La rama que
        // trataba "0" como "generar" se eliminó: el DTO ya exige ^\d{23}$.
        GeneradorRadicados.Radicados radicados = generadorRadicados.generar();
        caso.setRadicadoInterno(radicados.interno());
        String judicialRequest = request.radicadoJudicial();
        if (judicialRequest == null || judicialRequest.isBlank()) {
            caso.setRadicadoJudicial(radicados.judicial());
        } else {
            if (casoRepository.existsByRadicadoJudicial(judicialRequest)) {
                throw new IllegalStateException("Ya existe un caso con ese radicado judicial.");
            }
            caso.setRadicadoJudicial(judicialRequest);
        }

        Caso casoGuardado;
        try {
            casoGuardado = casoRepository.save(caso);
        } catch (DataIntegrityViolationException ex) {
            // Defensa en profundidad: una carrera entre dos peticiones puede
            // colisionar en la UNIQUE de radicados aunque el pre-chequeo pasara.
            throw new IllegalStateException("Ya existe un caso con ese radicado.", ex);
        }

        // El creador del vínculo 'Principal' es el usuario autenticado, no el
        // idPersonaCreador que viene en el DTO (el front lo envía, pero es un
        // dato del cliente: aceptar otro id crearía el vínculo a nombre de
        // otra persona). El vínculo nace AUTORIZADO porque el propio creador
        // lo autoriza al radicar el caso (ver VinculoCasoServiceImpl).
        crearVinculo(casoGuardado, contextoSeguridad.idPersonaAutenticada(), cliente);

        // Flujos por rama (V16): el caso entra a la primera etapa de su
        // flujo y, si trae fecha de hecho/notificación y el flujo tiene
        // caducidad/prescripción fechable, se agenda ese vencimiento
        // (única agenda automática). Sin flujo aplicable no pasa nada:
        // el caso se crea igual. fechaHecho/fechaNotificacion ya las
        // copió el mapper desde el DTO.
        flujoCasoService.asignarFlujoAlCrearCaso(
                casoGuardado, contextoSeguridad.idPersonaAutenticada());

        return enriquecerConFlujo(casoGuardado);
    }

    @Override
    @Transactional
    public CasoResponseDTO actualizar(Integer id, CasoRequestDTO request) {
        Validaciones.requerirId(id, "id");
        Validaciones.requerirNoNulo(request, "request");
        // M25: verificarAccesoACaso ya rechaza el caso raíz.
        contextoSeguridad.verificarAccesoACaso(id);
        // V15: editar el caso exige puede_editar en el vínculo, salvo
        // admin o Principal autorizado (exentos en la guarda).
        guardaPermisosVinculo.exigirPuedeEditar(id);

        Caso oldCaso = casoRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        // M9: un caso inactivo no se modifica (reactivarlo es reactivarCaso).
        if (!Boolean.TRUE.equals(oldCaso.getActivo())) {
            throw new IllegalArgumentException("No se puede modificar un caso inactivo.");
        }

        // A4: estos campos no se cambian por PUT. Si el request trae un valor
        // distinto del actual se rechaza en lugar de ignorarlo en silencio.
        // idSubtipo, idFirma e idCasoPadre viven en Caso; idCliente e
        // idPersonaCreador viven en el vínculo 'Principal' del caso.
        if (request.idSubtipo() != null && oldCaso.getSubtipo_Caso() != null
                && !request.idSubtipo().equals(oldCaso.getSubtipo_Caso().getId())) {
            throw new IllegalArgumentException("El subtipo del caso no se puede cambiar.");
        }
        if (request.idFirma() != null && oldCaso.getFirma() != null
                && !request.idFirma().equals(oldCaso.getFirma().getId())) {
            throw new IllegalArgumentException("La firma del caso no se puede cambiar.");
        }
        if (request.idCasoPadre() != null && oldCaso.getCasoPadre() != null
                && !request.idCasoPadre().equals(oldCaso.getCasoPadre().getId())) {
            throw new IllegalArgumentException("El caso padre no se puede cambiar.");
        }
        List<Vinculo_Caso> principales = vinculoCasoRepository
                .findPrincipalesDelCaso(id, EstadoVinculo.AUTORIZADO, "Principal");
        if (!principales.isEmpty()) {
            Vinculo_Caso principal = principales.get(0);
            if (request.idCliente() != null && principal.getCliente() != null
                    && !request.idCliente().equals(principal.getCliente().getId())) {
                throw new IllegalArgumentException("El cliente del caso no se puede cambiar.");
            }
            if (request.idPersonaCreador() != null && principal.getPersonaFirma() != null
                    && !request.idPersonaCreador().equals(principal.getPersonaFirma().getId())) {
                throw new IllegalArgumentException("La persona creadora del caso no se puede cambiar.");
            }
        }

        String estadoAnterior = (oldCaso.getEstado() != null) ? oldCaso.getEstado().getNombre() : "Sin estado";
        Integer estadoAnteriorId = (oldCaso.getEstado() != null) ? oldCaso.getEstado().getId() : null;
        String nombreCasoAnterior = (oldCaso.getTitulo() != null) ? oldCaso.getTitulo() : "Sin titulo";

        // CAMPOS PERMITIDOS DE ACTUALIZAR: título, descripción, fecha de
        // inicio, estado (con transición válida) y radicado judicial.
        // Fase 2B-1: el distrito judicial también es actualizable. Null =
        // sin cambio (como el resto de campos); cadena en blanco = se
        // guarda NULL (limpia el distrito). No es un campo inmutable como
        // subtipo, firma o padre (ver arriba).
        if (request.distritoJudicial() != null) {
            oldCaso.setDistritoJudicial(
                    Validaciones.normalizarTextoOpcional(request.distritoJudicial()));
        }
        if (request.titulo() != null) {
            oldCaso.setTitulo(request.titulo());
        }
        if (request.descripcion() != null) {
            oldCaso.setDescripcion(request.descripcion());
        }
        if (request.fecha_Inicio() != null) {
            oldCaso.setFecha_Inicio(request.fecha_Inicio());
        }
        // V16: fechas de caducidad actualizables; null = sin cambio.
        boolean fechasDisparadorasNuevas = false;
        if (request.fechaHecho() != null
                && !request.fechaHecho().equals(oldCaso.getFechaHecho())) {
            oldCaso.setFechaHecho(request.fechaHecho());
            fechasDisparadorasNuevas = true;
        }
        if (request.fechaNotificacion() != null
                && !request.fechaNotificacion().equals(oldCaso.getFechaNotificacion())) {
            oldCaso.setFechaNotificacion(request.fechaNotificacion());
            fechasDisparadorasNuevas = true;
        }
        // Flujos fase 2 (V18): audiencia/ejecutoria disparan sus plazos.
        if (request.fechaAudiencia() != null
                && !request.fechaAudiencia().equals(oldCaso.getFechaAudiencia())) {
            oldCaso.setFechaAudiencia(request.fechaAudiencia());
            fechasDisparadorasNuevas = true;
        }
        if (request.fechaEjecutoria() != null
                && !request.fechaEjecutoria().equals(oldCaso.getFechaEjecutoria())) {
            oldCaso.setFechaEjecutoria(request.fechaEjecutoria());
            fechasDisparadorasNuevas = true;
        }

        if (request.idEstado() != null) {
            Estado nuevoEstado = estadoRepository.findById(request.idEstado())
                    .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
            // A4: prohibido salir de un terminal; mismo estado = no-op
            // permitido; transición entre no terminales permitida.
            if (esTerminal(oldCaso.getEstado())
                    && (oldCaso.getEstado() == null || !request.idEstado().equals(oldCaso.getEstado().getId()))) {
                throw new IllegalArgumentException("No se puede cambiar el estado de un caso en estado terminal.");
            }
            // N7: entrar a un estado terminal (TERMINADO/CERRADO/FINALIZADO/
            // ARCHIVADO) solo lo hace un admin o el Principal autorizado del
            // caso. Mismo estado = no-op permitido (no exige guarda).
            if (esTerminal(nuevoEstado)
                    && (oldCaso.getEstado() == null || !request.idEstado().equals(oldCaso.getEstado().getId()))) {
                contextoSeguridad.exigirAdminOPrincipalAutorizado(id);
            }
            oldCaso.setEstado(nuevoEstado);
        }

        if (request.radicadoJudicial() != null && !request.radicadoJudicial().isBlank()) {
            if (!request.radicadoJudicial().equals(oldCaso.getRadicadoJudicial())
                    && casoRepository.existsByRadicadoJudicial(request.radicadoJudicial())) {
                throw new IllegalStateException("Ya existe un caso con ese radicado judicial.");
            }
            oldCaso.setRadicadoJudicial(request.radicadoJudicial());
        }

        Caso casoActualizado;
        try {
            casoActualizado = casoRepository.save(oldCaso);
        } catch (DataIntegrityViolationException ex) {
            throw new IllegalStateException("Ya existe un caso con ese radicado.", ex);
        }

        // Cambio de estado real (mismo estado = no-op permitido): se
        // resuelve ANTES del historial para que la entrada visible diga
        // también el estado nuevo (11-dic-2026: antes solo constaba el
        // anterior y el cambio no se leía en el historial del caso).
        String estadoNuevo = null;
        if (request.idEstado() != null && !request.idEstado().equals(estadoAnteriorId)) {
            estadoNuevo = (casoActualizado.getEstado() != null)
                    ? casoActualizado.getEstado().getNombre() : "Sin estado";
        }

        // El autor del historial es el usuario autenticado, no el
        // idPersonaCreador del DTO (el front lo envía con fallback a 1,
        // la persona del sistema, cuando no lo resuelve).
        registrarCambioEnHistorial(casoActualizado, contextoSeguridad.idPersonaAutenticada(),
                "Actualización de datos. Estado anterior: " + estadoAnterior
                        + (estadoNuevo != null ? ". Estado nuevo: " + estadoNuevo : "")
                        + ". Título anterior: " + nombreCasoAnterior);

        // Fusión Fase 1A (A3): el cambio de estado queda en
        // auditoria_seguridad (fail-closed: misma transacción que la
        // actualización; si la auditoría falla, el cambio se revierte).
        // Solo cuando el estado cambia de verdad: el resto de la
        // actualización ya queda en Historial_Cambio.
        if (estadoNuevo != null) {
            auditoriaService.registrar(AuditoriaSeguridadService.ACCION_CAMBIO_ESTADO_CASO,
                    "CASO", casoActualizado.getId(),
                    casoActualizado.getFirma() != null ? casoActualizado.getFirma().getId() : null,
                    "Estado del caso: " + estadoAnterior + " -> " + estadoNuevo);
        }
        // Fase 2A-2: el cambio de estado se notifica a los responsables
        // del caso (misma condición que la auditoría: solo cambio real).
        // Best-effort y DESPUÉS de la auditoría: la notificación nunca
        // revierte una actualización ya guardada y auditada.
        if (estadoNuevo != null) {
            String tituloCaso = casoActualizado.getTitulo() != null
                    ? casoActualizado.getTitulo() : "sin título";
            notificarCambioEstado(casoActualizado,
                    "El caso «" + tituloCaso + "» cambió de estado",
                    "El caso «" + tituloCaso + "» pasó de «" + estadoAnterior + "» a «" + estadoNuevo + "».");
        }
        // Flujos fase 2 (V18): registrar una fecha disparadora por esta
        // vía crea las agendas automáticas de sus plazos (best-effort,
        // misma transacción; el motor no revierte la actualización).
        if (fechasDisparadorasNuevas) {
            flujoCasoService.alActualizarFechasCaso(
                    casoActualizado, contextoSeguridad.idPersonaAutenticada());
        }
        return enriquecerConFlujo(casoActualizado);
    }

    // Métodos de consulta...
    @Override
    public List<CasoResponseDTO> listarVinculadosPersonaAutorizado(Integer idPersona) {
        return listarVinculadosPersonaAutorizado(idPersona, 0, Paginacion.TAMANO_POR_DEFECTO);
    }

    @Override
    public List<CasoResponseDTO> listarVinculadosPersonaAutorizado(Integer idPersona, int page, int size) {
        contextoSeguridad.verificarMismaPersona(idPersona);
        if (contextoSeguridad.esAdmin()) {
            // La rama admin acota por firma; pero un admin SIN firma
            // resoluble (p. ej. el bootstrap, sin registro de abogado) no
            // puede acotarse: antes esto lanzaba 403 aquí y rompía
            // /mis-casos y /miembro para ese admin. Sin firma se cae a la
            // rama por persona (casos con vínculo autorizado de esa
            // persona), nunca 403. No se cambia el comportamiento del
            // admin CON firma.
            Optional<Integer> idFirma = contextoSeguridad.idFirmaAutenticada();
            if (idFirma.isPresent()) {
                return aResponse(casoRepository.findCasosAutorizadosPorPersonaYFirma(
                        idPersona, idFirma.get(), Paginacion.crear(page, size)));
            }
        }
        return aResponse(casoRepository.findCasosAutorizadosPorPersona(idPersona, Paginacion.crear(page, size)));
    }

    @Override
    public List<CasoResponseDTO> listarMisCasos(int page, int size) {
        // P0-B2: la persona es la del token. Corrección de visibilidad
        // (11-dic-2026): el listado sigue el mismo alcance que
        // verificarAccesoACaso ya daba al detalle — SUPER_ADMIN todos
        // los casos activos, ADMINISTRADOR los de su firma (sin exigir
        // vínculo propio: antes el admin sin casos vinculados veía la
        // lista vacía aunque podía abrir cada caso de su firma).
        // ABOGADO y demás personal conservan el alcance por vínculo
        // autorizado; CLIENTE sigue rechazado por exigirPersonalDeFirma
        // (403, igual que antes vía verificarMismaPersona).
        contextoSeguridad.exigirPersonalDeFirma();
        if (contextoSeguridad.esSuperAdmin()) {
            return aResponse(casoRepository.findCasosActivos(Paginacion.crear(page, size)));
        }
        if (contextoSeguridad.esAdmin()) {
            Optional<Integer> idFirma = contextoSeguridad.idFirmaAutenticada();
            if (idFirma.isPresent()) {
                return aResponse(casoRepository.findCasosActivosPorFirma(
                        idFirma.get(), Paginacion.crear(page, size)));
            }
            // Bootstrap: admin sin firma resoluble, alcance global como
            // en verificarAccesoACaso (nunca 403 en el listado).
            return aResponse(casoRepository.findCasosActivos(Paginacion.crear(page, size)));
        }
        return listarVinculadosPersonaAutorizado(contextoSeguridad.idPersonaAutenticada(), page, size);
    }

    @Override
    public List<CasoResponseDTO> listarPorMiembro(Integer idAbogado, int page, int size) {
        // P0-B2: casos de un miembro. Solo admin o el propio abogado: un
        // compañero de firma NO puede listar los casos de otro miembro por
        // esta vía (verificarAccesoAAbogadoPorId permitiría misma firma).
        Validaciones.requerirId(idAbogado, "idAbogado");
        Abogado abogado = abogadoRepository.findById(idAbogado)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        Integer idPersonaMiembro = abogado.getPersona() != null ? abogado.getPersona().getId() : null;
        if (idPersonaMiembro == null
                || (!contextoSeguridad.esAdmin()
                        && !idPersonaMiembro.equals(contextoSeguridad.idPersonaAutenticada()))) {
            throw new SecurityException("No tiene permisos para consultar los casos de otro miembro.");
        }
        return listarVinculadosPersonaAutorizado(idPersonaMiembro, page, size);
    }

    @Override
    public List<CasoResponseDTO> listarCasosAutorizadosPorAbogadoYCliente(Integer idPersonaFirma, Integer idCliente) {
        return listarCasosAutorizadosPorAbogadoYCliente(idPersonaFirma, idCliente, 0, Paginacion.TAMANO_POR_DEFECTO);
    }

    @Override
    public List<CasoResponseDTO> listarCasosAutorizadosPorAbogadoYCliente(Integer idPersonaFirma, Integer idCliente, int page, int size) {
        contextoSeguridad.verificarMismaPersona(idPersonaFirma);
        // N4: un admin CON firma usa la variante por firma; un admin SIN
        // firma (bootstrap) cae a la variante por persona, nunca 403.
        Optional<Integer> firmaAdmin = contextoSeguridad.idFirmaAutenticada();
        if (contextoSeguridad.esAdmin() && firmaAdmin.isPresent()) {
            return aResponse(casoRepository.findCasosAutorizadosPorAbogadoYClienteYFirma(
                    idPersonaFirma, idCliente, firmaAdmin.get(), Paginacion.crear(page, size)));
        }
        return aResponse(casoRepository.findCasosAutorizadosPorAbogadoYCliente(idPersonaFirma, idCliente, Paginacion.crear(page, size)));
    }

    @Override
    public List<CasoResponseDTO> listarPorTitulo(String titulo, Integer idPersona) {
        return listarPorTitulo(titulo, idPersona, 0, Paginacion.TAMANO_POR_DEFECTO);
    }

    @Override
    public List<CasoResponseDTO> listarPorTitulo(String titulo, Integer idPersona, int page, int size) {
        contextoSeguridad.verificarMismaPersona(idPersona);
        // N4: admin sin firma → variante por persona (nunca 403).
        Optional<Integer> firmaAdmin = contextoSeguridad.idFirmaAutenticada();
        if (contextoSeguridad.esAdmin() && firmaAdmin.isPresent()) {
            return aResponse(casoRepository.buscarPorTituloParcialYFirma(
                    BusquedaUtil.escaparLike(titulo), idPersona, firmaAdmin.get(), Paginacion.crear(page, size)));
        }
        return aResponse(casoRepository.buscarPorTituloParcial(BusquedaUtil.escaparLike(titulo), idPersona, Paginacion.crear(page, size)));
    }

    @Override
    public List<CasoResponseDTO> listarPorEstado(String estadoNombre, Integer idPersona) {
        return listarPorEstado(estadoNombre, idPersona, 0, Paginacion.TAMANO_POR_DEFECTO);
    }

    @Override
    public List<CasoResponseDTO> listarPorEstado(String estadoNombre, Integer idPersona, int page, int size) {
        contextoSeguridad.verificarMismaPersona(idPersona);
        // H15: se resuelve el nombre a id y se usa la variante por id.
        // Nombre de estado inexistente -> lista vacía (como antes).
        Integer estadoId = estadoRepository.findByNombre(estadoNombre)
                .map(Estado::getId)
                .orElse(null);
        if (estadoId == null) {
            return List.of();
        }
        // N4: admin sin firma → variante por persona (nunca 403).
        Optional<Integer> firmaAdmin = contextoSeguridad.idFirmaAutenticada();
        if (contextoSeguridad.esAdmin() && firmaAdmin.isPresent()) {
            return aResponse(casoRepository.findByEstadoIdAndPersonaYFirma(
                    estadoId, idPersona, firmaAdmin.get(), Paginacion.crear(page, size)));
        }
        return aResponse(casoRepository.findByEstadoIdAndPersona(estadoId, idPersona, Paginacion.crear(page, size)));
    }

    @Override
    public List<CasoResponseDTO> listarPorSubtipo(Integer idSubtipo, Integer idPersona) {
        return listarPorSubtipo(idSubtipo, idPersona, 0, Paginacion.TAMANO_POR_DEFECTO);
    }

    @Override
    public List<CasoResponseDTO> listarPorSubtipo(Integer idSubtipo, Integer idPersona, int page, int size) {
        contextoSeguridad.verificarMismaPersona(idPersona);
        // N4: admin sin firma → variante por persona (nunca 403).
        Optional<Integer> firmaAdmin = contextoSeguridad.idFirmaAutenticada();
        if (contextoSeguridad.esAdmin() && firmaAdmin.isPresent()) {
            return aResponse(casoRepository.findBySubtipoIdAndPersonaYFirma(
                    idSubtipo, idPersona, firmaAdmin.get(), Paginacion.crear(page, size)));
        }
        return aResponse(casoRepository.findBySubtipoIdAndPersona(idSubtipo, idPersona, Paginacion.crear(page, size)));
    }

    @Override
    public List<CasoResponseDTO> listarPorSubtipoAndEstado(Integer idSubtipo, Integer idEstado, Integer idPersona) {
        return listarPorSubtipoAndEstado(idSubtipo, idEstado, idPersona, 0, Paginacion.TAMANO_POR_DEFECTO);
    }

    @Override
    public List<CasoResponseDTO> listarPorSubtipoAndEstado(Integer idSubtipo, Integer idEstado, Integer idPersona, int page, int size) {
        contextoSeguridad.verificarMismaPersona(idPersona);
        // N4: admin sin firma → variante por persona (nunca 403).
        Optional<Integer> firmaAdmin = contextoSeguridad.idFirmaAutenticada();
        if (contextoSeguridad.esAdmin() && firmaAdmin.isPresent()) {
            return aResponse(casoRepository.findByEstadoAndSubtipoAndPersonaYFirma(
                    idPersona, idEstado, idSubtipo, firmaAdmin.get(), Paginacion.crear(page, size)));
        }
        return aResponse(casoRepository.findByEstadoAndSubtipoAndPersona(idPersona, idEstado, idSubtipo, Paginacion.crear(page, size)));
    }

    @Override
    public List<CasoResponseDTO> listarPorCasoPadre(Integer idCaso) {
        return listarPorCasoPadre(idCaso, 0, Paginacion.TAMANO_POR_DEFECTO);
    }

    @Override
    public List<CasoResponseDTO> listarPorCasoPadre(Integer idCaso, int page, int size) {
        contextoSeguridad.verificarAccesoACaso(idCaso);
        List<Caso> subcasos = casoRepository.findByCasoPadreId(idCaso, Paginacion.crear(page, size));
        // Endurecido el 11-dic-2026: tener acceso al padre ya no lista
        // subcasos ajenos. Admin (su firma) y súper admin/bootstrap ven
        // todos los subcasos del padre —que ya pasó la guarda, así que
        // son de su alcance—; el resto solo los subcasos con vínculo
        // AUTORIZADO propio, mismo criterio que verificarAccesoACaso.
        if (!contextoSeguridad.esAdmin()) {
            Integer yo = contextoSeguridad.idPersonaAutenticada();
            subcasos = subcasos.stream()
                    .filter(sub -> vinculoCasoRepository
                            .existsByPersonaFirma_IdAndCaso_IdAndEstado(
                                    yo, sub.getId(), EstadoVinculo.AUTORIZADO))
                    .collect(Collectors.toList());
        } else if (!contextoSeguridad.esSuperAdmin()) {
            // Admin de firma: ni siquiera un subcaso mal radicado en otra
            // firma bajo un padre propio se lista.
            Optional<Integer> firma = contextoSeguridad.idFirmaAutenticada();
            if (firma.isPresent()) {
                subcasos = subcasos.stream()
                        .filter(sub -> sub.getFirma() != null
                                && firma.get().equals(sub.getFirma().getId()))
                        .collect(Collectors.toList());
            }
        }
        return aResponse(subcasos);
    }

    @Override
    public CasoResponseDTO buscarPorRadicadoInterno(String radicadoInterno, Integer idPersona) {
        contextoSeguridad.verificarMismaPersona(idPersona);
        return casoRepository.findByRadicadoInternoAndPersona(radicadoInterno, idPersona)
                .map(this::enriquecerConFlujo)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
    }

    @Override
    public CasoResponseDTO buscarPorRadicadoJudicial(String radicadoJudicial, Integer idPersona) {
        contextoSeguridad.verificarMismaPersona(idPersona);
        return casoRepository.findByRadicadoJudicialAndPersona(radicadoJudicial, idPersona)
                .map(this::enriquecerConFlujo)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
    }

    @Override
    public List<CasoResponseDTO> superBuscador(String termino, Integer idPersona) {
        return superBuscador(termino, idPersona, 0, Paginacion.TAMANO_POR_DEFECTO);
    }

    @Override
    public List<CasoResponseDTO> superBuscador(String termino, Integer idPersona, int page, int size) {
        contextoSeguridad.verificarMismaPersona(idPersona);
        // N4: admin sin firma → variante por persona (nunca 403).
        Optional<Integer> firmaAdmin = contextoSeguridad.idFirmaAutenticada();
        if (contextoSeguridad.esAdmin() && firmaAdmin.isPresent()) {
            return aResponse(casoRepository.superBuscadorYFirma(
                    BusquedaUtil.escaparLike(termino), idPersona, firmaAdmin.get(), Paginacion.crear(page, size)));
        }
        return aResponse(casoRepository.superBuscador(BusquedaUtil.escaparLike(termino), idPersona, Paginacion.crear(page, size)));
    }

    @Override
    public List<CasoResponseDTO> listarPorCliente(Integer idCliente, Integer idPersona) {
        return listarPorCliente(idCliente, idPersona, 0, Paginacion.TAMANO_POR_DEFECTO);
    }

    @Override
    public List<CasoResponseDTO> listarPorCliente(Integer idCliente, Integer idPersona, int page, int size) {
        contextoSeguridad.verificarMismaPersona(idPersona);
        // N4: admin sin firma → variante por persona (nunca 403).
        Optional<Integer> firmaAdmin = contextoSeguridad.idFirmaAutenticada();
        if (contextoSeguridad.esAdmin() && firmaAdmin.isPresent()) {
            return aResponse(casoRepository.findByClienteIdAndPersonaYFirma(
                    idCliente, idPersona, firmaAdmin.get(), Paginacion.crear(page, size)));
        }
        return aResponse(casoRepository.findByClienteIdAndPersona(idCliente, idPersona, Paginacion.crear(page, size)));
    }

    @Override
    public List<CasoResponseDTO> buscarPorNombreOIdentificacionCliente(String termino, Integer idPersona) {
        return buscarPorNombreOIdentificacionCliente(termino, idPersona, 0, Paginacion.TAMANO_POR_DEFECTO);
    }

    @Override
    public List<CasoResponseDTO> buscarPorNombreOIdentificacionCliente(String termino, Integer idPersona, int page, int size) {
        contextoSeguridad.verificarMismaPersona(idPersona);
        // N4: admin sin firma → variante por persona (nunca 403).
        Optional<Integer> firmaAdmin = contextoSeguridad.idFirmaAutenticada();
        if (contextoSeguridad.esAdmin() && firmaAdmin.isPresent()) {
            return aResponse(casoRepository.buscarPorClienteNombreOIdentificacionYFirma(
                    BusquedaUtil.escaparLike(termino), idPersona, firmaAdmin.get(), Paginacion.crear(page, size)));
        }
        return aResponse(casoRepository.buscarPorClienteNombreOIdentificacion(BusquedaUtil.escaparLike(termino), idPersona, Paginacion.crear(page, size)));
    }

    @Override
    public CasoResponseDTO buscarPorId(Integer id) {
        // M25: verificarAccesoACaso ya rechaza el caso raíz.
        contextoSeguridad.verificarAccesoACaso(id);
        return casoRepository.findById(id)
                .map(this::enriquecerConFlujo)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
    }

    @Override
    @Transactional
    public void desactivarCaso(Integer id) {
        Validaciones.requerirId(id, "id");
        // M25: verificarAccesoACaso ya rechaza el caso raíz.
        contextoSeguridad.verificarAccesoACaso(id);
        // N7: desactivar un caso solo lo hace un admin o su Principal
        // autorizado (un miembro con vínculo no-Principal ya no puede).
        contextoSeguridad.exigirAdminOPrincipalAutorizado(id);

        Caso caso = casoRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        caso.setActivo(false);
        casoRepository.save(caso);
        // B3: la desactivación queda registrada en el historial, con el
        // mismo patrón que actualizar().
        registrarCambioEnHistorial(caso, contextoSeguridad.idPersonaAutenticada(),
                "Desactivación del caso.");
        // Fusión Fase 1A (A3): la desactivación es un cambio de estado y
        // queda en auditoria_seguridad (fail-closed, misma transacción).
        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_CASO_DESACTIVADO,
                "CASO", caso.getId(),
                caso.getFirma() != null ? caso.getFirma().getId() : null,
                "Caso desactivado: " + caso.getTitulo());
        // Fase 2A-2: la desactivación se notifica a los responsables del
        // caso (best-effort, después de la auditoría).
        notificarCambioEstado(caso,
                "El caso «" + caso.getTitulo() + "» fue desactivado",
                "El caso «" + caso.getTitulo() + "» fue desactivado.");
        // S4: la desactivación es solo el flag 'activo'. No hay borrado físico
        // de casos en ningún servicio (casoRepository.delete no se usa): el
        // cascade ALL de Caso.subCasos nunca se dispara desde esta capa, y el
        // trigger V3 de borrado lógico solo actúa sobre DELETE físico, que la
        // API no emite. La desactivación no se propaga a los subcasos: cada
        // subcaso se desactiva por separado, por diseño.
    }

    @Override
    @Transactional
    public void reactivarCaso(Integer id) {
        Validaciones.requerirId(id, "id");
        // Solo administradores de la firma (M9/B3). verificarAccesoACaso
        // impide además reactivar casos de otra firma y el caso raíz.
        if (!contextoSeguridad.esAdmin()) {
            throw new SecurityException("No tiene permisos para realizar esta operación.");
        }
        contextoSeguridad.verificarAccesoACaso(id);

        Caso caso = casoRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        caso.setActivo(true);
        casoRepository.save(caso);
        // Solo se reactiva el caso: nada más (ni subcasos ni vínculos).
        registrarCambioEnHistorial(caso, contextoSeguridad.idPersonaAutenticada(),
                "Reactivación del caso.");
        // Fusión Fase 1A (A3): la reactivación es un cambio de estado y
        // queda en auditoria_seguridad (fail-closed, misma transacción).
        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_CASO_REACTIVADO,
                "CASO", caso.getId(),
                caso.getFirma() != null ? caso.getFirma().getId() : null,
                "Caso reactivado: " + caso.getTitulo());
        // Fase 2A-2: la reactivación se notifica a los responsables del
        // caso (best-effort, después de la auditoría).
        notificarCambioEstado(caso,
                "El caso «" + caso.getTitulo() + "» fue reactivado",
                "El caso «" + caso.getTitulo() + "» fue reactivado.");
    }

    // =========================================================================
    // Fase 2B-1: asignación por distrito judicial + alerta en app.
    // =========================================================================

    /**
     * Asigna un abogado al caso por distrito judicial y disponibilidad.
     *
     * <h2>Regla exacta de disponibilidad</h2>
     * <p>Un abogado es candidato si cumple TODO esto:</p>
     * <ul>
     *   <li>Pertenece a la misma firma que el caso (el filtro va en la
     *       consulta; un abogado de otra firma nunca es candidato).</li>
     *   <li>Está activo: {@code abogados.activo = true} Y
     *       {@code personas.activo = true} (mismo criterio A5 de los
     *       listados de abogados).</li>
     *   <li>Tiene distrito de cobertura compatible con el distrito del
     *       caso: igualdad tras normalizar ambos (sin espacios extremos,
     *       sin distinción de mayúsculas/minúsculas; la comparación la
     *       hace la consulta JPQL). Sin tabla catálogo (decisión V9).</li>
     * </ul>
     * <p>De los candidatos se excluyen los que ya tienen un vínculo con el
     * caso: AUTORIZADO (ya trabajan el caso), RECHAZADO (fue una decisión
     * deliberada; la asignación no lo revive) y PENDIENTE de tipo
     * 'Principal' (autorizarlo crearía un segundo Principal y lo
     * bloquearía el trigger V4). Un candidato con un vínculo PENDIENTE no
     * Principal SÍ es elegible: la asignación lo autoriza en su sitio.</p>
     * <p>Desempate: menor carga — número de casos abiertos (activos) con
     * vínculo AUTORIZADO — y, a igualdad de carga, menor id de abogado
     * (determinista). No hay concepto de "disponibilidad" con horarios o
     * capacidad máxima en el modelo: activo + distrito + menor carga es la
     * aproximación documentada.</p>
     *
     * <h2>Vínculo creado</h2>
     * <p>Tipo 'Co-Abogado' (sembrado por V9), estado AUTORIZADO —nunca
     * 'Principal' (trigger V4 + guarda A8) ni PENDIENTE: quien asigna
     * (admin o Principal) ya es quien puede autorizar (C7), igual que el
     * Principal que crea {@link #guardar} al radicar. Si el elegido ya
     * tenía un vínculo PENDIENTE no Principal, se autoriza en su sitio
     * (no se crea uno nuevo: la UNIQUE persona/cliente/caso lo
     * impediría). La auto-autorización no se da: el solicitante Principal
     * ya tiene vínculo AUTORIZADO en el caso y queda excluido de los
     * candidatos. El cliente del vínculo es el del caso (vínculo
     * Principal AUTORIZADO; si no lo hay, el del primer vínculo).</p>
     *
     * <h2>Respuestas</h2>
     * <ul>
     *   <li>Sin disponibilidad: 200 con {@code asignado=false} (no es un
     *       error del cliente) + auditoría
     *       {@code ASIGNACION_DISTRITO_SIN_DISPONIBILIDAD} (fail-closed)
     *       + alerta en app a los administradores activos de la firma y
     *       al solicitante.</li>
     *   <li>Con asignación: 200 con {@code asignado=true} + auditoría
     *       {@code ASIGNACION_DISTRITO} (fail-closed, misma transacción
     *       que el vínculo) + notificación en app al abogado asignado.</li>
     *   <li>400: caso inactivo, en estado terminal o sin distrito
     *       judicial; cliente del caso inactivo. 404 neutro: caso
     *       inexistente o de otra firma (verificarAccesoACaso). 403:
     *       ni admin ni Principal autorizado. 409: caso sin cliente
     *       asociado, o carrera que viola la UNIQUE del vínculo.</li>
     * </ul>
     * <p>Las notificaciones son best-effort y se llaman DESPUÉS de guardar
     * el vínculo y auditar, a través del {@code NotificacionService}
     * inyectado por Spring (nunca por auto-invocación), igual que
     * {@link #notificarCambioEstado}: un fallo de notificación se registra
     * en log y no revierte la asignación.</p>
     */
    @Override
    @Transactional
    public AsignacionDistritoResponseDTO asignarPorDistrito(Integer idCaso) {
        Validaciones.requerirId(idCaso, "idCaso");
        // M25: verificarAccesoACaso ya rechaza el caso raíz y responde 404
        // neutro si el caso no existe o es de otra firma.
        contextoSeguridad.verificarAccesoACaso(idCaso);
        // N7: asignar solo lo hace un admin o el Principal autorizado del
        // caso (misma guarda que desactivar y que llevar a estado terminal).
        contextoSeguridad.exigirAdminOPrincipalAutorizado(idCaso);

        Caso caso = casoRepository.findById(idCaso)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        // M9: un caso inactivo no se modifica; un caso en estado terminal
        // ya no necesita abogado nuevo.
        if (!Boolean.TRUE.equals(caso.getActivo())) {
            throw new IllegalArgumentException("No se puede asignar abogado a un caso inactivo.");
        }
        if (esTerminal(caso.getEstado())) {
            throw new IllegalArgumentException("No se puede asignar abogado a un caso en estado terminal.");
        }
        String distrito = Validaciones.normalizarTextoOpcional(caso.getDistritoJudicial());
        if (distrito == null) {
            throw new IllegalArgumentException(
                    "El caso no tiene distrito judicial asignado; asígnelo primero para asignar por distrito.");
        }
        Integer idFirma = caso.getFirma() != null ? caso.getFirma().getId() : null;
        if (idFirma == null) {
            throw new EntityNotFoundException("Recurso no encontrado");
        }

        // Cliente del caso (M18: un solo cliente por caso): el del vínculo
        // 'Principal' AUTORIZADO; si no lo hay (datos viejos), el del
        // primer vínculo del caso. Sin ningún vínculo no hay cliente con
        // el que crear el vínculo de asignación (409: estado inconsistente,
        // no falta del llamador).
        List<Vinculo_Caso> vinculosDelCaso = vinculoCasoRepository
                .findVinculosDelCaso(idCaso, VinculoCaso_Repository.VINCULO_PRINCIPAL);
        Cliente cliente = vinculosDelCaso.stream()
                .filter(vc -> vc.getEstado() == EstadoVinculo.AUTORIZADO
                        && esVinculoPrincipal(vc))
                .map(Vinculo_Caso::getCliente)
                .filter(Objects::nonNull)
                .findFirst()
                .orElseGet(() -> vinculosDelCaso.stream()
                        .map(Vinculo_Caso::getCliente)
                        .filter(Objects::nonNull)
                        .findFirst()
                        .orElse(null));
        if (cliente == null) {
            throw new IllegalStateException("El caso no tiene cliente asociado; no se puede asignar abogado.");
        }
        if (!Boolean.TRUE.equals(cliente.getActivo())) {
            throw new IllegalArgumentException("El cliente del caso no está activo.");
        }

        // Vínculo que cada persona ya tiene con este caso (si lo tiene),
        // por id de persona. Un caso rara vez tiene muchos vínculos, así
        // que el mapa en memoria es más barato que una consulta por candidato.
        // Fase 2B-FIX (N1): con datos viejos multi-cliente (M18) una persona
        // puede tener VARIOS vínculos con el mismo caso; el merge NO se queda
        // con el primero que venga (el orden de findVinculosDelCaso solo
        // garantiza 'Principal' primero), sino con el más decisivo:
        // AUTORIZADO > RECHAZADO > PENDIENTE. Sin esto, un PENDIENTE que
        // llegara primero autorizaría en su sitio a alguien que YA trabaja
        // el caso (AUTORIZADO), o reviviría a alguien rechazado a propósito.
        Map<Integer, Vinculo_Caso> vinculoPorPersona = vinculosDelCaso.stream()
                .filter(vc -> vc.getPersonaFirma() != null && vc.getPersonaFirma().getId() != null)
                .collect(Collectors.toMap(
                        vc -> vc.getPersonaFirma().getId(),
                        vc -> vc,
                        CasoServiceImpl::vinculoPrevalente));

        // Candidatos (firma + activos + distrito compatible, ordenados por
        // id) y elección por menor carga, con desempate por menor id.
        List<Abogado> candidatos = abogadoRepository.findActivosPorFirmaYDistrito(idFirma, distrito);
        int examinados = candidatos.size();
        int yaVinculados = 0;
        Abogado elegido = null;
        Vinculo_Caso vinculoPendienteElegido = null;
        long cargaElegido = 0;
        for (Abogado candidato : candidatos) {
            Persona persona = candidato.getPersona();
            if (persona == null || persona.getId() == null || candidato.getId() == null) {
                continue;
            }
            Vinculo_Caso previo = vinculoPorPersona.get(persona.getId());
            if (previo != null) {
                yaVinculados++;
                // Ya vinculado y autorizado: ya trabaja el caso, no es una
                // asignación nueva. Rechazado: fue una decisión deliberada;
                // la asignación no lo revive. Principal pendiente:
                // autorizarlo crearía un segundo Principal (trigger V4).
                // Fase 2B-FIX (N2): un PENDIENTE de tipo 'SIN VÍNCULO'
                // heredado tampoco se autoriza en su sitio: la guarda M29
                // prohíbe asignar ese tipo (solo cubría la creación) y
                // autorizarlo dejaría un AUTORIZADO sin tipo de trabajo real.
                if (previo.getEstado() == EstadoVinculo.AUTORIZADO
                        || previo.getEstado() == EstadoVinculo.RECHAZADO
                        || esVinculoPrincipal(previo)
                        || esSinVinculo(previo)) {
                    continue;
                }
                // PENDIENTE no Principal: elegible; la asignación lo
                // autoriza en su sitio (no se crea un vínculo nuevo).
            }
            long carga = vinculoCasoRepository.contarCasosAbiertosAutorizados(persona.getId());
            if (elegido == null || carga < cargaElegido
                    || (carga == cargaElegido && candidato.getId() < elegido.getId())) {
                elegido = candidato;
                vinculoPendienteElegido = previo;
                cargaElegido = carga;
            }
        }

        if (elegido == null) {
            auditoriaService.registrar(
                    AuditoriaSeguridadService.ACCION_ASIGNACION_DISTRITO_SIN_DISPONIBILIDAD,
                    "CASO", caso.getId(), idFirma,
                    "Asignación por distrito sin disponibilidad: caso " + caso.getId()
                            + " (distrito " + distrito + "); candidatos examinados: "
                            + examinados + ", ya vinculados al caso: " + yaVinculados
                            + ". Alerta en app (ASIGNACION_DISTRITO) para los administradores"
                            + " de la firma y el solicitante.");
            // Best-effort y DESPUÉS del intento (que ya quedó auditado):
            // la alerta nunca revierte el intento ni crea una notificación
            // de una asignación que no ocurrió.
            notificarSinDisponibilidad(caso, distrito);
            return new AsignacionDistritoResponseDTO(
                    caso.getId(), distrito, false, null, null, null, 0, false,
                    "No hay abogado disponible en el distrito judicial " + distrito
                            + " para este caso. Se notificó a los administradores de la firma.");
        }

        Vinculo_Caso vinculo;
        boolean yaVinculado;
        if (vinculoPendienteElegido != null) {
            // Actualiza: autoriza en su sitio el vínculo PENDIENTE que el
            // abogado ya tenía con el caso (mismo cliente; nunca Principal,
            // filtrado arriba). No se crea un vínculo nuevo: la UNIQUE
            // (persona, cliente, caso) lo impediría.
            vinculoPendienteElegido.setEstado(EstadoVinculo.AUTORIZADO);
            vinculo = vinculoCasoRepository.save(vinculoPendienteElegido);
            yaVinculado = true;
        } else {
            // Crea: vínculo 'Co-Abogado' AUTORIZADO (ver javadoc del método
            // para por qué AUTORIZADO y por qué 'Co-Abogado'; V9 siembra el
            // tipo, así que su ausencia es 404 de catálogo, como en
            // crearVinculo con 'Principal').
            Vinculo tipoCoAbogado = vinculoRepository.findByNombre("Co-Abogado")
                    .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
            Vinculo_Caso nuevo = new Vinculo_Caso();
            nuevo.setCaso(caso);
            nuevo.setPersonaFirma(elegido.getPersona());
            nuevo.setCliente(cliente);
            nuevo.setVinculo(tipoCoAbogado);
            nuevo.setEstado(EstadoVinculo.AUTORIZADO);
            try {
                vinculo = vinculoCasoRepository.save(nuevo);
            } catch (DataIntegrityViolationException ex) {
                // Carrera entre dos asignaciones simultáneas al mismo
                // abogado (M3): la UNIQUE (persona, cliente, caso) la
                // detecta; se traduce a 409 con mensaje claro.
                throw new IllegalStateException(
                        "Ya existe un vínculo entre esta persona, el cliente y el caso.", ex);
            }
            yaVinculado = false;
        }

        // Historial visible del caso (11-dic-2026), misma transacción
        // que el vínculo: quién quedó asignado y por qué distrito.
        String nombreAbogadoAsignado = elegido.getPersona().getNombre()
                + " " + elegido.getPersona().getApellido();
        registrarCambioEnHistorial(caso, contextoSeguridad.idPersonaAutenticada(),
                "Abogado asignado por distrito judicial (" + distrito + "): "
                        + nombreAbogadoAsignado + ".");
        auditoriaService.registrar(
                AuditoriaSeguridadService.ACCION_ASIGNACION_DISTRITO,
                "CASO", caso.getId(), idFirma,
                "Asignación por distrito: caso " + caso.getId()
                        + " (distrito " + distrito + ") -> abogado " + elegido.getId()
                        + " (persona " + elegido.getPersona().getId() + "), carga "
                        + cargaElegido + " casos abiertos; vínculo " + vinculo.getId()
                        + (yaVinculado ? " autorizado (ya existía pendiente)." : " creado."));
        // Best-effort y DESPUÉS de guardar el vínculo y auditar.
        notificarAsignacionExitosa(caso, elegido);
        String nombreAbogado = elegido.getPersona().getNombre() + " " + elegido.getPersona().getApellido();
        return new AsignacionDistritoResponseDTO(
                caso.getId(), distrito, true, elegido.getId(),
                elegido.getPersona().getId(), nombreAbogado, cargaElegido, yaVinculado,
                "Caso asignado a " + nombreAbogado + " (distrito " + distrito + ").");
    }

    /**
     * Alerta en app por falta de disponibilidad (Fase 2B-1). Destinatarios:
     * los administradores ACTIVOS de la firma (misma definición que
     * GET /api/firmas/{id}/administradores: rol ADMINISTRADOR; el súper
     * admin es global y no recibe alertas operativas de una firma) más el
     * solicitante si está activo y no es ya uno de ellos. Se filtra en
     * Java ANTES de llamar a notificar: {@code NotificacionService.notificar}
     * NO filtra inactivos. Sin destinatarios no se crea nada (se registra
     * en log: la firma no tiene a quién avisar). Best-effort por
     * destinatario: un fallo no revierte el intento (que ya quedó
     * auditado) ni impide avisar al resto. Tipo
     * {@code ASIGNACION_DISTRITO} (reservado en V8).
     */
    private void notificarSinDisponibilidad(Caso caso, String distrito) {
        Integer idFirma = caso.getFirma() != null ? caso.getFirma().getId() : null;
        if (idFirma == null) {
            log.warn("Sin disponibilidad en el caso {}: sin firma, no hay administradores a los que avisar",
                    caso.getId());
            return;
        }
        Set<Integer> destinatarios = new LinkedHashSet<>();
        // Fase 2B-FIX (N4): la consulta trae como mucho 100 filas por
        // página (Paginacion.TAMANO_POR_DEFECTO); una firma con más de 100
        // admins dejaba a algunos sin alerta. Se pagina hasta una página
        // corta: cada página llena puede esconder otra detrás.
        int paginaAdmins = 0;
        List<Persona> administradoresPagina;
        do {
            administradoresPagina = personaRepository.findAdministradoresPorFirma(idFirma,
                    Paginacion.crear(paginaAdmins++, Paginacion.TAMANO_POR_DEFECTO));
            administradoresPagina.stream()
                    .filter(p -> Boolean.TRUE.equals(p.getActivo()))
                    .filter(p -> !contextoSeguridad.esPersonaSistema(p))
                    .map(Persona::getId)
                    .filter(Objects::nonNull)
                    .forEach(destinatarios::add);
        } while (administradoresPagina.size() == Paginacion.TAMANO_POR_DEFECTO);
        // El solicitante también recibe la alerta (aunque ya vea el 200):
        // la notificación es el registro duradero del intento fallido en
        // su bandeja, y un Principal no-admin no puede resolver la falta
        // de personal pero sí debe saber que el caso quedó sin asignar.
        try {
            Integer solicitante = contextoSeguridad.idPersonaAutenticada();
            personaRepository.findById(solicitante)
                    .filter(p -> Boolean.TRUE.equals(p.getActivo()))
                    .filter(p -> !contextoSeguridad.esPersonaSistema(p))
                    .map(Persona::getId)
                    .ifPresent(destinatarios::add);
        } catch (RuntimeException e) {
            log.warn("Sin disponibilidad en el caso {}: no se pudo resolver al solicitante: {}",
                    caso.getId(), e.getMessage());
        }
        if (destinatarios.isEmpty()) {
            log.warn("Sin disponibilidad en el caso {} (distrito {}): la firma {} no tiene administradores activos a los que avisar",
                    caso.getId(), distrito, idFirma);
            return;
        }
        String tituloCaso = caso.getTitulo() != null ? caso.getTitulo() : "sin título";
        String titulo = recortar("Sin abogado disponible para el caso «" + tituloCaso + "»",
                NotificacionService.TITULO_MAXIMO);
        String mensaje = recortar("No hay abogado disponible en el distrito judicial " + distrito
                        + " para el caso «" + tituloCaso + "» (radicado " + caso.getRadicadoInterno()
                        + "). Revisa los distritos y la disponibilidad de la firma.",
                NotificacionService.MENSAJE_MAXIMO);
        for (Integer destinatario : destinatarios) {
            try {
                notificacionService.notificar(destinatario,
                        NotificacionService.TIPO_ASIGNACION_DISTRITO, titulo, mensaje, caso.getId());
            } catch (RuntimeException e) {
                log.warn("No se pudo notificar la falta de disponibilidad del caso {} a la persona {}: {}",
                        caso.getId(), destinatario, e.getMessage());
            }
        }
    }

    /**
     * Notifica al abogado asignado (Fase 2B-1). Solo a él: el solicitante
     * ya ve el resultado en la respuesta 200 y los administradores de la
     * firma ya ven el caso en sus listados. Best-effort: un fallo no
     * revierte la asignación (que ya quedó guardada y auditada). Tipo
     * {@code ASIGNACION_DISTRITO} (reservado en V8).
     */
    private void notificarAsignacionExitosa(Caso caso, Abogado abogado) {
        Persona persona = abogado.getPersona();
        if (persona == null || persona.getId() == null
                || !Boolean.TRUE.equals(persona.getActivo())) {
            log.warn("Asignación por distrito del caso {}: el abogado {} no tiene persona activa a la que notificar",
                    caso.getId(), abogado.getId());
            return;
        }
        String tituloCaso = caso.getTitulo() != null ? caso.getTitulo() : "sin título";
        String titulo = recortar("Te asignaron el caso «" + tituloCaso + "»",
                NotificacionService.TITULO_MAXIMO);
        String mensaje = recortar("Se te asignó el caso «" + tituloCaso + "» (radicado "
                        + caso.getRadicadoInterno() + ") por distrito judicial "
                        + caso.getDistritoJudicial() + ".",
                NotificacionService.MENSAJE_MAXIMO);
        try {
            notificacionService.notificar(persona.getId(),
                    NotificacionService.TIPO_ASIGNACION_DISTRITO, titulo, mensaje, caso.getId());
        } catch (RuntimeException e) {
            log.warn("No se pudo notificar la asignación por distrito del caso {} al abogado {}: {}",
                    caso.getId(), abogado.getId(), e.getMessage());
        }
    }

    /**
     * Recorta un texto a un máximo de caracteres para no superar los
     * límites de NotificacionService (título 200, mensaje 2000): sin el
     * recorte, un título de caso largo (hasta 255) haría que notificar
     * rechazara la notificación con 400 y el aviso se perdiera en silencio
     * (el fallo solo quedaría en log, por ser best-effort).
     */
    private static String recortar(String texto, int maximo) {
        if (texto == null || texto.length() <= maximo) {
            return texto;
        }
        return texto.substring(0, Math.max(0, maximo - 3)) + "...";
    }

    /** Verdadero si el vínculo es de tipo 'Principal' (por nombre, como el resto del proyecto). */
    private static boolean esVinculoPrincipal(Vinculo_Caso vc) {
        return vc.getVinculo() != null && vc.getVinculo().getNombre() != null
                && VinculoCaso_Repository.VINCULO_PRINCIPAL.equalsIgnoreCase(vc.getVinculo().getNombre());
    }

    /**
     * Nombre del tipo de vínculo placeholder (V1): no es un tipo de trabajo
     * real y la guarda M29 prohíbe asignarlo a un caso. Mismo criterio que
     * {@code VinculoCasoServiceImpl.NOMBRE_SIN_VINCULO}; duplicado aquí a
     * propósito para no crear dependencia entre servicios (mismo patrón que
     * {@link ContextoSeguridad#exigirAdminOPrincipalAutorizado(Integer)}).
     */
    private static final String NOMBRE_SIN_VINCULO = "SIN VÍNCULO";

    /** Verdadero si el vínculo es de tipo 'SIN VÍNCULO' (por nombre, null-safe). */
    private static boolean esSinVinculo(Vinculo_Caso vc) {
        return vc.getVinculo() != null && vc.getVinculo().getNombre() != null
                && NOMBRE_SIN_VINCULO.equalsIgnoreCase(vc.getVinculo().getNombre().trim());
    }

    /**
     * Merge de {@code vinculoPorPersona} (Fase 2B-FIX, N1): entre dos
     * vínculos de la misma persona con el mismo caso se queda con el más
     * decisivo — AUTORIZADO (0) > RECHAZADO (1) > resto (2, PENDIENTE) —;
     * a igualdad de precedencia, con el primero. Sin esto, el orden
     * arbitrario de la consulta decidía cuál se veía en el bucle de
     * candidatos y un PENDIENTE podía autorizarse aunque la persona ya
     * tuviera un AUTORIZADO (o un RECHAZADO) en el caso.
     */
    private static Vinculo_Caso vinculoPrevalente(Vinculo_Caso primero, Vinculo_Caso segundo) {
        return precedenciaVinculo(primero) <= precedenciaVinculo(segundo) ? primero : segundo;
    }

    /** Precedencia de un vínculo para el merge: menor número = más decisivo. */
    private static int precedenciaVinculo(Vinculo_Caso vc) {
        if (vc.getEstado() == EstadoVinculo.AUTORIZADO) {
            return 0;
        }
        if (vc.getEstado() == EstadoVinculo.RECHAZADO) {
            return 1;
        }
        return 2;
    }

    /**
     * Crea el vínculo 'Principal' del caso recién radicado, en estado
     * AUTORIZADO (el creador autoriza su propio vínculo al radicar).
     * Migración V4: el antiguo flag 'autorizado' ya no existe; la fuente
     * de verdad es {@link Vinculo_Caso#getEstado()}.
     */
    private void crearVinculo(Caso caso, Integer idPersona, Cliente cliente) {
        // C6: el cliente debe estar activo y pertenecer a la firma del caso.
        if (!Boolean.TRUE.equals(cliente.getActivo())) {
            throw new IllegalArgumentException("El cliente no está activo.");
        }
        if (cliente.getFirma() == null || caso.getFirma() == null
                || !cliente.getFirma().getId().equals(caso.getFirma().getId())) {
            throw new EntityNotFoundException("Recurso no encontrado");
        }
        Persona persona = personaRepository.findById(idPersona)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        // El vínculo 'Principal' se busca por nombre, no por id mágico: en
        // una base nueva solo existe 'SIN VÍNCULO' y el id 2 no está garantizado.
        Vinculo tipoVinculo = vinculoRepository.findByNombre("Principal")
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));

        Vinculo_Caso vinculoCaso = new Vinculo_Caso();
        vinculoCaso.setCaso(caso);
        vinculoCaso.setPersonaFirma(persona);
        vinculoCaso.setCliente(cliente);
        vinculoCaso.setVinculo(tipoVinculo);
        vinculoCaso.setEstado(EstadoVinculo.AUTORIZADO);

        vinculoCasoRepository.save(vinculoCaso);
    }

    /**
     * Fase 2A-2: notifica un cambio de estado a los responsables del caso
     * (vínculos AUTORIZADO, sin el actor, sin inactivos; ver
     * NotificacionService.notificarResponsablesDelCaso). Best-effort: un
     * fallo de notificación se registra en log y NO revierte el cambio,
     * que ya está guardado y auditado cuando se llama aquí.
     */
    private void notificarCambioEstado(Caso caso, String titulo, String mensaje) {
        try {
            notificacionService.notificarResponsablesDelCaso(caso.getId(),
                    NotificacionService.TIPO_CAMBIO_ESTADO_CASO, titulo, mensaje);
        } catch (RuntimeException e) {
            log.warn("No se pudo notificar el cambio de estado del caso {}: {}",
                    caso.getId(), e.getMessage());
        }
    }

    private void registrarCambioEnHistorial(Caso caso, Integer idPersona, String descripcion) {
        Persona persona = personaRepository.findById(idPersona)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        Historial_Cambio historial = new Historial_Cambio();
        historial.setCaso(caso);
        historial.setPersona(persona);
        historial.setDescripcion(descripcion);
        historial.setFecha(LocalDate.now(ZONA_BOGOTA));
        historialCambioRepository.save(historial);
    }

    /**
     * V15: solo SUPER_ADMIN, ADMINISTRADOR o ABOGADO crean casos. El rol
     * se resuelve contra BD (persona del token), como esAdmin/esSuperAdmin
     * de ContextoSeguridad. Sin persona o sin rol: 403 fail-closed.
     */
    private void exigirRolQueCreaCasos() {
        String rol = personaRepository.findById(contextoSeguridad.idPersonaAutenticada())
                .map(persona -> persona.getRol() != null ? persona.getRol().getNombre() : null)
                .orElse(null);
        if (rol == null
                || !("SUPER_ADMIN".equalsIgnoreCase(rol.trim())
                        || "ADMINISTRADOR".equalsIgnoreCase(rol.trim())
                        || "ABOGADO".equalsIgnoreCase(rol.trim()))) {
            throw new SecurityException(
                    "Solo un administrador o un abogado puede crear casos.");
        }
    }

    /** Verdadero si el estado pertenece al conjunto terminal (A4). */
    private boolean esTerminal(Estado estado) {
        return estado != null && estado.getNombre() != null
                && ESTADOS_TERMINALES.contains(estado.getNombre().toUpperCase(Locale.ROOT));
    }

    /**
     * M2: convierte el resultado de un listado a DTOs, excluyendo el caso
     * raíz del sistema (id 1), que nunca se lista. Sustituye al antiguo
     * post-filtro en memoria: el filtrado por firma ya lo hace la consulta
     * JPQL en la rama admin.
     */
    private List<CasoResponseDTO> aResponse(List<Caso> casos) {
        List<Caso> visibles = casos.stream()
                .filter(c -> c.getId() != 1)
                .collect(Collectors.toList());
        // V16: insignia de etapa/flujo en una sola consulta por lote.
        Map<Integer, CasoFlujo> flujoPorCaso = flujoPorCaso(visibles);
        return visibles.stream()
                .map(caso -> conFlujo(casoMapper.toResponse(caso), flujoPorCaso.get(caso.getId())))
                .collect(Collectors.toList());
    }

    /** DTO del caso con etapaActualNombre/flujoNombre (null sin flujo). */
    private CasoResponseDTO enriquecerConFlujo(Caso caso) {
        CasoFlujo casoFlujo = caso.getId() != null
                ? Optional.ofNullable(casoFlujoRepository.findByCaso_Id(caso.getId()))
                        .orElse(Optional.empty()).orElse(null)
                : null;
        return conFlujo(casoMapper.toResponse(caso), casoFlujo);
    }

    private Map<Integer, CasoFlujo> flujoPorCaso(List<Caso> casos) {
        if (casos.isEmpty()) {
            return Map.of();
        }
        List<CasoFlujo> flujos = casoFlujoRepository.findByCaso_IdIn(
                casos.stream().map(Caso::getId).collect(Collectors.toList()));
        if (flujos == null || flujos.isEmpty()) {
            return Map.of();
        }
        return flujos.stream()
                .filter(cf -> cf.getCaso() != null && cf.getCaso().getId() != null)
                .collect(Collectors.toMap(cf -> cf.getCaso().getId(), cf -> cf,
                        (primero, segundo) -> primero));
    }

    private CasoResponseDTO conFlujo(CasoResponseDTO dto, CasoFlujo casoFlujo) {
        if (casoFlujo == null) {
            return dto;
        }
        return new CasoResponseDTO(
                dto.id(), dto.titulo(), dto.descripcion(), dto.estadoNombre(),
                dto.idEstado(), dto.subtipoNombre(), dto.idSubtipo(),
                dto.radicadoInterno(), dto.radicadoJudicial(), dto.fecha_Inicio(),
                dto.idFirma(), dto.idCasoPadre(), dto.activo(), dto.distritoJudicial(),
                casoFlujo.getEtapaActual() != null
                        ? casoFlujo.getEtapaActual().getNombre() : null,
                casoFlujo.getFlujo() != null ? casoFlujo.getFlujo().getNombre() : null,
                dto.fechaHecho(), dto.fechaNotificacion(),
                dto.fechaAudiencia(), dto.fechaEjecutoria());
    }
}
