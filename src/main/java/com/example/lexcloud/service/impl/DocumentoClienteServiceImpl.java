package com.example.lexcloud.service.impl;

import com.example.lexcloud.dto.response.DocumentoClienteResponseDTO;
import com.example.lexcloud.dto.response.HistorialClienteResponseDTO;
import com.example.lexcloud.entidades.Cliente;
import com.example.lexcloud.entidades.DocumentoCliente;
import com.example.lexcloud.entidades.Firma;
import com.example.lexcloud.entidades.HistorialCliente;
import com.example.lexcloud.entidades.Persona;
import com.example.lexcloud.entidades.PlantillaDocumento;
import com.example.lexcloud.repositorios.Abogado_Repository;
import com.example.lexcloud.repositorios.Cliente_Repository;
import com.example.lexcloud.repositorios.DocumentoCliente_Repository;
import com.example.lexcloud.repositorios.HistorialCliente_Repository;
import com.example.lexcloud.repositorios.Persona_Repository;
import com.example.lexcloud.repositorios.PlantillaDocumento_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import com.example.lexcloud.service.AuditoriaSeguridadService;
import com.example.lexcloud.service.DocumentoClienteService;
import com.example.lexcloud.service.FileStorageService;
import com.example.lexcloud.service.GeneradorDocx;
import com.example.lexcloud.service.RenderizadorPlantilla;
import com.example.lexcloud.util.Validaciones;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Documentos desde el cliente sin caso e historial del cliente
 * (V15). Ver el contrato y las reglas en
 * {@link DocumentoClienteService}.
 *
 * <p>Piezas reutilizadas, sin duplicar lógica: el render de
 * variables y el .docx son los de plantillas
 * ({@link RenderizadorPlantilla} + {@link GeneradorDocx}, con la
 * tipografía de la plantilla), la subida pasa por
 * {@link FileStorageService#guardarBytes} (mismas validaciones que
 * una subida manual) y el token sigue el patrón de
 * {@code EnlaceDescargaServiceImpl} (32 bytes de
 * {@link SecureRandom} en base64url, hash SHA-256 hexadecimal como
 * único valor guardado), con dos diferencias: vale 7 días y es
 * reutilizable hasta vencer (no se consume).</p>
 *
 * <p>Carpeta en storage: {@code firma_<NIT>_clientes}. La
 * «subcarpeta» es plana a propósito: {@code FileStorageService}
 * sanitiza la carpeta como UN solo segmento (una '/' se convierte
 * en '_'), así que {@code firma_<NIT>/clientes} terminaría en la
 * misma carpeta plana; se escribe ya en su forma real para que la
 * ruta guardada no sorprenda.</p>
 *
 * <p>Las fechas del enlace ({@code creadoEn}/{@code expiraEn}) se
 * cortan con {@link LocalDateTime#now()} del servidor, igual que los
 * enlaces firmados de documento: la validez es de 7×24 horas exactas
 * y la comparación de vencimiento usa el mismo reloj. La fecha que
 * se imprime DENTRO del documento sí va en America/Bogota, como en
 * la generación desde un caso.</p>
 */
@Service
@Transactional(readOnly = true)
public class DocumentoClienteServiceImpl implements DocumentoClienteService {

    private static final Logger log = LoggerFactory.getLogger(DocumentoClienteServiceImpl.class);

    private static final ZoneId ZONA_COLOMBIA = ZoneId.of("America/Bogota");
    private static final Locale LOCALE_ES_CO = Locale.forLanguageTag("es-CO");
    private static final DateTimeFormatter FECHA_LARGA =
            DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM 'de' yyyy", LOCALE_ES_CO);
    private static final DateTimeFormatter FECHA_CORTA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy", LOCALE_ES_CO);

    private static final String CONTENT_TYPE_DOCX =
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document";

    /** Bytes aleatorios por token (256 bits; 43 caracteres en base64url). */
    private static final int BYTES_TOKEN = 32;

    /** Lote máximo de la limpieza global diaria por corrida. */
    private static final int LOTE_LIMPIEZA = 500;

    private final DocumentoCliente_Repository documentoClienteRepository;
    private final HistorialCliente_Repository historialClienteRepository;
    private final Cliente_Repository clienteRepository;
    private final PlantillaDocumento_Repository plantillaRepository;
    private final Persona_Repository personaRepository;
    private final Abogado_Repository abogadoRepository;
    private final FileStorageService fileStorageService;
    private final AuditoriaSeguridadService auditoriaService;
    private final ContextoSeguridad contextoSeguridad;

    public DocumentoClienteServiceImpl(DocumentoCliente_Repository documentoClienteRepository,
                                       HistorialCliente_Repository historialClienteRepository,
                                       Cliente_Repository clienteRepository,
                                       PlantillaDocumento_Repository plantillaRepository,
                                       Persona_Repository personaRepository,
                                       Abogado_Repository abogadoRepository,
                                       FileStorageService fileStorageService,
                                       AuditoriaSeguridadService auditoriaService,
                                       ContextoSeguridad contextoSeguridad) {
        this.documentoClienteRepository = documentoClienteRepository;
        this.historialClienteRepository = historialClienteRepository;
        this.clienteRepository = clienteRepository;
        this.plantillaRepository = plantillaRepository;
        this.personaRepository = personaRepository;
        this.abogadoRepository = abogadoRepository;
        this.fileStorageService = fileStorageService;
        this.auditoriaService = auditoriaService;
        this.contextoSeguridad = contextoSeguridad;
    }

    // =========================================================================
    // Generación
    // =========================================================================

    @Override
    @Transactional
    public DocumentoClienteResponseDTO generar(Integer idCliente, Integer idPlantilla) {
        Validaciones.requerirId(idCliente, "idCliente");
        Validaciones.requerirId(idPlantilla, "idPlantilla");
        Cliente cliente = cargarClienteConAcceso(idCliente);
        // M9 (mismo criterio que el caso inactivo): no se generan
        // documentos para un cliente dado de baja. Listar e historial
        // sí se pueden consultar (son lectura histórica).
        if (!Boolean.TRUE.equals(cliente.getActivo())) {
            throw new IllegalArgumentException(
                    "No se puede generar un documento para un cliente inactivo.");
        }
        Firma firma = cliente.getFirma();
        if (firma == null || firma.getNit() == null || firma.getNit().isBlank()) {
            throw new IllegalStateException(
                    "El cliente no tiene una firma válida para guardar el documento.");
        }

        // Plantilla visible para quien genera: global, de la firma DEL
        // CLIENTE o personal propia, y activa. La personal de otro, la
        // de otra firma y la inactiva dan el mismo 404 neutro. Sin
        // bypass para el súper admin, igual que en la generación desde
        // un caso (PlantillaServiceImpl.generarDocumento).
        Integer yo = contextoSeguridad.idPersonaAutenticada();
        PlantillaDocumento plantilla = plantillaRepository.findById(idPlantilla)
                .filter(p -> Boolean.TRUE.equals(p.getActivo()))
                .filter(p -> (p.getIdFirma() == null && p.getIdPersona() == null)
                        || (p.getIdPersona() == null && firma.getId().equals(p.getIdFirma()))
                        || yo.equals(p.getIdPersona()))
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));

        Persona generador = personaRepository.findById(yo)
                .orElseThrow(() -> new EntityNotFoundException("Persona no encontrada"));

        // Limpieza oportunista de los vencidos de este cliente, ya
        // validados acceso y plantilla: si la generación va a ser
        // rechazada (404/403), no se toca el storage de nadie.
        limpiarVencidosDeCliente(idCliente, LocalDateTime.now());

        String texto = RenderizadorPlantilla.renderizar(
                plantilla.getContenido(), variablesDelCliente(cliente, generador));
        byte[] docx = GeneradorDocx.generar(plantilla.getNombre(), texto,
                plantilla.getFuente(), plantilla.getTamanoFuente());

        LocalDate hoy = LocalDate.now(ZONA_COLOMBIA);
        String nombreDocumento = plantilla.getNombre()
                + " — " + nombreCliente(cliente)
                + " — " + hoy + ".docx";
        if (nombreDocumento.length() > 255) {
            nombreDocumento = nombreDocumento.substring(0, 250) + ".docx";
        }

        // A11: la subida al storage no es transaccional; si el registro,
        // el historial o la auditoría revierten, el archivo se compensa
        // borrándolo (mismo patrón que la generación desde un caso).
        String ruta = fileStorageService.guardarBytes(
                docx, nombreDocumento, CONTENT_TYPE_DOCX,
                "firma_" + firma.getNit().trim() + "_clientes");
        try {
            LocalDateTime ahora = LocalDateTime.now();
            String token = nuevoToken();
            DocumentoCliente documento = new DocumentoCliente();
            documento.setIdCliente(cliente.getId());
            documento.setIdPersona(yo);
            documento.setIdPlantilla(plantilla.getId());
            documento.setNombre(nombreDocumento);
            documento.setRutaStorage(ruta);
            documento.setTokenHash(hash(token));
            documento.setExpiraEn(ahora.plusDays(DIAS_VALIDEZ));
            documento.setCreadoEn(ahora);
            DocumentoCliente guardado = documentoClienteRepository.save(documento);

            // Historial visible del cliente, misma transacción.
            HistorialCliente entrada = new HistorialCliente();
            entrada.setIdCliente(cliente.getId());
            entrada.setIdPersona(yo);
            entrada.setDescripcion("Documento generado desde plantilla: "
                    + plantilla.getNombre() + " — " + nombreDocumento);
            entrada.setCreadoEn(ahora);
            historialClienteRepository.save(entrada);

            // Fail-closed, misma transacción que el registro. El detalle
            // nunca lleva el token (ni siquiera su hash).
            auditoriaService.registrar(
                    AuditoriaSeguridadService.ACCION_DOCUMENTO_CLIENTE_GENERADO,
                    "DOCUMENTO_CLIENTE", guardado.getId(), firma.getId(),
                    "Documento generado desde la plantilla «" + plantilla.getNombre()
                            + "» para el cliente " + nombreCliente(cliente)
                            + ": " + nombreDocumento);

            return new DocumentoClienteResponseDTO(
                    guardado.getId(), guardado.getIdCliente(), guardado.getNombre(),
                    guardado.getCreadoEn(), guardado.getExpiraEn(),
                    nombrePersona(generador), urlDescarga(token));
        } catch (RuntimeException e) {
            try {
                fileStorageService.eliminarArchivo(ruta);
            } catch (Exception ex) {
                log.warn("No se pudo borrar el archivo huérfano {} tras fallar la generación "
                        + "desde el cliente: {}", ruta, ex.getMessage());
            }
            throw e;
        }
    }

    // =========================================================================
    // Listado e historial
    // =========================================================================

    @Override
    @Transactional
    public List<DocumentoClienteResponseDTO> listar(Integer idCliente) {
        Validaciones.requerirId(idCliente, "idCliente");
        cargarClienteConAcceso(idCliente);

        LocalDateTime ahora = LocalDateTime.now();
        // Limpieza oportunista: los vencidos de este cliente se borran
        // antes de listar (si el storage falla, la fila queda y sale
        // con urlDescarga null, pendiente de la próxima limpieza).
        limpiarVencidosDeCliente(idCliente, ahora);

        List<DocumentoCliente> documentos = documentoClienteRepository
                .findByIdClienteAndEliminadoEnIsNullOrderByCreadoEnDescIdDesc(idCliente);
        Map<Integer, String> nombres = nombresDePersonas(
                documentos.stream().map(DocumentoCliente::getIdPersona)
                        .collect(Collectors.toSet()));

        return documentos.stream().map(documento -> {
            String url = null;
            if (documento.getExpiraEn().isAfter(ahora)
                    && documento.getRutaStorage() != null
                    && !documento.getRutaStorage().isBlank()) {
                // Regeneración al listar: solo se guarda el hash, así
                // que la única urlDescarga entregable es una nueva. El
                // enlace anterior (compartido o no) deja de funcionar.
                String token = nuevoToken();
                documento.setTokenHash(hash(token));
                documentoClienteRepository.save(documento);
                url = urlDescarga(token);
            }
            return new DocumentoClienteResponseDTO(
                    documento.getId(), documento.getIdCliente(), documento.getNombre(),
                    documento.getCreadoEn(), documento.getExpiraEn(),
                    documento.getIdPersona() == null
                            ? null : nombres.get(documento.getIdPersona()),
                    url);
        }).toList();
    }

    @Override
    public List<HistorialClienteResponseDTO> historial(Integer idCliente) {
        Validaciones.requerirId(idCliente, "idCliente");
        cargarClienteConAcceso(idCliente);

        List<HistorialCliente> entradas = historialClienteRepository
                .findByIdClienteOrderByCreadoEnDescIdDesc(idCliente);
        Map<Integer, String> nombres = nombresDePersonas(
                entradas.stream().map(HistorialCliente::getIdPersona)
                        .collect(Collectors.toSet()));
        return entradas.stream()
                .map(entrada -> new HistorialClienteResponseDTO(
                        entrada.getId(), entrada.getDescripcion(),
                        entrada.getIdPersona() == null
                                ? null : nombres.get(entrada.getIdPersona()),
                        entrada.getCreadoEn()))
                .toList();
    }

    // =========================================================================
    // Descarga pública con token
    // =========================================================================

    @Override
    public DescargaAutorizada resolverDescarga(String token) {
        if (token == null || token.isBlank()) {
            throw new EntityNotFoundException("Recurso no encontrado");
        }
        DocumentoCliente documento = documentoClienteRepository
                .findByTokenHash(hash(token.trim()))
                .filter(d -> d.getEliminadoEn() == null)
                .filter(d -> d.getExpiraEn().isAfter(LocalDateTime.now()))
                .filter(d -> d.getRutaStorage() != null && !d.getRutaStorage().isBlank())
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        // La firma sale del cliente (para la auditoría del controlador).
        // La FK con CASCADE garantiza que el cliente existe mientras la
        // fila exista; si aun así no se encuentra, la descarga sigue y
        // la auditoría queda sin firma, no se rompe el enlace válido.
        Integer idFirma = clienteRepository.findById(documento.getIdCliente())
                .map(cliente -> cliente.getFirma() != null ? cliente.getFirma().getId() : null)
                .orElse(null);
        return new DescargaAutorizada(documento.getId(), documento.getRutaStorage(),
                documento.getNombre(), documento.getIdCliente(),
                documento.getIdPersona(), idFirma);
    }

    // =========================================================================
    // Limpieza de vencidos
    // =========================================================================

    @Override
    @Transactional
    public int limpiarVencidos() {
        List<DocumentoCliente> vencidos = documentoClienteRepository
                .findByEliminadoEnIsNullAndExpiraEnLessThanEqualOrderByExpiraEnAscIdAsc(
                        LocalDateTime.now(), PageRequest.of(0, LOTE_LIMPIEZA));
        return limpiar(vencidos, LocalDateTime.now());
    }

    private void limpiarVencidosDeCliente(Integer idCliente, LocalDateTime ahora) {
        limpiar(documentoClienteRepository
                .findByIdClienteAndEliminadoEnIsNullAndExpiraEnLessThanEqual(idCliente, ahora),
                ahora);
    }

    /**
     * Borra el archivo de cada vencido y marca la fila eliminada
     * (ruta y token en NULL). Si el borrado en storage falla, la fila
     * queda INTACTA para reintentarlo en la próxima limpieza (la
     * oportunista o la diaria): marcarla sin borrar dejaría el
     * archivo huérfano en el bucket para siempre, y fallar aquí
     * rompería el listar/generar que disparó la limpieza. El enlace
     * vencido responde 404 igual, esté la fila marcada o no.
     */
    private int limpiar(List<DocumentoCliente> vencidos, LocalDateTime ahora) {
        int limpiados = 0;
        for (DocumentoCliente documento : vencidos) {
            String ruta = documento.getRutaStorage();
            if (ruta != null && !ruta.isBlank()) {
                try {
                    fileStorageService.eliminarArchivo(ruta);
                } catch (RuntimeException e) {
                    log.warn("No se pudo borrar el archivo vencido {} del documento "
                            + "de cliente {}; se reintentará en la próxima limpieza: {}",
                            ruta, documento.getId(), e.getMessage());
                    continue;
                }
            }
            documento.setRutaStorage(null);
            documento.setTokenHash(null);
            documento.setEliminadoEn(ahora);
            documentoClienteRepository.save(documento);
            limpiados++;
        }
        return limpiados;
    }

    // =========================================================================
    // Acceso y variables
    // =========================================================================

    /**
     * Cliente con acceso verificado: CLIENTE 403 antes de cargar nada
     * útil (G1), inexistente o de otra firma el mismo 404 neutro. Se
     * carga primero y se verifica después porque la guarda necesita la
     * firma del cliente; la guarda rechaza al CLIENTE antes de mirar
     * el cliente, así que el 403 no filtra si existe.
     */
    private Cliente cargarClienteConAcceso(Integer idCliente) {
        Cliente cliente = clienteRepository.findById(idCliente).orElse(null);
        contextoSeguridad.verificarAccesoACliente(cliente);
        return cliente;
    }

    /**
     * Valores del catálogo de {@link RenderizadorPlantilla} sin caso:
     * cliente, firma, abogado (quien genera, sea abogado, secretaria
     * o administrador) y fecha. Las variables {@code caso.*} quedan
     * ausentes a propósito: el renderizador deja «[sin dato: ...]»
     * para completarlas en Word.
     */
    private Map<String, String> variablesDelCliente(Cliente cliente, Persona generador) {
        Map<String, String> variables = new HashMap<>();
        LocalDate hoy = LocalDate.now(ZONA_COLOMBIA);
        variables.put("fecha.hoy", capitalizar(FECHA_LARGA.format(hoy)));
        variables.put("fecha.hoyCorta", FECHA_CORTA.format(hoy));

        variables.put("cliente.nombre", nombreCliente(cliente));
        variables.put("cliente.cedula", cliente.getIdentificacion());
        variables.put("cliente.telefono", primerNoBlank(
                cliente.getTelefonoMovil(),
                cliente.getTelefonoResidencia(),
                cliente.getTelefonoOficina()));
        variables.put("cliente.correo", cliente.getCorreo());
        variables.put("cliente.direccion", cliente.getDireccionResidencia());
        variables.put("cliente.ciudad", cliente.getCiudadResidencia());

        Firma firma = cliente.getFirma();
        if (firma != null) {
            variables.put("firma.nombre", firma.getNombre());
            variables.put("firma.nit", firma.getNit());
        }

        variables.put("abogado.nombre", nombrePersona(generador));
        variables.put("abogado.cedula", generador.getCc());
        variables.put("abogado.telefono", generador.getTelefono());
        // Solo un registro de abogado ACTIVO aporta la tarjeta: quien
        // genera siendo secretaria (o abogado dado de baja) deja
        // «[sin dato: abogado.tarjetaProfesional]».
        abogadoRepository.findByPersonaIdActivo(generador.getId())
                .ifPresent(abogado -> variables.put(
                        "abogado.tarjetaProfesional", abogado.getTarjeta_Profesional()));
        return variables;
    }

    /** Nombres completos por id de persona, en una sola consulta. */
    private Map<Integer, String> nombresDePersonas(Set<Integer> ids) {
        List<Integer> buscados = ids.stream().filter(id -> id != null).toList();
        if (buscados.isEmpty()) {
            return Map.of();
        }
        Map<Integer, String> nombres = new HashMap<>();
        personaRepository.findAllById(buscados)
                .forEach(persona -> nombres.put(persona.getId(), nombrePersona(persona)));
        return nombres;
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

    private static String nombrePersona(Persona persona) {
        if (persona == null) {
            return null;
        }
        String nombre = ((persona.getNombre() == null ? "" : persona.getNombre())
                + " " + (persona.getApellido() == null ? "" : persona.getApellido())).trim();
        return nombre.isEmpty() ? null : nombre;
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

    // =========================================================================
    // Token (mismo patrón que EnlaceDescargaServiceImpl)
    // =========================================================================

    /** Token en claro: 32 bytes aleatorios en base64url sin padding. */
    private static String nuevoToken() {
        byte[] aleatorio = new byte[BYTES_TOKEN];
        new SecureRandom().nextBytes(aleatorio);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(aleatorio);
    }

    /** SHA-256 en hexadecimal: lo único que se guarda y se busca. */
    private static String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible en la JVM", e);
        }
    }

    /** Ruta relativa con token (base64url: sin caracteres que codificar). */
    private static String urlDescarga(String token) {
        return RUTA_DESCARGA + "?token=" + token;
    }
}
