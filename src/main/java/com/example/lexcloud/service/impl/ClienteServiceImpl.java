package com.example.lexcloud.service.impl;

import com.example.lexcloud.dto.mappers.ClienteMapper;
import com.example.lexcloud.dto.request.ClienteRequestDTO;
import com.example.lexcloud.dto.request.VincularPersonaPortalRequestDTO;
import com.example.lexcloud.dto.response.ClienteResponseDTO;
import com.example.lexcloud.entidades.*;
import com.example.lexcloud.repositorios.Cliente_Repository;
import com.example.lexcloud.repositorios.Discapacidad_Repository;
import com.example.lexcloud.repositorios.EstadoCivil_Repository;
import com.example.lexcloud.repositorios.EstratoEconomico_Repository;
import com.example.lexcloud.repositorios.Firma_Repository;
import com.example.lexcloud.repositorios.Genero_Repository;
import com.example.lexcloud.repositorios.GradoEscolaridad_Repository;
import com.example.lexcloud.repositorios.HistorialCliente_Repository;
import com.example.lexcloud.repositorios.NivelSalarial_Repository;
import com.example.lexcloud.repositorios.Persona_Repository;
import com.example.lexcloud.repositorios.TipoCliente_Repository;
import com.example.lexcloud.repositorios.TipoEmpleado_Repository;
import com.example.lexcloud.repositorios.TipoIdentificacion_Repository;
import com.example.lexcloud.repositorios.TipoVivienda_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import com.example.lexcloud.service.AuditoriaSeguridadService;
import com.example.lexcloud.service.ClienteService;
import com.example.lexcloud.util.BusquedaUtil;
import com.example.lexcloud.util.Paginacion;
import com.example.lexcloud.util.Validaciones;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class ClienteServiceImpl implements ClienteService {

    /** Zona horaria de negocio: las fechas (vinculación, nacimiento) se cortan aquí. */
    private static final ZoneId ZONA_BOGOTA = ZoneId.of("America/Bogota");

    private final Cliente_Repository clienteRepository;
    private final ClienteMapper clienteMapper;
    private final ContextoSeguridad contextoSeguridad;
    // M24: las referencias se cargan por repositorio, no por EntityManager.
    private final Firma_Repository firmaRepository;
    private final TipoCliente_Repository tipoClienteRepository;
    private final TipoIdentificacion_Repository tipoIdentificacionRepository;
    private final Genero_Repository generoRepository;
    private final EstadoCivil_Repository estadoCivilRepository;
    private final EstratoEconomico_Repository estratoRepository;
    private final TipoVivienda_Repository viviendaRepository;
    private final NivelSalarial_Repository nivelSalarialRepository;
    private final TipoEmpleado_Repository tipoEmpleadoRepository;
    private final GradoEscolaridad_Repository gradoEscolaridadRepository;
    private final Discapacidad_Repository discapacidadRepository;
    // Portal (V10): persona CLIENTE a vincular, historial visible de la
    // ficha y auditoría fail-closed del vínculo.
    private final Persona_Repository personaRepository;
    private final HistorialCliente_Repository historialClienteRepository;
    private final AuditoriaSeguridadService auditoriaService;

    // Constructor limpio: Solo dependemos de lo estrictamente necesario
    public ClienteServiceImpl(Cliente_Repository clienteRepository,
                              ClienteMapper clienteMapper,
                              ContextoSeguridad contextoSeguridad,
                              Firma_Repository firmaRepository,
                              TipoCliente_Repository tipoClienteRepository,
                              TipoIdentificacion_Repository tipoIdentificacionRepository,
                              Genero_Repository generoRepository,
                              EstadoCivil_Repository estadoCivilRepository,
                              EstratoEconomico_Repository estratoRepository,
                              TipoVivienda_Repository viviendaRepository,
                              NivelSalarial_Repository nivelSalarialRepository,
                              TipoEmpleado_Repository tipoEmpleadoRepository,
                              GradoEscolaridad_Repository gradoEscolaridadRepository,
                              Discapacidad_Repository discapacidadRepository,
                              Persona_Repository personaRepository,
                              HistorialCliente_Repository historialClienteRepository,
                              AuditoriaSeguridadService auditoriaService) {
        this.clienteRepository = clienteRepository;
        this.clienteMapper = clienteMapper;
        this.contextoSeguridad = contextoSeguridad;
        this.firmaRepository = firmaRepository;
        this.tipoClienteRepository = tipoClienteRepository;
        this.tipoIdentificacionRepository = tipoIdentificacionRepository;
        this.generoRepository = generoRepository;
        this.estadoCivilRepository = estadoCivilRepository;
        this.estratoRepository = estratoRepository;
        this.viviendaRepository = viviendaRepository;
        this.nivelSalarialRepository = nivelSalarialRepository;
        this.tipoEmpleadoRepository = tipoEmpleadoRepository;
        this.gradoEscolaridadRepository = gradoEscolaridadRepository;
        this.discapacidadRepository = discapacidadRepository;
        this.personaRepository = personaRepository;
        this.historialClienteRepository = historialClienteRepository;
        this.auditoriaService = auditoriaService;
    }

    @Override
    @Transactional
    public ClienteResponseDTO guardar(ClienteRequestDTO request) {
        // V15 (11-dic-2026): crear clientes es solo admin (súper o de
        // firma, por el flag es_admin) o ABOGADO; la SECRETARIA (y
        // cualquier otro rol, incluido CLIENTE) recibe 403. Segunda
        // capa tras el @PreAuthorize de ClienteController: el nombre
        // de rol del principal se reconstruye en cada petición desde
        // la BD (UserDetailsImpl.build), así que no queda desactualizado.
        exigirPuedeCrearCliente();
        // P0-B2 + N11: idFirma opcional, resuelta por el método central
        // (explícita > token). Sin firma resoluble la creación se rechaza
        // con 400 claro.
        Integer idFirma = contextoSeguridad.resolverIdFirmaEfectiva(request.idFirma());
        if (idFirma == null) {
            throw new IllegalArgumentException("No tienes una firma asignada; selecciona una firma");
        }
        validarRequest(request);

        // 1. Validar que no exista un cliente activo con esa identificación en la misma firma
        clienteRepository.findByIdentificacionAndFirma(request.identificacion().trim(), idFirma)
                .ifPresent(c -> {
                    throw new IllegalStateException("Ya existe un cliente con esta identificación en esta firma.");
                });

        // 2. Mapear datos básicos directamente al nuevo objeto Cliente
        Cliente nuevoCliente = new Cliente();
        aplicarCamposTexto(nuevoCliente, request);

        // B6: la fecha de vinculación se corta en la zona de negocio, no en la
        // zona por defecto de la JVM.
        nuevoCliente.setFechaVinculacion(LocalDate.now(ZONA_BOGOTA));
        nuevoCliente.setActivo(true);

        // 3. Asignar relaciones obligatorias con existencia validada (W4: el
        // getReference anterior fallaba tarde, en el flush, con un 500).
        nuevoCliente.setFirma(referenciaO404(firmaRepository, idFirma, "Firma"));
        // N6: la firma del sistema no admite clientes (es la firma
        // contenedor del caso raíz, no una firma operativa).
        if (contextoSeguridad.esFirmaSistema(nuevoCliente.getFirma())) {
            throw new IllegalArgumentException("La firma del sistema no admite clientes.");
        }
        nuevoCliente.setTipoCliente(referenciaO404(tipoClienteRepository, request.idTipoCliente(), "Tipo de cliente"));

        // 4. Asignar relaciones de caracterización opcionales
        asignarCaracterizacion(nuevoCliente, request);

        try {
            return clienteMapper.toResponse(clienteRepository.save(nuevoCliente));
        } catch (DataIntegrityViolationException ex) {
            // Defensa en profundidad: la comprobación de arriba solo ve clientes
            // activos, pero la UNIQUE de BD es (identificacion, id_firma) sin
            // filtro de activo; un duplicado inactivo o una carrera entre dos
            // peticiones cae aquí con el mismo mensaje claro (409).
            throw new IllegalStateException("Ya existe un cliente con esta identificación en esta firma.", ex);
        }
    }

    @Override
    public List<ClienteResponseDTO> listarFirma(Integer idFirma) {
        return listarFirma(idFirma, 0, Paginacion.TAMANO_POR_DEFECTO);
    }

    @Override
    public List<ClienteResponseDTO> listarFirma(Integer idFirma, int page, int size) {
        contextoSeguridad.verificarMismaFirma(idFirma);
        return clienteMapper.toResponseList(
                clienteRepository.findAllByFirmaId(idFirma, Paginacion.crear(page, size)));
    }

    @Override
    public List<ClienteResponseDTO> listarMiFirma(int page, int size) {
        // P0-B2 + N2: clientes de la firma del usuario autenticado. El admin
        // CON firma ve solo su firma; el admin SIN firma (bootstrap) ve
        // TODOS los clientes activos; un usuario sin firma resoluble ve lista
        // vacía (no error: el dashboard y la vista de clientes la toleran
        // como "sin clientes").
        Optional<Integer> firmaPropia = contextoSeguridad.idFirmaAutenticada();
        if (firmaPropia.isPresent()) {
            return listarFirma(firmaPropia.get(), page, size);
        }
        if (contextoSeguridad.esAdmin()) {
            return listarTodosActivos(page, size);
        }
        return List.of();
    }

    @Override
    public List<ClienteResponseDTO> listarTodosActivos(int page, int size) {
        if (!contextoSeguridad.esAdmin()) {
            throw new SecurityException("Solo un administrador puede listar los clientes de todas las firmas.");
        }
        // V5: el listado global es solo para el súper admin y el admin
        // bootstrap (sin firma, legado). Un admin CON firma nunca debe
        // llegar aquí (listarMiFirma lo desvía a su firma), pero si lo
        // hiciera, se le devuelve solo su firma, nunca todas.
        if (!contextoSeguridad.esSuperAdmin()) {
            Optional<Integer> firmaPropia = contextoSeguridad.idFirmaAutenticada();
            if (firmaPropia.isPresent()) {
                return listarFirma(firmaPropia.get(), page, size);
            }
        }
        return clienteMapper.toResponseList(
                clienteRepository.findAllActivos(Paginacion.crear(page, size)));
    }

    @Override
    public List<ClienteResponseDTO> buscarClientes(Integer idFirma, String filtro) {
        return buscarClientes(idFirma, filtro, 0, Paginacion.TAMANO_POR_DEFECTO);
    }

    @Override
    public List<ClienteResponseDTO> buscarClientes(Integer idFirma, String filtro, int page, int size) {
        contextoSeguridad.verificarMismaFirma(idFirma);
        // SVC-5: el filtro se escapa antes del LIKE (ver BusquedaUtil).
        return clienteMapper.toResponseList(
                clienteRepository.superBuscador(BusquedaUtil.escaparLike(filtro), idFirma, Paginacion.crear(page, size)));
    }

    @Override
    public Optional<ClienteResponseDTO> buscarPorIdentificacion(String identificacion, Integer idFirma) {
        // P0-B2 + N11: idFirma opcional, resuelta por el método central.
        // Solo el admin bootstrap (sin firma) llega a null y busca en
        // cualquier firma; el resto ya viene acotado a su firma.
        Integer firmaEfectiva = contextoSeguridad.resolverIdFirmaEfectiva(idFirma);
        if (firmaEfectiva == null) {
            return clienteRepository.findByIdentificacionActivo(identificacion == null ? null : identificacion.trim())
                    .map(clienteMapper::toResponse);
        }
        return clienteRepository.findByIdentificacionAndFirma(identificacion == null ? null : identificacion.trim(), firmaEfectiva)
                .map(clienteMapper::toResponse);
    }

    @Override
    public Optional<ClienteResponseDTO> buscarPorId(Integer id, Integer idFirma) {
        // P0-B2 + N11: idFirma opcional, resuelta por el método central.
        // Solo el admin bootstrap (sin firma) llega a null y busca en
        // cualquier firma; el resto ya viene acotado a su firma.
        Integer firmaEfectiva = contextoSeguridad.resolverIdFirmaEfectiva(idFirma);
        if (firmaEfectiva == null) {
            return clienteRepository.findById(id)
                    .filter(cliente -> Boolean.TRUE.equals(cliente.getActivo()))
                    .map(clienteMapper::toResponse);
        }
        return clienteRepository.findById(id)
                .filter(cliente -> Boolean.TRUE.equals(cliente.getActivo())
                        && cliente.getFirma().getId().equals(firmaEfectiva))
                .map(clienteMapper::toResponse);
    }

    @Override
    @Transactional
    public ClienteResponseDTO actualizar(Integer id, Integer idFirma, ClienteRequestDTO request) {
        // OWASP: mismo rol que crear (admin o ABOGADO); la SECRETARIA
        // recibía 403 al crear pero podía actualizar. Va primero: el
        // 403 por rol no depende del cuerpo ni del recurso.
        exigirPuedeCrearCliente();
        Validaciones.requerirId(id, "id");
        validarRequest(request);
        // P0-B2 + N11: idFirma opcional (URL, cuerpo o token), resuelta por
        // el método central. Admin sin ninguna: la firma efectiva es la del
        // propio cliente.
        Integer firmaExplicita = idFirma != null ? idFirma : request.idFirma();
        Integer firmaEfectiva = contextoSeguridad.resolverIdFirmaEfectiva(firmaExplicita);
        // M4: el idFirma del DTO ya no se ignora en silencio. La firma de un
        // cliente es inmutable por actualización: si el DTO trae otra firma,
        // se rechaza (400) en vez de actualizar con la del parámetro.
        if (request.idFirma() != null && firmaEfectiva != null && !request.idFirma().equals(firmaEfectiva)) {
            throw new IllegalArgumentException("La firma del cliente no se puede cambiar.");
        }
        Cliente clienteExistente = clienteRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Cliente no encontrado"));

        // Validación crítica de seguridad: ¿El cliente pertenece a la firma del abogado solicitante?
        Integer firmaCliente = clienteExistente.getFirma().getId();
        if (firmaEfectiva == null) {
            firmaEfectiva = firmaCliente;
        }
        if (!firmaCliente.equals(firmaEfectiva)) {
            throw new SecurityException("No tiene permisos para modificar un cliente perteneciente a otra firma.");
        }

        // M9: un cliente inactivo no se edita; primero se reactiva por
        // reactivarCliente (solo admin).
        if (Boolean.FALSE.equals(clienteExistente.getActivo())) {
            throw new IllegalStateException("No se puede actualizar un cliente inactivo.");
        }

        // Sin duplicados: si cambia la identificación, que no sea la de otro cliente de la firma.
        clienteRepository.findByIdentificacionAndFirma(request.identificacion().trim(), firmaEfectiva)
                .filter(otro -> !otro.getId().equals(id))
                .ifPresent(otro -> {
                    throw new IllegalStateException("Ya existe un cliente con esta identificación en esta firma.");
                });

        // Actualización de campos de texto (con trim, ver M4).
        aplicarCamposTexto(clienteExistente, request);

        // Actualización de referencias (con existencia validada, ver guardar)
        clienteExistente.setTipoCliente(referenciaO404(tipoClienteRepository, request.idTipoCliente(), "Tipo de cliente"));
        asignarCaracterizacion(clienteExistente, request);

        try {
            return clienteMapper.toResponse(clienteRepository.save(clienteExistente));
        } catch (DataIntegrityViolationException ex) {
            throw new IllegalStateException("Ya existe un cliente con esta identificación en esta firma.", ex);
        }
    }

    @Override
    @Transactional
    public void desactivarCliente(Integer id, Integer idFirma) {
        // OWASP: mismo rol que crear (admin o ABOGADO); la SECRETARIA
        // no desactiva clientes.
        exigirPuedeCrearCliente();
        Validaciones.requerirId(id, "id");
        // P0-B2 + N11: idFirma opcional (antes requerida por query); se
        // resuelve por el método central. Solo el admin bootstrap llega a
        // null y puede desactivar en cualquier firma.
        Integer firmaEfectiva = contextoSeguridad.resolverIdFirmaEfectiva(idFirma);
        Cliente cliente = clienteRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Cliente no encontrado"));

        // Validación crítica de seguridad para borrado lógico
        if (firmaEfectiva != null && !cliente.getFirma().getId().equals(firmaEfectiva)) {
            throw new SecurityException("No tiene permisos para desactivar un cliente de otra firma.");
        }

        cliente.setActivo(false);
        clienteRepository.save(cliente);
    }

    @Override
    @Transactional
    public void reactivarCliente(Integer id, Integer idFirma) {
        Validaciones.requerirId(id, "id");
        // B3: reactivar es solo admin (desactivar lo puede hacer el abogado
        // de la firma; devolver un cliente de baja es decisión de gobierno).
        if (!contextoSeguridad.esAdmin()) {
            throw new SecurityException("No tiene permisos para reactivar un cliente.");
        }
        // P0-B2 + N11: idFirma opcional (antes requerida por query); se
        // resuelve por el método central. Solo el admin bootstrap llega a
        // null y puede reactivar en cualquier firma.
        Integer firmaEfectiva = contextoSeguridad.resolverIdFirmaEfectiva(idFirma);
        Cliente cliente = clienteRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Cliente no encontrado"));
        if (firmaEfectiva != null && !cliente.getFirma().getId().equals(firmaEfectiva)) {
            throw new SecurityException("No tiene permisos para reactivar un cliente de otra firma.");
        }
        cliente.setActivo(true);
        clienteRepository.save(cliente);
    }

    /**
     * Portal (V10): vincula la ficha a la persona CLIENTE que inicia
     * sesión como ese cliente ({@code clientes.id_persona}). Es el paso
     * que la migración V10 dejaba a un UPDATE manual por SQL; sin
     * vínculo el portal responde 404 neutro a todo (fail-closed, ver
     * {@code ContextoSeguridad.resolverClienteAutenticado}).
     *
     * <p>Guardas OWASP, en orden (sin oráculo inter-firma):</p>
     * <ul>
     *   <li>Solo {@code SUPER_ADMIN} / {@code ADMINISTRADOR} por nombre
     *       de rol normalizado (403); segunda capa tras el
     *       {@code @PreAuthorize} del controlador.</li>
     *   <li>Ficha inexistente, inactiva o de otra firma que la del
     *       admin: el mismo 404 neutro («Recurso no encontrado»). El
     *       súper admin vincula en cualquier firma; un ADMINISTRADOR
     *       sin firma resoluble no vincula en ninguna (más estricto
     *       que el admin bootstrap de
     *       {@code ContextoSeguridad.verificarAccesoACliente}: conceder
     *       acceso al portal no es una lectura).</li>
     *   <li>Persona inexistente o cuya firma no es la de la ficha
     *       (incluida sin firma): el mismo 404 neutro, antes de mirar
     *       su rol, para no filtrar datos de personas de otra firma.</li>
     *   <li>Persona inactiva o con rol distinto de {@code CLIENTE}:
     *       400 claro (es de la propia firma: el admin ya la ve).</li>
     *   <li>Ficha ya vinculada a otra persona, o persona ya vinculada
     *       a otra ficha: 409 claro. Si ya es esa persona, idempotente:
     *       devuelve la ficha sin guardar, auditar ni historiar de
     *       nuevo (pero tras validar que la persona sigue siendo
     *       CLIENTE activa de la firma: un vínculo roto se reporta,
     *       no se confirma en silencio).</li>
     * </ul>
     *
     * <p>El vínculo, la entrada de {@code historial_cliente} y la
     * auditoría {@code CLIENTE_PORTAL_VINCULADO} van en la misma
     * transacción (fail-closed: sin constancia no hay vínculo).</p>
     */
    @Override
    @Transactional
    public ClienteResponseDTO vincularPersonaPortal(Integer id, VincularPersonaPortalRequestDTO request) {
        exigirAdminPortal();
        Validaciones.requerirId(id, "id");
        Validaciones.requerirNoNulo(request, "request");
        Integer idPersona = Validaciones.requerirId(request.idPersona(), "idPersona");

        Cliente ficha = clienteRepository.findById(id)
                .filter(cliente -> Boolean.TRUE.equals(cliente.getActivo()))
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        Integer idFirmaFicha = ficha.getFirma() == null ? null : ficha.getFirma().getId();
        if (!contextoSeguridad.esSuperAdmin()) {
            Integer firmaPropia = contextoSeguridad.idFirmaAutenticada().orElse(null);
            if (firmaPropia == null || !firmaPropia.equals(idFirmaFicha)) {
                throw new EntityNotFoundException("Recurso no encontrado");
            }
        }

        Persona persona = personaRepository.findById(idPersona)
                .filter(p -> idFirmaFicha != null && idFirmaFicha.equals(p.getIdFirma()))
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        if (!Boolean.TRUE.equals(persona.getActivo())) {
            throw new IllegalArgumentException(
                    "La persona está inactiva; actívala antes de vincularla al portal.");
        }
        if (!ContextoSeguridad.esRolCliente(persona.getRol())) {
            throw new IllegalArgumentException(
                    "Solo una persona con rol CLIENTE puede vincularse al portal de un cliente.");
        }

        if (ficha.getIdPersona() != null && !ficha.getIdPersona().equals(idPersona)) {
            throw new IllegalStateException(
                    "Esta ficha ya está vinculada a otra persona del portal.");
        }
        clienteRepository.findByIdPersona(idPersona)
                .filter(otra -> !otra.getId().equals(ficha.getId()))
                .ifPresent(otra -> {
                    throw new IllegalStateException(
                            "Esta persona ya está vinculada a otra ficha de cliente.");
                });

        if (idPersona.equals(ficha.getIdPersona())) {
            // Idempotente: ya es esa persona; nada que guardar ni auditar.
            return clienteMapper.toResponse(ficha);
        }

        ficha.setIdPersona(idPersona);
        Cliente guardada;
        try {
            guardada = clienteRepository.save(ficha);
        } catch (DataIntegrityViolationException ex) {
            // Carrera contra el UNIQUE de clientes.id_persona (V10): la
            // comprobación de arriba y otra petición a la vez.
            throw new IllegalStateException(
                    "Esta persona ya está vinculada a otra ficha de cliente.", ex);
        }

        // Historial visible de la ficha, misma transacción.
        HistorialCliente entrada = new HistorialCliente();
        entrada.setIdCliente(guardada.getId());
        entrada.setIdPersona(contextoSeguridad.idPersonaAutenticada());
        entrada.setDescripcion("Acceso al portal vinculado a "
                + persona.getNombre() + " " + persona.getApellido());
        entrada.setCreadoEn(LocalDateTime.now());
        historialClienteRepository.save(entrada);

        // Fail-closed, misma transacción que el vínculo. Solo ids.
        auditoriaService.registrar(
                AuditoriaSeguridadService.ACCION_CLIENTE_PORTAL_VINCULADO,
                "CLIENTE", guardada.getId(), idFirmaFicha,
                "Ficha de cliente " + guardada.getId()
                        + " vinculada a la persona CLIENTE " + idPersona
                        + " para el portal");

        return clienteMapper.toResponse(guardada);
    }

    /**
     * OWASP: vincular el portal es solo de gobierno de la firma
     * (SUPER_ADMIN / ADMINISTRADOR por nombre normalizado, igual que
     * la autoridad {@code ROLE_} del JWT y que el
     * {@code @PreAuthorize} del controlador). ABOGADO y SECRETARIA
     * crean clientes, pero no conceden acceso al portal: 403
     * fail-closed, antes de cargar la ficha.
     */
    private void exigirAdminPortal() {
        String rol = contextoSeguridad.rolAutenticado();
        String normalizado = rol == null ? "" : rol.trim().toUpperCase(java.util.Locale.ROOT);
        if (ContextoSeguridad.ROL_SUPER_ADMIN.equals(normalizado)
                || ContextoSeguridad.ROL_ADMINISTRADOR.equals(normalizado)) {
            return;
        }
        throw new SecurityException(
                "Solo un administrador puede vincular una ficha de cliente al portal.");
    }

    /**
     * V15 + OWASP: quién puede crear, actualizar o desactivar clientes
     * (el mismo rol en las tres escrituras). Admin por flag {@code es_admin}
     * (cubre SUPER_ADMIN y ADMINISTRADOR, resuelto contra la BD como
     * el resto de guardas) o rol ABOGADO por nombre normalizado
     * (mayúsculas, sin espacios extremos, igual que la autoridad
     * {@code ROLE_} del JWT). Todo lo demás —SECRETARIA, CLIENTE,
     * roles personalizados sin es_admin— es 403 fail-closed.
     */
    private void exigirPuedeCrearCliente() {
        if (contextoSeguridad.esAdmin()) {
            return;
        }
        String rol = contextoSeguridad.rolAutenticado();
        if (rol != null && "ABOGADO".equals(rol.trim().toUpperCase(java.util.Locale.ROOT))) {
            return;
        }
        throw new SecurityException(
                "Solo un administrador o un abogado puede crear, actualizar o desactivar clientes.");
    }

    // =========================================================================
    // M7 + M4: guardas de null al inicio de las escrituras y validación de la
    // fecha de nacimiento (obligatoria y no futura, cortada en America/Bogota).
    // =========================================================================

    private void validarRequest(ClienteRequestDTO request) {
        Validaciones.requerirNoNulo(request, "request");
        Validaciones.requerirNoBlank(request.identificacion(), "identificacion");
        Validaciones.requerirNoBlank(request.nombres(), "nombres");
        Validaciones.requerirNoBlank(request.primerApellido(), "primerApellido");
        Validaciones.requerirNoBlank(request.telefonoMovil(), "telefonoMovil");
        Validaciones.requerirNoBlank(request.correo(), "correo");
        // P0-B2: idFirma ya NO se exige aquí: es opcional en el DTO y se
        // resuelve en guardar/actualizar (URL, cuerpo o token).
        Validaciones.requerirId(request.idTipoCliente(), "idTipoCliente");
        validarFechaNacimiento(request.fechaNacimiento());
    }

    private void validarFechaNacimiento(LocalDate fechaNacimiento) {
        Validaciones.requerirNoNulo(fechaNacimiento, "fechaNacimiento");
        if (fechaNacimiento.isAfter(LocalDate.now(ZONA_BOGOTA))) {
            throw new IllegalArgumentException("La fecha de nacimiento no puede ser futura.");
        }
    }

    /** M4: todos los campos de texto se guardan sin espacios en los extremos. */
    private void aplicarCamposTexto(Cliente cliente, ClienteRequestDTO request) {
        cliente.setIdentificacion(recortar(request.identificacion()));
        cliente.setNombres(recortar(request.nombres()));
        cliente.setPrimerApellido(recortar(request.primerApellido()));
        cliente.setSegundoApellido(recortar(request.segundoApellido()));
        cliente.setFechaNacimiento(request.fechaNacimiento());
        cliente.setLugarNacimiento(recortar(request.lugarNacimiento()));
        cliente.setNacionalidad(recortar(request.nacionalidad()));
        cliente.setCiudadResidencia(recortar(request.ciudadResidencia()));
        cliente.setLocalidadSector(recortar(request.localidadSector()));
        cliente.setBarrio(recortar(request.barrio()));
        cliente.setDireccionResidencia(recortar(request.direccionResidencia()));
        cliente.setTelefonoResidencia(recortar(request.telefonoResidencia()));
        cliente.setDireccionOficina(recortar(request.direccionOficina()));
        cliente.setTelefonoOficina(recortar(request.telefonoOficina()));
        cliente.setTelefonoMovil(recortar(request.telefonoMovil()));
        cliente.setCorreo(recortar(request.correo()));
    }

    private void asignarCaracterizacion(Cliente cliente, ClienteRequestDTO request) {
        cliente.setTipoIdentificacion(referenciaOpcional(tipoIdentificacionRepository, request.idTipoIdentificacion(), "Tipo de identificación"));
        cliente.setGenero(referenciaOpcional(generoRepository, request.idGenero(), "Género"));
        cliente.setEstadoCivil(referenciaOpcional(estadoCivilRepository, request.idEstadoCivil(), "Estado civil"));
        cliente.setEstrato(referenciaOpcional(estratoRepository, request.idEstrato(), "Estrato"));
        cliente.setVivienda(referenciaOpcional(viviendaRepository, request.idVivienda(), "Tipo de vivienda"));
        cliente.setNivelSalarial(referenciaOpcional(nivelSalarialRepository, request.idNivelSalarial(), "Nivel salarial"));
        cliente.setTipoEmpleado(referenciaOpcional(tipoEmpleadoRepository, request.idTipoEmpleado(), "Tipo de empleado"));
        cliente.setGradoEscolaridad(referenciaOpcional(gradoEscolaridadRepository, request.idGradoEscolaridad(), "Grado de escolaridad"));
        cliente.setDiscapacidad(referenciaOpcional(discapacidadRepository, request.idDiscapacidad(), "Discapacidad"));
    }

    private static String recortar(String valor) {
        return valor == null ? null : valor.trim();
    }

    /**
     * Carga la entidad referenciada o 404 si no existe. A diferencia de
     * {@code getReference}, que devuelve un proxy sin tocar la BD y falla
     * tarde (en el flush, con 500), aquí el fallo es inmediato y claro.
     * M24: se resuelve por repositorio, sin EntityManager.
     */
    private <T> T referenciaO404(JpaRepository<T, Integer> repositorio, Integer id, String nombre) {
        if (id == null) {
            throw new IllegalArgumentException("Debe indicar " + nombre + ".");
        }
        return repositorio.findById(id)
                .orElseThrow(() -> new EntityNotFoundException(nombre + " no encontrado"));
    }

    /** Referencia opcional: null si no viene id; 404 si el id no existe. */
    private <T> T referenciaOpcional(JpaRepository<T, Integer> repositorio, Integer id, String nombre) {
        if (id == null) {
            return null;
        }
        return referenciaO404(repositorio, id, nombre);
    }
}
