package com.example.lexcloud.service.impl;

import com.example.lexcloud.dto.request.DocumentoRequestDTO;
import com.example.lexcloud.dto.request.PlantillaRequestDTO;
import com.example.lexcloud.dto.response.DocumentoResponseDTO;
import com.example.lexcloud.dto.response.PlantillaResponseDTO;
import com.example.lexcloud.entidades.Caso;
import com.example.lexcloud.entidades.Cliente;
import com.example.lexcloud.entidades.EstadoVinculo;
import com.example.lexcloud.entidades.Firma;
import com.example.lexcloud.entidades.Persona;
import com.example.lexcloud.entidades.PlantillaDocumento;
import com.example.lexcloud.entidades.Tipo_Documento;
import com.example.lexcloud.entidades.Vinculo_Caso;
import com.example.lexcloud.repositorios.Abogado_Repository;
import com.example.lexcloud.repositorios.Caso_Repository;
import com.example.lexcloud.repositorios.Firma_Repository;
import com.example.lexcloud.repositorios.Persona_Repository;
import com.example.lexcloud.repositorios.PlantillaDocumento_Repository;
import com.example.lexcloud.repositorios.TipoDocumento_Repository;
import com.example.lexcloud.repositorios.VinculoCaso_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import com.example.lexcloud.service.AuditoriaSeguridadService;
import com.example.lexcloud.service.DocumentoService;
import com.example.lexcloud.service.FileStorageService;
import com.example.lexcloud.service.GeneradorDocx;
import com.example.lexcloud.service.NotificacionService;
import com.example.lexcloud.service.PlantillaService;
import com.example.lexcloud.service.RenderizadorPlantilla;
import com.example.lexcloud.util.Validaciones;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Plantillas de documento (V13). Reglas de alcance, en el mismo modelo
 * de tres niveles de {@link ContextoSeguridad}:
 *
 * <ul>
 *   <li>SUPER_ADMIN: ve y gestiona todas; crea globales (idFirma null)
 *       o de cualquier firma.</li>
 *   <li>ADMINISTRADOR con firma: ve globales + las de su firma; crea y
 *       gestiona solo las de su firma (nunca globales ni de otra firma:
 *       al crear, idFirma null se entiende su firma).</li>
 *   <li>Admin bootstrap sin firma (legado): como el súper admin, igual
 *       que en {@code verificarMismaFirma}.</li>
 *   <li>ABOGADO y demás personal: lista y genera; no crea ni edita.</li>
 *   <li>CLIENTE: 403 siempre ({@code exigirPersonalDeFirma}, G1).</li>
 *   <li>Plantilla de otra firma: 404 neutro, indistinguible de
 *       inexistente, como el resto de recursos por firma.</li>
 * </ul>
 *
 * <p>Generación: acceso al caso con la misma guarda que documentos,
 * plantilla activa y visible para la firma DEL CASO (global o de esa
 * firma), .docx con POI guardado vía {@link FileStorageService} y
 * registrado con {@link DocumentoService#guardar} para reutilizar sus
 * validaciones. Auditoría DOCUMENTO_GENERADO fail-closed en la misma
 * transacción que el registro; si algo revierte, el archivo subido se
 * compensa borrándolo (A11, mismo patrón que la subida manual). La
 * notificación a responsables es la misma de documento subido,
 * best-effort y tras el commit.</p>
 */
@Service
@Transactional(readOnly = true)
public class PlantillaServiceImpl implements PlantillaService {

    private static final Logger log = LoggerFactory.getLogger(PlantillaServiceImpl.class);

    private static final ZoneId ZONA_COLOMBIA = ZoneId.of("America/Bogota");
    private static final Locale LOCALE_ES_CO = Locale.forLanguageTag("es-CO");
    private static final DateTimeFormatter FECHA_LARGA =
            DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy", LOCALE_ES_CO);
    private static final DateTimeFormatter FECHA_CORTA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy", LOCALE_ES_CO);
    private static final String CONTENT_TYPE_DOCX =
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document";

    private final PlantillaDocumento_Repository plantillaRepository;
    private final Caso_Repository casoRepository;
    private final Firma_Repository firmaRepository;
    private final Persona_Repository personaRepository;
    private final Abogado_Repository abogadoRepository;
    private final VinculoCaso_Repository vinculoCasoRepository;
    private final TipoDocumento_Repository tipoDocumentoRepository;
    private final DocumentoService documentoService;
    private final FileStorageService fileStorageService;
    private final NotificacionService notificacionService;
    private final AuditoriaSeguridadService auditoriaService;
    private final ContextoSeguridad contextoSeguridad;

    public PlantillaServiceImpl(PlantillaDocumento_Repository plantillaRepository,
                                Caso_Repository casoRepository,
                                Firma_Repository firmaRepository,
                                Persona_Repository personaRepository,
                                Abogado_Repository abogadoRepository,
                                VinculoCaso_Repository vinculoCasoRepository,
                                TipoDocumento_Repository tipoDocumentoRepository,
                                DocumentoService documentoService,
                                FileStorageService fileStorageService,
                                NotificacionService notificacionService,
                                AuditoriaSeguridadService auditoriaService,
                                ContextoSeguridad contextoSeguridad) {
        this.plantillaRepository = plantillaRepository;
        this.casoRepository = casoRepository;
        this.firmaRepository = firmaRepository;
        this.personaRepository = personaRepository;
        this.abogadoRepository = abogadoRepository;
        this.vinculoCasoRepository = vinculoCasoRepository;
        this.tipoDocumentoRepository = tipoDocumentoRepository;
        this.documentoService = documentoService;
        this.fileStorageService = fileStorageService;
        this.notificacionService = notificacionService;
        this.auditoriaService = auditoriaService;
        this.contextoSeguridad = contextoSeguridad;
    }

    // =========================================================================
    // Lectura
    // =========================================================================

    @Override
    public List<PlantillaResponseDTO> listar() {
        contextoSeguridad.exigirPersonalDeFirma();
        List<PlantillaDocumento> plantillas;
        if (esGlobal()) {
            plantillas = plantillaRepository.findTodasOrdenadas();
        } else {
            Optional<Integer> firma = contextoSeguridad.idFirmaAutenticada();
            plantillas = firma.isPresent()
                    ? plantillaRepository.findVisiblesParaFirma(firma.get())
                    : plantillaRepository.findByIdFirmaIsNullOrderByNombreAsc();
        }
        return plantillas.stream().map(this::aResponse).toList();
    }

    @Override
    public PlantillaResponseDTO buscarPorId(Integer id) {
        contextoSeguridad.exigirPersonalDeFirma();
        return aResponse(cargarVisible(id));
    }

    // =========================================================================
    // Escritura (solo admin, con alcance)
    // =========================================================================

    @Override
    @Transactional
    public PlantillaResponseDTO crear(PlantillaRequestDTO request) {
        contextoSeguridad.exigirPersonalDeFirma();
        exigirAdmin();
        Validaciones.requerirNoNulo(request, "request");
        String nombre = Validaciones.requerirNoBlank(request.nombre(), "nombre").trim();
        String contenido = Validaciones.requerirNoBlank(request.contenido(), "contenido");

        Integer idFirma = resolverAlcanceCreacion(request.idFirma());
        exigirNombreLibre(nombre, idFirma, null);

        PlantillaDocumento plantilla = new PlantillaDocumento();
        plantilla.setNombre(nombre);
        plantilla.setDescripcion(textoONulo(request.descripcion()));
        plantilla.setContenido(contenido);
        plantilla.setIdFirma(idFirma);
        plantilla.setActivo(request.activo() == null || request.activo());
        PlantillaDocumento guardada = plantillaRepository.save(plantilla);

        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_PLANTILLA_CREADA,
                "PLANTILLA", guardada.getId(), idFirma,
                "Plantilla creada: " + guardada.getNombre()
                        + (idFirma == null ? " (global)" : " (firma " + idFirma + ")"));
        return aResponse(guardada);
    }

    @Override
    @Transactional
    public PlantillaResponseDTO actualizar(Integer id, PlantillaRequestDTO request) {
        contextoSeguridad.exigirPersonalDeFirma();
        exigirAdmin();
        Validaciones.requerirNoNulo(request, "request");
        String nombre = Validaciones.requerirNoBlank(request.nombre(), "nombre").trim();
        String contenido = Validaciones.requerirNoBlank(request.contenido(), "contenido");

        PlantillaDocumento plantilla = cargarGestionable(id);
        // El alcance no se mueve al editar: una plantilla de firma no se
        // vuelve global ni cambia de firma por esta vía (crear otra en
        // el alcance destino y desactivar esta). Si el DTO trae un
        // idFirma distinto del actual, se rechaza en vez de ignorarlo
        // en silencio.
        if (request.idFirma() != null && !request.idFirma().equals(plantilla.getIdFirma())) {
            throw new IllegalArgumentException(
                    "El alcance de una plantilla no se puede cambiar al editarla.");
        }
        exigirNombreLibre(nombre, plantilla.getIdFirma(), plantilla.getId());

        plantilla.setNombre(nombre);
        plantilla.setDescripcion(textoONulo(request.descripcion()));
        plantilla.setContenido(contenido);
        if (request.activo() != null) {
            plantilla.setActivo(request.activo());
        }
        PlantillaDocumento guardada = plantillaRepository.save(plantilla);

        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_PLANTILLA_ACTUALIZADA,
                "PLANTILLA", guardada.getId(), guardada.getIdFirma(),
                "Plantilla actualizada: " + guardada.getNombre());
        return aResponse(guardada);
    }

    @Override
    @Transactional
    public void desactivar(Integer id) {
        contextoSeguridad.exigirPersonalDeFirma();
        exigirAdmin();
        PlantillaDocumento plantilla = cargarGestionable(id);
        if (!Boolean.TRUE.equals(plantilla.getActivo())) {
            return; // ya inactiva: idempotente, sin auditoría duplicada
        }
        plantilla.setActivo(false);
        plantillaRepository.save(plantilla);
        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_PLANTILLA_DESACTIVADA,
                "PLANTILLA", plantilla.getId(), plantilla.getIdFirma(),
                "Plantilla desactivada: " + plantilla.getNombre());
    }


    @Override
    @Transactional
    public PlantillaResponseDTO duplicar(Integer id) {
        contextoSeguridad.exigirPersonalDeFirma();
        exigirAdmin();
        // Visible para mí (global o de mi firma; súper admin: cualquiera).
        // Otra firma o inexistente: 404 neutro, como la lectura.
        PlantillaDocumento origen = cargarVisible(id);

        // Destino: la firma del administrador. El súper admin (y el
        // bootstrap) no tienen firma propia: la copia queda en el mismo
        // alcance del original (global -> global, firma -> esa firma).
        Integer idFirmaDestino = esGlobal()
                ? origen.getIdFirma()
                : contextoSeguridad.idFirmaAutenticadaRequerida();

        PlantillaDocumento copia = new PlantillaDocumento();
        copia.setNombre(nombreCopiaLibre(origen.getNombre(), idFirmaDestino));
        copia.setDescripcion(origen.getDescripcion());
        copia.setContenido(origen.getContenido());
        copia.setIdFirma(idFirmaDestino);
        copia.setActivo(true);
        PlantillaDocumento guardada = plantillaRepository.save(copia);

        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_PLANTILLA_CREADA,
                "PLANTILLA", guardada.getId(), idFirmaDestino,
                "Plantilla duplicada desde «" + origen.getNombre() + "» (id "
                        + origen.getId() + ") como «" + guardada.getNombre() + "»"
                        + (idFirmaDestino == null ? " (global)" : " (firma " + idFirmaDestino + ")"));
        return aResponse(guardada);
    }

    /**
     * Nombre libre para la copia en el alcance destino: «&lt;nombre&gt;
     * (copia)», y si choca «(copia 2)», «(copia 3)»... La unicidad se
     * comprueba con la misma consulta del crear/editar (sin distinción de
     * mayúsculas); el nombre se recorta para no superar los 150 caracteres
     * de la columna.
     */
    private String nombreCopiaLibre(String nombreOrigen, Integer idFirmaDestino) {
        String base = nombreOrigen == null ? "Plantilla" : nombreOrigen.trim();
        for (int intento = 1; intento <= 100; intento++) {
            String sufijo = intento == 1 ? " (copia)" : " (copia " + intento + ")";
            String candidato = base.length() + sufijo.length() > 150
                    ? base.substring(0, 150 - sufijo.length()).trim() + sufijo
                    : base + sufijo;
            if (plantillaRepository.contarDuplicadas(candidato, idFirmaDestino, null) == 0) {
                return candidato;
            }
        }
        throw new IllegalStateException(
                "Ya existen demasiadas copias de esta plantilla en este alcance.");
    }

    // =========================================================================
    // Generación desde un caso
    // =========================================================================

    @Override
    @Transactional
    public DocumentoResponseDTO generarDocumento(Integer idCaso, Integer idPlantilla) {
        // Misma guarda que subir/listar documentos (403 CLIENTE, 404 sin
        // acceso o caso inexistente).
        contextoSeguridad.verificarAccesoACaso(idCaso);
        Validaciones.requerirId(idPlantilla, "idPlantilla");

        Caso caso = casoRepository.findById(idCaso)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        // M9: no se generan documentos en un caso inactivo.
        if (!Boolean.TRUE.equals(caso.getActivo())) {
            throw new IllegalArgumentException("No se puede generar un documento en un caso inactivo.");
        }
        Firma firma = caso.getFirma();
        if (firma == null || firma.getNit() == null) {
            throw new IllegalStateException("El caso no tiene una firma válida para guardar el documento.");
        }

        PlantillaDocumento plantilla = plantillaRepository.findById(idPlantilla)
                .filter(p -> Boolean.TRUE.equals(p.getActivo()))
                .filter(p -> p.getIdFirma() == null || p.getIdFirma().equals(firma.getId()))
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));

        String texto = RenderizadorPlantilla.renderizar(
                plantilla.getContenido(), variablesDelCaso(caso));
        byte[] docx = GeneradorDocx.generar(plantilla.getNombre(), texto);

        LocalDate hoy = LocalDate.now(ZONA_COLOMBIA);
        String nombreDocumento = plantilla.getNombre()
                + " — " + caso.getRadicadoInterno()
                + " — " + hoy + ".docx";
        if (nombreDocumento.length() > 255) {
            nombreDocumento = nombreDocumento.substring(0, 250) + ".docx";
        }
        Tipo_Documento tipo = resolverTipoDocumento(plantilla.getNombre());

        // A11: la subida al storage no es transaccional; si el registro
        // o la auditoría revierten, el archivo se compensa borrándolo.
        String ruta = fileStorageService.guardarBytes(
                docx, nombreDocumento, CONTENT_TYPE_DOCX, "firma_" + firma.getNit().trim());
        try {
            DocumentoResponseDTO generado = documentoService.guardar(
                    new DocumentoRequestDTO(idCaso, nombreDocumento,
                            "Generado desde la plantilla «" + plantilla.getNombre() + "».",
                            tipo.getId(), firma.getNit()),
                    ruta, docx.length,
                    // Historial visible del caso, misma transacción que el
                    // registro (lo escribe DocumentoService.guardar).
                    "Documento generado desde plantilla: " + plantilla.getNombre()
                            + " — " + nombreDocumento);
            // Fail-closed, misma transacción que el registro.
            auditoriaService.registrar(AuditoriaSeguridadService.ACCION_DOCUMENTO_GENERADO,
                    "DOCUMENTO", generado.id(), firma.getId(),
                    "Documento generado desde la plantilla «" + plantilla.getNombre()
                            + "» en el caso " + caso.getRadicadoInterno()
                            + ": " + generado.nombre());
            notificarTrasCommit(generado);
            return generado;
        } catch (RuntimeException e) {
            try {
                fileStorageService.eliminarArchivo(ruta);
            } catch (Exception ex) {
                log.warn("No se pudo borrar el archivo huérfano {} tras fallar la generación: {}",
                        ruta, ex.getMessage());
            }
            throw e;
        }
    }

    /**
     * Notificación a responsables, la misma de documento subido
     * (best-effort). Va tras el commit: dentro de la transacción, la
     * notificación (REQUIRES_NEW) quedaría confirmada aunque el
     * documento revirtiera después.
     */
    private void notificarTrasCommit(DocumentoResponseDTO generado) {
        Runnable notificar = () -> {
            try {
                String tituloCaso = (generado.tituloCaso() == null || generado.tituloCaso().isBlank())
                        ? "sin título" : generado.tituloCaso();
                notificacionService.notificarResponsablesDelCaso(generado.id_Caso(),
                        NotificacionService.TIPO_DOCUMENTO_SUBIDO,
                        "Nuevo documento en el caso «" + tituloCaso + "»",
                        "Se generó el documento «" + generado.nombre()
                                + "» en el caso «" + tituloCaso + "».");
            } catch (RuntimeException e) {
                log.warn("No se pudo notificar el documento generado {}: {}",
                        generado.id(), e.getMessage());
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

    // =========================================================================
    // Variables del caso
    // =========================================================================

    /**
     * Valores del catálogo de {@link RenderizadorPlantilla} para un
     * caso. Cliente y abogado salen del vínculo Principal AUTORIZADO;
     * si no hay Principal, del primer vínculo autorizado; el abogado,
     * en último caso, es quien genera. Lo que no exista queda ausente
     * del mapa y el renderizador deja «[sin dato: ...]».
     */
    private Map<String, String> variablesDelCaso(Caso caso) {
        Map<String, String> variables = new HashMap<>();
        LocalDate hoy = LocalDate.now(ZONA_COLOMBIA);
        variables.put("fecha.hoy", capitalizar(FECHA_LARGA.format(hoy)));
        variables.put("fecha.hoyCorta", FECHA_CORTA.format(hoy));

        variables.put("caso.titulo", caso.getTitulo());
        variables.put("caso.descripcion", caso.getDescripcion());
        variables.put("caso.radicadoInterno", caso.getRadicadoInterno());
        variables.put("caso.radicadoJudicial", caso.getRadicadoJudicial());
        variables.put("caso.distrito", caso.getDistritoJudicial());
        if (caso.getEstado() != null) {
            variables.put("caso.estado", caso.getEstado().getNombre());
        }
        if (caso.getSubtipo_Caso() != null) {
            variables.put("caso.subtipo", caso.getSubtipo_Caso().getNombre());
            if (caso.getSubtipo_Caso().getTipoCaso() != null) {
                variables.put("caso.tipo", caso.getSubtipo_Caso().getTipoCaso().getNombre());
            }
        }
        if (caso.getFecha_Inicio() != null) {
            variables.put("caso.fechaInicio", FECHA_CORTA.format(caso.getFecha_Inicio()));
        }

        Firma firma = caso.getFirma();
        if (firma != null) {
            variables.put("firma.nombre", firma.getNombre());
            variables.put("firma.nit", firma.getNit());
        }

        Vinculo_Caso vinculo = vinculoDeReferencia(caso.getId());
        Cliente cliente = vinculo != null ? vinculo.getCliente() : null;
        if (cliente != null) {
            variables.put("cliente.nombre", nombreCliente(cliente));
            variables.put("cliente.cedula", cliente.getIdentificacion());
            variables.put("cliente.telefono", primerNoBlank(
                    cliente.getTelefonoMovil(),
                    cliente.getTelefonoResidencia(),
                    cliente.getTelefonoOficina()));
            variables.put("cliente.correo", cliente.getCorreo());
            variables.put("cliente.direccion", cliente.getDireccionResidencia());
            variables.put("cliente.ciudad", cliente.getCiudadResidencia());
        }

        Persona abogadoPersona = vinculo != null ? vinculo.getPersonaFirma() : null;
        if (abogadoPersona == null) {
            abogadoPersona = personaRepository
                    .findById(contextoSeguridad.idPersonaAutenticada()).orElse(null);
        }
        if (abogadoPersona != null) {
            variables.put("abogado.nombre",
                    (abogadoPersona.getNombre() + " " + abogadoPersona.getApellido()).trim());
            variables.put("abogado.cedula", abogadoPersona.getCc());
            variables.put("abogado.telefono", abogadoPersona.getTelefono());
            abogadoRepository.findByPersonaId(abogadoPersona.getId())
                    .ifPresent(abogado -> variables.put(
                            "abogado.tarjetaProfesional", abogado.getTarjeta_Profesional()));
        }
        return variables;
    }

    /** Vínculo Principal autorizado del caso; si no hay, el primer autorizado. */
    private Vinculo_Caso vinculoDeReferencia(Integer idCaso) {
        List<Vinculo_Caso> principales = vinculoCasoRepository.findPrincipalesDelCaso(
                idCaso, EstadoVinculo.AUTORIZADO, VinculoCaso_Repository.VINCULO_PRINCIPAL);
        if (!principales.isEmpty()) {
            return principales.get(0);
        }
        List<Vinculo_Caso> asignados = vinculoCasoRepository
                .findPersonalAsignadoAlCaso(idCaso, EstadoVinculo.AUTORIZADO);
        return asignados.isEmpty() ? null : asignados.get(0);
    }

    private static String nombreCliente(Cliente cliente) {
        StringBuilder nombre = new StringBuilder();
        for (String parte : new String[]{cliente.getNombres(),
                cliente.getPrimerApellido(), cliente.getSegundoApellido()}) {
            if (parte != null && !parte.isBlank()) {
                if (!nombre.isEmpty()) {
                    nombre.append(' ');
                }
                nombre.append(parte.trim());
            }
        }
        return nombre.toString();
    }

    private static String primerNoBlank(String... valores) {
        for (String valor : valores) {
            if (valor != null && !valor.isBlank()) {
                return valor;
            }
        }
        return null;
    }

    private static String capitalizar(String texto) {
        if (texto == null || texto.isEmpty()) {
            return texto;
        }
        return Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
    }

    /**
     * Tipo de documento del generado, por el nombre de la plantilla
     * (Poder/Contrato/Demanda) y «Otro» por defecto. V13 siembra el
     * catálogo mínimo; si aun así está vacío, error claro en vez de un
     * 500 por FK.
     */
    private Tipo_Documento resolverTipoDocumento(String nombrePlantilla) {
        String nombre = nombrePlantilla == null ? "" : nombrePlantilla.toLowerCase(Locale.ROOT);
        String buscado = nombre.contains("poder") ? "Poder"
                : nombre.contains("contrato") ? "Contrato"
                : nombre.contains("demanda") ? "Demanda"
                : "Otro";
        return tipoDocumentoRepository.findByNombreIgnoreCase(buscado)
                .or(() -> tipoDocumentoRepository.findByNombreIgnoreCase("Otro"))
                .or(() -> tipoDocumentoRepository.findAll().stream().findFirst())
                .orElseThrow(() -> new IllegalStateException(
                        "No hay tipos de documento configurados para guardar el documento generado."));
    }

    // =========================================================================
    // Alcance y guardas
    // =========================================================================

    /** Súper admin o admin bootstrap sin firma: alcance global. */
    private boolean esGlobal() {
        return contextoSeguridad.esSuperAdmin()
                || (contextoSeguridad.esAdmin()
                        && contextoSeguridad.idFirmaAutenticada().isEmpty());
    }

    private void exigirAdmin() {
        if (!contextoSeguridad.esAdmin()) {
            throw new SecurityException("Solo un administrador puede gestionar plantillas.");
        }
    }

    /**
     * Alcance destino al crear. Global: el idFirma del DTO (null =
     * global; con valor, la firma debe existir y no ser la del
     * sistema). Admin de firma: siempre su firma; pedir otra es 403 y
     * pedir null NO crea una global.
     */
    private Integer resolverAlcanceCreacion(Integer idFirmaSolicitada) {
        if (esGlobal()) {
            if (idFirmaSolicitada == null) {
                return null;
            }
            Firma firma = firmaRepository.findById(idFirmaSolicitada)
                    .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
            if (contextoSeguridad.esFirmaSistema(firma)) {
                throw new IllegalArgumentException("No se pueden crear plantillas en la firma del sistema.");
            }
            return firma.getId();
        }
        Integer propia = contextoSeguridad.idFirmaAutenticadaRequerida();
        if (idFirmaSolicitada != null && !idFirmaSolicitada.equals(propia)) {
            throw new SecurityException("No tiene permisos para crear plantillas en otra firma.");
        }
        return propia;
    }

    /** Plantilla visible para mí (lectura); si no, 404 neutro. */
    private PlantillaDocumento cargarVisible(Integer id) {
        Validaciones.requerirId(id, "id");
        PlantillaDocumento plantilla = plantillaRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        if (esGlobal() || plantilla.getIdFirma() == null) {
            return plantilla;
        }
        Optional<Integer> firma = contextoSeguridad.idFirmaAutenticada();
        if (firma.isPresent() && firma.get().equals(plantilla.getIdFirma())) {
            return plantilla;
        }
        throw new EntityNotFoundException("Recurso no encontrado");
    }

    /**
     * Plantilla que puedo gestionar (editar/desactivar): global solo
     * para alcance global; de firma, solo su administrador. Fuera de
     * alcance: 404 neutro, como si no existiera.
     */
    private PlantillaDocumento cargarGestionable(Integer id) {
        PlantillaDocumento plantilla = cargarVisible(id);
        if (esGlobal()) {
            return plantilla;
        }
        Integer propia = contextoSeguridad.idFirmaAutenticadaRequerida();
        if (!propia.equals(plantilla.getIdFirma())) {
            throw new EntityNotFoundException("Recurso no encontrado");
        }
        return plantilla;
    }

    private void exigirNombreLibre(String nombre, Integer idFirma, Integer idExcluir) {
        if (plantillaRepository.contarDuplicadas(nombre, idFirma, idExcluir) > 0) {
            throw new IllegalStateException(
                    "Ya existe una plantilla con ese nombre en este alcance.");
        }
    }

    private static String textoONulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }

    private PlantillaResponseDTO aResponse(PlantillaDocumento plantilla) {
        String nombreFirma = plantilla.getIdFirma() == null ? null
                : firmaRepository.findById(plantilla.getIdFirma())
                        .map(Firma::getNombre).orElse(null);
        return new PlantillaResponseDTO(
                plantilla.getId(),
                plantilla.getNombre(),
                plantilla.getDescripcion(),
                plantilla.getContenido(),
                plantilla.getIdFirma(),
                nombreFirma,
                plantilla.getIdFirma() == null,
                plantilla.getActivo(),
                plantilla.getCreadaEn(),
                plantilla.getActualizadaEn());
    }
}
