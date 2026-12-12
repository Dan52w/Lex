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
import com.example.lexcloud.entidades.CasoCampoExtra;
import com.example.lexcloud.entidades.PlantillaDocumento;
import com.example.lexcloud.entidades.TipoCampoRama;
import com.example.lexcloud.entidades.Tipo_Documento;
import com.example.lexcloud.entidades.Vinculo_Caso;
import com.example.lexcloud.repositorios.Abogado_Repository;
import com.example.lexcloud.repositorios.CasoCampoExtra_Repository;
import com.example.lexcloud.repositorios.Caso_Repository;
import com.example.lexcloud.repositorios.Firma_Repository;
import com.example.lexcloud.repositorios.Persona_Repository;
import com.example.lexcloud.repositorios.PlantillaDocumento_Repository;
import com.example.lexcloud.repositorios.TipoCaso_Repository;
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
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * Plantillas de documento (V13; personales y tipografía en V14).
 * Reglas de alcance, en el mismo modelo de niveles de
 * {@link ContextoSeguridad}:
 *
 * <ul>
 *   <li>SUPER_ADMIN: ve y gestiona todas; crea globales, de cualquier
 *       firma o personales propias.</li>
 *   <li>ADMINISTRADOR con firma: ve globales + las de su firma + sus
 *       personales; crea de su firma o personales propias y gestiona
 *       esas (nunca globales ni de otra firma).</li>
 *   <li>Admin bootstrap sin firma (legado): como el súper admin, igual
 *       que en {@code verificarMismaFirma}.</li>
 *   <li>ABOGADO y demás personal (secretaría): ve globales + las de su
 *       firma + sus personales; crea y gestiona SOLO sus personales.</li>
 *   <li>CLIENTE: 403 siempre ({@code exigirPersonalDeFirma}, G1).</li>
 *   <li>Plantilla de otra firma o personal de otro: 404 neutro,
 *       indistinguible de inexistente, como el resto de recursos por
 *       firma. Pedir un alcance no permitido para el rol al crear o
 *       duplicar: 403.</li>
 * </ul>
 *
 * <p>Tipografía (V14): fuente de lista blanca y tamaño 9-16, validados
 * aquí (fuera = 400); el .docx generado los aplica al título (+2) y
 * al cuerpo.</p>
 *
 * <p>Generación: acceso al caso con la misma guarda que documentos,
 * plantilla activa global, de la firma DEL CASO o personal de quien
 * genera, .docx con POI guardado vía {@link FileStorageService} y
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
    /** Fuentes permitidas en el .docx (escritos jurídicos habituales). */
    static final List<String> FUENTES_PERMITIDAS = List.of(
            "Calibri", "Arial", "Times New Roman", "Garamond",
            "Georgia", "Courier New", "Verdana", "Tahoma");
    private static final String FUENTE_DEFECTO = "Calibri";
    private static final int TAMANO_MINIMO = 9;
    private static final int TAMANO_MAXIMO = 16;
    private static final int TAMANO_DEFECTO = 11;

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
    private final TipoCaso_Repository tipoCasoRepository;
    private final CasoCampoExtra_Repository casoCampoExtraRepository;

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
                                ContextoSeguridad contextoSeguridad,
                                TipoCaso_Repository tipoCasoRepository,
                                CasoCampoExtra_Repository casoCampoExtraRepository) {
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
        this.tipoCasoRepository = tipoCasoRepository;
        this.casoCampoExtraRepository = casoCampoExtraRepository;
    }

    // =========================================================================
    // Lectura
    // =========================================================================

    @Override
    public List<PlantillaResponseDTO> listar(Integer idTipoCaso, Integer idCaso) {
        contextoSeguridad.exigirPersonalDeFirma();
        // Fase 3: con idCaso se listan para generar desde ese caso: las
        // de su rama primero con recomendada=true. Guardas de caso como
        // en documentos (CLIENTE 403, sin acceso 404 neutro).
        Integer idRamaCaso = null;
        if (idCaso != null) {
            contextoSeguridad.verificarAccesoACaso(idCaso);
            Caso caso = casoRepository.findById(idCaso)
                    .orElseThrow(() -> new EntityNotFoundException(
                            "Recurso no encontrado"));
            if (caso.getSubtipo_Caso() != null
                    && caso.getSubtipo_Caso().getTipoCaso() != null) {
                idRamaCaso = caso.getSubtipo_Caso().getTipoCaso().getId();
            }
        }
        List<PlantillaDocumento> plantillas;
        if (esGlobal()) {
            plantillas = plantillaRepository.findTodasOrdenadas();
        } else {
            Integer yo = contextoSeguridad.idPersonaAutenticada();
            Optional<Integer> firma = contextoSeguridad.idFirmaAutenticada();
            plantillas = firma.isPresent()
                    ? plantillaRepository.findVisiblesParaFirmaYPersona(firma.get(), yo)
                    : plantillaRepository.findGlobalesYPersonales(yo);
        }
        if (idTipoCaso != null) {
            plantillas = plantillas.stream()
                    .filter(p -> idTipoCaso.equals(p.getIdTipoCaso()))
                    .toList();
        }
        Map<Integer, String> nombresRama = new HashMap<>();
        Integer ramaCaso = idRamaCaso;
        List<PlantillaResponseDTO> resultado = plantillas.stream()
                .map(p -> aResponse(p, nombresRama,
                        ramaCaso != null && ramaCaso.equals(p.getIdTipoCaso())))
                .collect(java.util.stream.Collectors.toCollection(
                        java.util.ArrayList::new));
        if (ramaCaso != null) {
            // Recomendadas primero; el resto conserva el orden histórico
            // (sort estable).
            resultado.sort(Comparator.comparing(
                    dto -> !Boolean.TRUE.equals(dto.recomendada())));
        }
        return resultado;
    }

    @Override
    public PlantillaResponseDTO buscarPorId(Integer id) {
        contextoSeguridad.exigirPersonalDeFirma();
        return aResponse(cargarVisible(id));
    }

    // =========================================================================
    // Escritura (alcance validado contra el rol)
    // =========================================================================

    @Override
    @Transactional
    public PlantillaResponseDTO crear(PlantillaRequestDTO request) {
        contextoSeguridad.exigirPersonalDeFirma();
        Validaciones.requerirNoNulo(request, "request");
        String nombre = Validaciones.requerirNoBlank(request.nombre(), "nombre").trim();
        String contenido = Validaciones.requerirNoBlank(request.contenido(), "contenido");

        Alcance destino = resolverAlcanceCreacion(request.alcance(), request.idFirma());
        exigirNombreLibre(nombre, destino, null);

        PlantillaDocumento plantilla = new PlantillaDocumento();
        plantilla.setNombre(nombre);
        plantilla.setDescripcion(textoONulo(request.descripcion()));
        plantilla.setContenido(contenido);
        plantilla.setIdTipoCaso(validarIdTipoCaso(
                request.idTipoCaso(), plantilla.getIdTipoCaso()));
        plantilla.setIdFirma(destino.idFirma());
        plantilla.setIdPersona(destino.idPersona());
        plantilla.setIdTipoCaso(validarIdTipoCaso(request.idTipoCaso(), null));
        plantilla.setFuente(validarFuente(request.fuente(), FUENTE_DEFECTO));
        plantilla.setTamanoFuente(validarTamano(request.tamanoFuente(), TAMANO_DEFECTO));
        plantilla.setActivo(request.activo() == null || request.activo());
        PlantillaDocumento guardada = plantillaRepository.save(plantilla);

        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_PLANTILLA_CREADA,
                "PLANTILLA", guardada.getId(), destino.idFirma(),
                "Plantilla creada: " + guardada.getNombre()
                        + " (" + destino.descripcion() + ")");
        return aResponse(guardada);
    }

    @Override
    @Transactional
    public PlantillaResponseDTO actualizar(Integer id, PlantillaRequestDTO request) {
        contextoSeguridad.exigirPersonalDeFirma();
        Validaciones.requerirNoNulo(request, "request");
        String nombre = Validaciones.requerirNoBlank(request.nombre(), "nombre").trim();
        String contenido = Validaciones.requerirNoBlank(request.contenido(), "contenido");

        PlantillaDocumento plantilla = cargarGestionable(id);
        // El alcance no se mueve al editar: una personal no se vuelve de
        // firma ni una de firma global por esta vía (duplicar al alcance
        // destino y desactivar esta). Si el DTO trae un alcance o un
        // idFirma distinto del actual, se rechaza en vez de ignorarlo
        // en silencio.
        Alcance actual = alcanceDe(plantilla);
        String alcancePedido = normalizarAlcance(request.alcance());
        if (alcancePedido != null && !alcancePedido.equals(actual.tipo())) {
            throw new IllegalArgumentException(
                    "El alcance de una plantilla no se puede cambiar al editarla.");
        }
        if (request.idFirma() != null && !request.idFirma().equals(plantilla.getIdFirma())) {
            throw new IllegalArgumentException(
                    "El alcance de una plantilla no se puede cambiar al editarla.");
        }
        exigirNombreLibre(nombre, actual, plantilla.getId());

        plantilla.setNombre(nombre);
        plantilla.setDescripcion(textoONulo(request.descripcion()));
        plantilla.setContenido(contenido);
        plantilla.setFuente(validarFuente(request.fuente(),
                plantilla.getFuente() == null ? FUENTE_DEFECTO : plantilla.getFuente()));
        plantilla.setTamanoFuente(validarTamano(request.tamanoFuente(),
                plantilla.getTamanoFuente() == null ? TAMANO_DEFECTO : plantilla.getTamanoFuente()));
        if (request.activo() != null) {
            plantilla.setActivo(request.activo());
        }
        PlantillaDocumento guardada = plantillaRepository.save(plantilla);

        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_PLANTILLA_ACTUALIZADA,
                "PLANTILLA", guardada.getId(), guardada.getIdFirma(),
                "Plantilla actualizada: " + guardada.getNombre()
                        + " (" + actual.descripcion() + ")");
        return aResponse(guardada);
    }

    @Override
    @Transactional
    public void desactivar(Integer id) {
        contextoSeguridad.exigirPersonalDeFirma();
        PlantillaDocumento plantilla = cargarGestionable(id);
        if (!Boolean.TRUE.equals(plantilla.getActivo())) {
            return; // ya inactiva: idempotente, sin auditoría duplicada
        }
        plantilla.setActivo(false);
        plantillaRepository.save(plantilla);
        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_PLANTILLA_DESACTIVADA,
                "PLANTILLA", plantilla.getId(), plantilla.getIdFirma(),
                "Plantilla desactivada: " + plantilla.getNombre()
                        + " (" + alcanceDe(plantilla).descripcion() + ")");
    }


    @Override
    @Transactional
    public PlantillaResponseDTO duplicar(Integer id, String alcanceSolicitado) {
        contextoSeguridad.exigirPersonalDeFirma();
        // Visible para mí (global, de mi firma o personal propia; súper
        // admin: cualquiera). Otra firma o personal de otro: 404
        // neutro, como la lectura.
        PlantillaDocumento origen = cargarVisible(id);
        Alcance destino = resolverAlcanceDuplicado(origen, alcanceSolicitado);

        PlantillaDocumento copia = new PlantillaDocumento();
        copia.setNombre(nombreCopiaLibre(origen.getNombre(), destino));
        copia.setDescripcion(origen.getDescripcion());
        copia.setContenido(origen.getContenido());
        copia.setIdFirma(destino.idFirma());
        copia.setIdPersona(destino.idPersona());
        copia.setIdTipoCaso(origen.getIdTipoCaso());
        copia.setFuente(origen.getFuente() == null ? FUENTE_DEFECTO : origen.getFuente());
        copia.setTamanoFuente(origen.getTamanoFuente() == null
                ? TAMANO_DEFECTO : origen.getTamanoFuente());
        copia.setActivo(true);
        PlantillaDocumento guardada = plantillaRepository.save(copia);

        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_PLANTILLA_CREADA,
                "PLANTILLA", guardada.getId(), destino.idFirma(),
                "Plantilla duplicada desde «" + origen.getNombre() + "» (id "
                        + origen.getId() + ") como «" + guardada.getNombre() + "»"
                        + " (" + destino.descripcion() + ")");
        return aResponse(guardada);
    }

    /**
     * Nombre libre para la copia en el alcance destino: «&lt;nombre&gt;
     * (copia)», y si choca «(copia 2)», «(copia 3)»... La unicidad se
     * comprueba con la misma consulta del crear/editar (sin distinción de
     * mayúsculas); el nombre se recorta para no superar los 150 caracteres
     * de la columna.
     */
    private String nombreCopiaLibre(String nombreOrigen, Alcance destino) {
        String base = nombreOrigen == null ? "Plantilla" : nombreOrigen.trim();
        for (int intento = 1; intento <= 100; intento++) {
            String sufijo = intento == 1 ? " (copia)" : " (copia " + intento + ")";
            String candidato = base.length() + sufijo.length() > 150
                    ? base.substring(0, 150 - sufijo.length()).trim() + sufijo
                    : base + sufijo;
            if (plantillaRepository.contarDuplicadas(
                    candidato, destino.idFirma(), destino.idPersona(), null) == 0) {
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

        // Global, de la firma del caso o personal de quien genera; la
        // personal de otro y la de otra firma dan el mismo 404 neutro.
        Integer yo = contextoSeguridad.idPersonaAutenticada();
        PlantillaDocumento plantilla = plantillaRepository.findById(idPlantilla)
                .filter(p -> Boolean.TRUE.equals(p.getActivo()))
                .filter(p -> (p.getIdFirma() == null && p.getIdPersona() == null)
                        || (p.getIdPersona() == null && firma.getId().equals(p.getIdFirma()))
                        || yo.equals(p.getIdPersona()))
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));

        String texto = RenderizadorPlantilla.renderizar(
                plantilla.getContenido(), variablesDelCaso(caso));
        byte[] docx = GeneradorDocx.generar(plantilla.getNombre(), texto,
                plantilla.getFuente(), plantilla.getTamanoFuente());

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

        // Flujos fase 2 (V18): campos extra de la rama como
        // {{campo.<clave>}}. Sin valor guardado, la variable no entra
        // al mapa y el renderizador deja [sin dato: campo.<clave>].
        // Las fechas se pintan dd/MM/yyyy como el resto de fechas.
        for (CasoCampoExtra fila : casoCampoExtraRepository.findByCaso_Id(caso.getId())) {
            if (fila.getCampo() == null || fila.getValor() == null) {
                continue;
            }
            String valor = fila.getValor();
            if (fila.getCampo().getTipo() == TipoCampoRama.FECHA) {
                try {
                    valor = FECHA_CORTA.format(LocalDate.parse(valor));
                } catch (RuntimeException e) {
                    // Valor viejo no ISO: se pinta tal cual.
                }
            }
            variables.put("campo." + fila.getCampo().getClave(), valor);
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

    /** Alcance destino/actual de una plantilla (V14). */
    private record Alcance(String tipo, Integer idFirma, Integer idPersona) {
        String descripcion() {
            return switch (tipo) {
                case "GLOBAL" -> "global";
                case "FIRMA" -> "firma " + idFirma;
                default -> "personal de la persona " + idPersona;
            };
        }
    }

    private static Alcance alcanceDe(PlantillaDocumento plantilla) {
        if (plantilla.getIdPersona() != null) {
            return new Alcance("PERSONAL", null, plantilla.getIdPersona());
        }
        if (plantilla.getIdFirma() != null) {
            return new Alcance("FIRMA", plantilla.getIdFirma(), null);
        }
        return new Alcance("GLOBAL", null, null);
    }

    /** Súper admin o admin bootstrap sin firma: alcance global. */
    private boolean esGlobal() {
        return contextoSeguridad.esSuperAdmin()
                || (contextoSeguridad.esAdmin()
                        && contextoSeguridad.idFirmaAutenticada().isEmpty());
    }

    /** Alcance pedido normalizado; null si no se pidió, 400 si no existe. */
    private static String normalizarAlcance(String alcance) {
        if (alcance == null || alcance.isBlank()) {
            return null;
        }
        String normalizado = alcance.trim().toUpperCase(Locale.ROOT);
        if (!normalizado.equals("GLOBAL") && !normalizado.equals("FIRMA")
                && !normalizado.equals("PERSONAL")) {
            throw new IllegalArgumentException(
                    "El alcance debe ser GLOBAL, FIRMA o PERSONAL.");
        }
        return normalizado;
    }

    /**
     * Alcance destino al crear, validado contra el rol. Sin alcance
     * pedido se aplica el defecto histórico (admin → su firma, súper
     * admin → global o la firma de {@code idFirmaSolicitada}, demás
     * personal → personal propia). Pedir GLOBAL sin ser súper admin o
     * FIRMA sin ser administrador es 403; combinaciones incoherentes
     * (p. ej. PERSONAL con idFirma) son 400.
     */
    private Alcance resolverAlcanceCreacion(String alcanceSolicitado,
                                            Integer idFirmaSolicitada) {
        String alcance = normalizarAlcance(alcanceSolicitado);
        if (alcance == null) {
            alcance = esGlobal()
                    ? (idFirmaSolicitada == null ? "GLOBAL" : "FIRMA")
                    : contextoSeguridad.esAdmin() ? "FIRMA" : "PERSONAL";
        }
        return switch (alcance) {
            case "PERSONAL" -> {
                if (idFirmaSolicitada != null) {
                    throw new IllegalArgumentException(
                            "Una plantilla personal no lleva firma.");
                }
                yield new Alcance("PERSONAL", null,
                        contextoSeguridad.idPersonaAutenticada());
            }
            case "GLOBAL" -> {
                if (!esGlobal()) {
                    throw new SecurityException(
                            "Solo el súper administrador crea plantillas globales.");
                }
                if (idFirmaSolicitada != null) {
                    throw new IllegalArgumentException(
                            "Una plantilla global no lleva firma.");
                }
                yield new Alcance("GLOBAL", null, null);
            }
            default -> { // FIRMA
                if (!contextoSeguridad.esAdmin()) {
                    throw new SecurityException(
                            "Solo un administrador crea plantillas de la firma.");
                }
                yield new Alcance("FIRMA", resolverFirmaDestino(idFirmaSolicitada), null);
            }
        };
    }

    /**
     * Firma destino de una plantilla de firma. Global (súper admin /
     * bootstrap): la indicada en el DTO, que debe existir y no ser la
     * del sistema; sin indicar, 400. Admin de firma: siempre la suya;
     * pedir otra es 403 y no pedir ninguna NO crea una global.
     */
    private Integer resolverFirmaDestino(Integer idFirmaSolicitada) {
        if (esGlobal()) {
            if (idFirmaSolicitada == null) {
                throw new IllegalArgumentException(
                        "Debe indicar la firma de la plantilla.");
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

    /**
     * Alcance destino al duplicar. Sin pedido: administrador → su
     * firma, demás personal → personal propia, súper admin/bootstrap →
     * el mismo alcance del original (si era personal de otro, la copia
     * queda personal del súper admin, nunca del dueño original). Con
     * pedido se valida igual que al crear; duplicar a FIRMA siendo
     * súper admin conserva la firma del original si era de firma, y
     * desde una global o personal es 400 (esta vía no indica firma).
     */
    private Alcance resolverAlcanceDuplicado(PlantillaDocumento origen,
                                             String alcanceSolicitado) {
        String alcance = normalizarAlcance(alcanceSolicitado);
        if (alcance == null) {
            if (esGlobal()) {
                Alcance original = alcanceDe(origen);
                return "PERSONAL".equals(original.tipo())
                        ? new Alcance("PERSONAL", null,
                                contextoSeguridad.idPersonaAutenticada())
                        : original;
            }
            alcance = contextoSeguridad.esAdmin() ? "FIRMA" : "PERSONAL";
        }
        return switch (alcance) {
            case "PERSONAL" -> new Alcance("PERSONAL", null,
                    contextoSeguridad.idPersonaAutenticada());
            case "GLOBAL" -> {
                if (!esGlobal()) {
                    throw new SecurityException(
                            "Solo el súper administrador crea plantillas globales.");
                }
                yield new Alcance("GLOBAL", null, null);
            }
            default -> { // FIRMA
                if (!contextoSeguridad.esAdmin()) {
                    throw new SecurityException(
                            "Solo un administrador crea plantillas de la firma.");
                }
                yield new Alcance("FIRMA",
                        resolverFirmaDestino(esGlobal() ? origen.getIdFirma() : null),
                        null);
            }
        };
    }

    /** Plantilla visible para mí (lectura); si no, 404 neutro. */
    private PlantillaDocumento cargarVisible(Integer id) {
        Validaciones.requerirId(id, "id");
        PlantillaDocumento plantilla = plantillaRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        if (esGlobal()) {
            return plantilla;
        }
        if (plantilla.getIdPersona() != null) {
            if (plantilla.getIdPersona().equals(contextoSeguridad.idPersonaAutenticada())) {
                return plantilla;
            }
            throw new EntityNotFoundException("Recurso no encontrado");
        }
        if (plantilla.getIdFirma() == null) {
            return plantilla;
        }
        Optional<Integer> firma = contextoSeguridad.idFirmaAutenticada();
        if (firma.isPresent() && firma.get().equals(plantilla.getIdFirma())) {
            return plantilla;
        }
        throw new EntityNotFoundException("Recurso no encontrado");
    }

    /**
     * Plantilla que puedo gestionar (editar/desactivar): personal solo
     * su dueño, de firma solo su administrador, global solo alcance
     * global. Fuera de alcance: 404 neutro, como si no existiera
     * (también cuando es visible pero no gestionable, p. ej. un
     * abogado ante la plantilla de su firma).
     */
    private PlantillaDocumento cargarGestionable(Integer id) {
        PlantillaDocumento plantilla = cargarVisible(id);
        if (esGlobal()) {
            return plantilla;
        }
        if (plantilla.getIdPersona() != null) {
            // cargarVisible ya exigió que sea mía.
            return plantilla;
        }
        if (plantilla.getIdFirma() != null && contextoSeguridad.esAdmin()) {
            Integer propia = contextoSeguridad.idFirmaAutenticadaRequerida();
            if (propia.equals(plantilla.getIdFirma())) {
                return plantilla;
            }
        }
        throw new EntityNotFoundException("Recurso no encontrado");
    }

    private void exigirNombreLibre(String nombre, Alcance alcance, Integer idExcluir) {
        if (plantillaRepository.contarDuplicadas(
                nombre, alcance.idFirma(), alcance.idPersona(), idExcluir) > 0) {
            throw new IllegalStateException(
                    "Ya existe una plantilla con ese nombre en este alcance.");
        }
    }

    /**
     * Fuente validada contra la lista blanca, con la grafía canónica
     * («times new roman» → «Times New Roman»). Null/blanco conserva
     * {@code defecto}; fuera de lista es 400.
     */
    static String validarFuente(String fuente, String defecto) {
        if (fuente == null || fuente.isBlank()) {
            return defecto;
        }
        String pedida = fuente.trim();
        for (String permitida : FUENTES_PERMITIDAS) {
            if (permitida.equalsIgnoreCase(pedida)) {
                return permitida;
            }
        }
        throw new IllegalArgumentException(
                "La fuente debe ser una de: " + String.join(", ", FUENTES_PERMITIDAS) + ".");
    }

    /** Tamaño validado 9-16; null conserva {@code defecto}, fuera es 400. */
    static Integer validarTamano(Integer tamano, Integer defecto) {
        if (tamano == null) {
            return defecto;
        }
        if (tamano < TAMANO_MINIMO || tamano > TAMANO_MAXIMO) {
            throw new IllegalArgumentException(
                    "El tamaño de fuente debe estar entre " + TAMANO_MINIMO
                            + " y " + TAMANO_MAXIMO + ".");
        }
        return tamano;
    }

    private static String textoONulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }

    /**
     * Etiqueta de rama validada (V19): null conserva {@code actual}
     * (null al crear), 0 quita la etiqueta y un id inexistente es 400.
     */
    private Integer validarIdTipoCaso(Integer idTipoCaso, Integer actual) {
        if (idTipoCaso == null) {
            return actual;
        }
        if (idTipoCaso == 0) {
            return null;
        }
        if (idTipoCaso < 0 || tipoCasoRepository.findById(idTipoCaso).isEmpty()) {
            throw new IllegalArgumentException(
                    "El tipo de caso (rama) indicado no existe.");
        }
        return idTipoCaso;
    }

    private PlantillaResponseDTO aResponse(PlantillaDocumento plantilla) {
        return aResponse(plantilla, new HashMap<>(), false);
    }

    private PlantillaResponseDTO aResponse(PlantillaDocumento plantilla,
                                           Map<Integer, String> nombresRama,
                                           boolean recomendada) {
        String nombreFirma = plantilla.getIdFirma() == null ? null
                : firmaRepository.findById(plantilla.getIdFirma())
                        .map(Firma::getNombre).orElse(null);
        String nombreRama = plantilla.getIdTipoCaso() == null ? null
                : nombresRama.computeIfAbsent(plantilla.getIdTipoCaso(),
                        id -> tipoCasoRepository.findById(id)
                                .map(t -> t.getNombre()).orElse(null));
        return new PlantillaResponseDTO(
                plantilla.getId(),
                plantilla.getNombre(),
                plantilla.getDescripcion(),
                plantilla.getContenido(),
                plantilla.getIdFirma(),
                nombreFirma,
                plantilla.getIdFirma() == null && plantilla.getIdPersona() == null,
                plantilla.getActivo(),
                plantilla.getCreadaEn(),
                plantilla.getActualizadaEn(),
                plantilla.getIdPersona(),
                alcanceDe(plantilla).tipo(),
                plantilla.getFuente() == null ? FUENTE_DEFECTO : plantilla.getFuente(),
                plantilla.getTamanoFuente() == null ? TAMANO_DEFECTO : plantilla.getTamanoFuente(),
                plantilla.getIdTipoCaso(),
                nombreRama,
                recomendada);
    }
}
