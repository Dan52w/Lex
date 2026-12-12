package com.example.lexcloud.service.impl;

import com.example.lexcloud.dto.mappers.EquipoAbogadoMapper;
import com.example.lexcloud.dto.request.EquipoAbogadoRequestDTO;
import com.example.lexcloud.dto.response.EquipoAbogadoResponseDTO;
import com.example.lexcloud.entidades.Equipo_Abogados;
import com.example.lexcloud.dto.request.AsignacionApoyoRequestDTO;
import com.example.lexcloud.repositorios.Abogado_Repository;
import com.example.lexcloud.repositorios.AsignacionApoyo_Repository;
import com.example.lexcloud.repositorios.EquipoAbogado_Repository;
import com.example.lexcloud.repositorios.Persona_Repository;
import com.example.lexcloud.repositorios.TipoRelacionEquipo_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import com.example.lexcloud.service.AsignacionApoyoService;
import com.example.lexcloud.service.EquipoAbogadoService;
import com.example.lexcloud.util.Paginacion;
import com.example.lexcloud.util.Validaciones;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class EquipoAbogadoServiceImpl implements EquipoAbogadoService {

    /** Zona horaria para las fechas que fija el servidor. */
    private static final ZoneId ZONA_HORARIA = ZoneId.of("America/Bogota");

    private final EquipoAbogado_Repository equipoAbogadoRepository;
    private final Abogado_Repository abogadoRepository;
    private final Persona_Repository personaRepository;
    private final TipoRelacionEquipo_Repository tipoRelacionRepository;
    private final EquipoAbogadoMapper equipoAbogadoMapper;
    private final ContextoSeguridad contextoSeguridad;
    private final AsignacionApoyoService asignacionApoyoService;
    private final AsignacionApoyo_Repository asignacionApoyoRepository;

    public EquipoAbogadoServiceImpl(EquipoAbogado_Repository equipoAbogadoRepository,
                                    Abogado_Repository abogadoRepository,
                                    Persona_Repository personaRepository,
                                    TipoRelacionEquipo_Repository tipoRelacionRepository,
                                    EquipoAbogadoMapper equipoAbogadoMapper,
                                    ContextoSeguridad contextoSeguridad,
                                    AsignacionApoyoService asignacionApoyoService,
                                    AsignacionApoyo_Repository asignacionApoyoRepository) {
        this.equipoAbogadoRepository = equipoAbogadoRepository;
        this.abogadoRepository = abogadoRepository;
        this.personaRepository = personaRepository;
        this.tipoRelacionRepository = tipoRelacionRepository;
        this.equipoAbogadoMapper = equipoAbogadoMapper;
        this.contextoSeguridad = contextoSeguridad;
        this.asignacionApoyoService = asignacionApoyoService;
        this.asignacionApoyoRepository = asignacionApoyoRepository;
    }

    @Override
    @Transactional
    public EquipoAbogadoResponseDTO crearAsignacion(EquipoAbogadoRequestDTO requestDTO) {
        // M7: guardas de null antes de cualquier acceso a repositorio.
        Validaciones.requerirNoNulo(requestDTO, "request");
        Integer idAbogado = Validaciones.requerirId(requestDTO.idAbogado(), "idAbogado");
        Integer idPersona = Validaciones.requerirId(requestDTO.idPersona(), "idPersona");
        Integer idTipoRelacion = Validaciones.requerirId(requestDTO.idTipoRelacion(), "idTipoRelacion");

        // M20: primero se cargan las entidades (404 genérico, sin IDs — B2).
        // El chequeo de duplicado va DESPUÉS de cargarlas, para no oracular
        // la existencia del par abogado/persona antes de verificar nada.
        var abogado = abogadoRepository.findById(idAbogado)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));

        var persona = personaRepository.findById(idPersona)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));

        var tipoRelacion = tipoRelacionRepository.findById(idTipoRelacion)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));

        // 2b. La asignación se crea en la firma del abogado: quien crea debe
        // pertenecer a esa firma (verificarAccesoAAbogado: el súper admin
        // accede a cualquier abogado; el resto, solo a los de su firma).
        // V5: la persona asignada también tiene firma (personas.id_firma),
        // pero la asignación se acota por la firma del abogado, como antes.
        contextoSeguridad.verificarAccesoAAbogado(abogado);

        // M20: estado y coherencia de la asignación.
        if (!Boolean.TRUE.equals(persona.getActivo())) {
            throw new IllegalArgumentException("La persona no está activa.");
        }
        if (contextoSeguridad.esPersonaSistema(persona)) {
            throw new IllegalArgumentException("La persona del sistema no puede formar parte de un equipo.");
        }
        // OWASP: la persona del equipo debe ser de la misma firma que el
        // abogado y nunca CLIENTE (no es personal de firma). Firma
        // efectiva resuelta como en el resto; sin firma, se deniega.
        if (ContextoSeguridad.esRolCliente(persona.getRol())) {
            throw new IllegalArgumentException("Una persona con rol CLIENTE no puede formar parte de un equipo.");
        }
        Integer idFirmaAbogado = abogado.getFirma() != null ? abogado.getFirma().getId() : null;
        if (idFirmaAbogado == null
                || contextoSeguridad.resolverIdFirmaDePersona(persona.getId())
                        .filter(idFirmaAbogado::equals).isEmpty()) {
            throw new IllegalArgumentException("La persona no pertenece a la firma del abogado.");
        }
        if (!Boolean.TRUE.equals(abogado.getActivo())
                || abogado.getPersona() == null
                || !Boolean.TRUE.equals(abogado.getPersona().getActivo())) {
            throw new IllegalArgumentException("El abogado no está activo.");
        }
        // Auto-asignación: un abogado no puede asignarse a sí mismo como
        // miembro de su propio equipo.
        if (abogado.getPersona().getId().equals(persona.getId())) {
            throw new IllegalArgumentException("Un abogado no puede asignarse a sí mismo como miembro de su propio equipo.");
        }
        if (requestDTO.fechaAsignacion() != null
                && requestDTO.fechaAsignacion().isAfter(LocalDate.now(ZONA_HORARIA))) {
            throw new IllegalArgumentException("La fecha de asignación no puede ser futura.");
        }

        // M20: la regla de no duplicar asignaciones activas idénticas se
        // comprueba ahora, con las entidades ya cargadas y validadas.
        boolean existeActiva = equipoAbogadoRepository.existsByAbogado_IdAndPersona_IdAndActivoTrue(
                idAbogado, idPersona
        );
        if (existeActiva) {
            throw new IllegalStateException("Ya existe una relación activa vigente entre este abogado y el miembro del personal.");
        }

        // 3. Mapear de Request DTO a Entidad usando MapStruct
        Equipo_Abogados nuevaAsignacion = equipoAbogadoMapper.toEntity(requestDTO);

        // 4. Inyectar las relaciones completas para evitar fallos de persistencia (Constraint Violations)
        nuevaAsignacion.setAbogado(abogado);
        nuevaAsignacion.setPersona(persona);
        nuevaAsignacion.setTipoRelacion(tipoRelacion);

        // 5. Control de valores predefinidos si los parámetros opcionales del DTO vienen nulos
        if (nuevaAsignacion.getFechaAsignacion() == null) {
            nuevaAsignacion.setFechaAsignacion(LocalDate.now(ZONA_HORARIA));
        }
        if (nuevaAsignacion.getActivo() == null) {
            nuevaAsignacion.setActivo(true);
        }

        Equipo_Abogados guardado = equipoAbogadoRepository.save(nuevaAsignacion);
        // Sincronización (bug 2026-12-12): la relación de equipo de una
        // SECRETARIA o un ABOGADO aprendiz ES su asignación de apoyo.
        // Sin esta fila en asignaciones_apoyo, la persona creada con
        // abogado relacionado no aparecía en «Apoyo entre el equipo» ni
        // el abogado podía darle alcance a sus casos. crear() valida de
        // nuevo (admin, misma firma, rol) y notifica a ambos.
        String rol = persona.getRol() != null ? persona.getRol().getNombre() : null;
        if (rol != null && ("SECRETARIA".equalsIgnoreCase(rol.trim())
                || "ABOGADO".equalsIgnoreCase(rol.trim()))
                && !asignacionApoyoRepository
                        .existsByPersonaApoyo_IdAndAbogado_IdAndActivoTrue(idPersona, idAbogado)) {
            asignacionApoyoService.crear(new AsignacionApoyoRequestDTO(idPersona, idAbogado));
        }
        return equipoAbogadoMapper.toResponse(guardado);
    }

    @Override
    @Transactional(readOnly = true)
    public EquipoAbogadoResponseDTO obtenerPorId(Integer id) {
        Integer idAsignacion = Validaciones.requerirId(id, "id");
        Equipo_Abogados ea = equipoAbogadoRepository.findById(idAsignacion)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        contextoSeguridad.verificarAccesoAAbogado(ea.getAbogado());
        return equipoAbogadoMapper.toResponse(ea);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EquipoAbogadoResponseDTO> listarTodosActivos() {
        return listarTodosActivos(0, Paginacion.TAMANO_POR_DEFECTO);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EquipoAbogadoResponseDTO> listarTodosActivos(int page, int size) {
        // C8 + N4 (corregido V5): TODOS ven solo las asignaciones activas
        // de su propia firma (la variante con firma del repositorio, H3).
        // Un admin de la firma A ya no ve datos de la B. La excepción es
        // el admin SIN firma resoluble — el súper admin (global por
        // definición: idFirmaAutenticada() siempre es vacío para él) y el
        // admin bootstrap (legado) — que usa la variante GLOBAL del
        // repositorio (findAllActiveWithRelationships, ya existía sin
        // llamador): antes veía lista vacía. Un no-admin sin firma sigue
        // recibiendo el 403 de idFirmaAutenticadaRequerida() en el helper.
        Integer firmaId = firmaDeAlcanceONullParaAdminSinFirma();
        if (firmaId == null) {
            return equipoAbogadoMapper.toResponseList(
                    equipoAbogadoRepository.findAllActiveWithRelationships(Paginacion.crear(page, size)));
        }
        return equipoAbogadoMapper.toResponseList(
                equipoAbogadoRepository.findAllActiveWithRelationshipsByFirma(firmaId, Paginacion.crear(page, size)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<EquipoAbogadoResponseDTO> listarPorAbogado(Integer idAbogado) {
        return listarPorAbogado(idAbogado, 0, Paginacion.TAMANO_POR_DEFECTO);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EquipoAbogadoResponseDTO> listarPorAbogado(Integer idAbogado, int page, int size) {
        Integer id = Validaciones.requerirId(idAbogado, "idAbogado");
        var abogado = abogadoRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        contextoSeguridad.verificarAccesoAAbogado(abogado);
        return equipoAbogadoMapper.toResponseList(
                equipoAbogadoRepository.findByAbogado_Id(id, Paginacion.crear(page, size)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<EquipoAbogadoResponseDTO> listarActivosPorAbogado(Integer idAbogado) {
        return listarActivosPorAbogado(idAbogado, 0, Paginacion.TAMANO_POR_DEFECTO);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EquipoAbogadoResponseDTO> listarActivosPorAbogado(Integer idAbogado, int page, int size) {
        Integer id = Validaciones.requerirId(idAbogado, "idAbogado");
        var abogado = abogadoRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        contextoSeguridad.verificarAccesoAAbogado(abogado);
        return equipoAbogadoMapper.toResponseList(
                equipoAbogadoRepository.findByAbogado_IdAndActivoTrue(id, Paginacion.crear(page, size)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<EquipoAbogadoResponseDTO> listarPorPersona(Integer idPersona) {
        return listarPorPersona(idPersona, 0, Paginacion.TAMANO_POR_DEFECTO);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EquipoAbogadoResponseDTO> listarPorPersona(Integer idPersona, int page, int size) {
        Integer id = Validaciones.requerirId(idPersona, "idPersona");
        // M21: solo la propia persona o un administrador pueden consultar
        // las asignaciones de una persona.
        contextoSeguridad.verificarMismaPersona(id);
        // C8/H3 + N4: alcance por firma en JPQL (variante con firma y
        // paginada), no filtrado en memoria. El admin SIN firma (súper
        // admin global o bootstrap) usa la variante global; un no-admin
        // sin firma recibe el 403 del helper, nunca lista vacía silenciosa.
        Integer firmaId = firmaDeAlcanceONullParaAdminSinFirma();
        if (firmaId == null) {
            return equipoAbogadoMapper.toResponseList(
                    equipoAbogadoRepository.findByPersonaId(id, Paginacion.crear(page, size)));
        }
        return equipoAbogadoMapper.toResponseList(
                equipoAbogadoRepository.findByPersonaIdAndFirma(id, firmaId, Paginacion.crear(page, size)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<EquipoAbogadoResponseDTO> listarPorTipoRelacion(Integer idTipoRelacion) {
        return listarPorTipoRelacion(idTipoRelacion, 0, Paginacion.TAMANO_POR_DEFECTO);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EquipoAbogadoResponseDTO> listarPorTipoRelacion(Integer idTipoRelacion, int page, int size) {
        Integer id = Validaciones.requerirId(idTipoRelacion, "idTipoRelacion");
        // C8/H3 + N4: alcance por firma en JPQL, nunca filtrado en memoria.
        // El admin SIN firma (súper admin global o bootstrap) usa la
        // variante global; un no-admin sin firma recibe el 403 del helper.
        Integer firmaId = firmaDeAlcanceONullParaAdminSinFirma();
        if (firmaId == null) {
            return equipoAbogadoMapper.toResponseList(
                    equipoAbogadoRepository.findByTipoRelacionId(id, Paginacion.crear(page, size)));
        }
        return equipoAbogadoMapper.toResponseList(
                equipoAbogadoRepository.findByTipoRelacionIdAndFirma(id, firmaId, Paginacion.crear(page, size)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<EquipoAbogadoResponseDTO> listarActivosPorTipoRelacion(Integer idTipoRelacion) {
        return listarActivosPorTipoRelacion(idTipoRelacion, 0, Paginacion.TAMANO_POR_DEFECTO);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EquipoAbogadoResponseDTO> listarActivosPorTipoRelacion(Integer idTipoRelacion, int page, int size) {
        Integer id = Validaciones.requerirId(idTipoRelacion, "idTipoRelacion");
        // C8/H3 + N4: la antigua rama admin llamaba a
        // findActiveByRelationshipType, variante global que el Lote 2 borró
        // del repositorio (el código ya no compilaba). Ahora TODOS usan la
        // variante con firma y paginada, salvo el admin SIN firma (súper
        // admin global o bootstrap), que usa la variante global paginada
        // repuesta en el repositorio; un no-admin sin firma recibe el 403
        // del helper.
        Integer firmaId = firmaDeAlcanceONullParaAdminSinFirma();
        if (firmaId == null) {
            return equipoAbogadoMapper.toResponseList(
                    equipoAbogadoRepository.findActiveByRelationshipType(id, Paginacion.crear(page, size)));
        }
        return equipoAbogadoMapper.toResponseList(
                equipoAbogadoRepository.findActiveByRelationshipTypeAndFirma(id, firmaId, Paginacion.crear(page, size)));
    }

    @Override
    @Transactional
    public void desactivarAsignacion(Integer idAbogado, Integer idPersona) {
        Integer idAb = Validaciones.requerirId(idAbogado, "idAbogado");
        Integer idPe = Validaciones.requerirId(idPersona, "idPersona");
        Equipo_Abogados asignacion = equipoAbogadoRepository.findByAbogado_IdAndPersona_IdAndActivoTrue(idAb, idPe)
                .orElseThrow(() -> new EntityNotFoundException("No se encontró una asignación activa."));

        contextoSeguridad.verificarAccesoAAbogado(asignacion.getAbogado());
        asignacion.setActivo(false); // Desactivación lógica segura
        equipoAbogadoRepository.save(asignacion);
    }

    @Override
    @Transactional
    public void eliminarAsignacion(Integer id) {
        Integer idAsignacion = Validaciones.requerirId(id, "id");
        Equipo_Abogados asignacion = equipoAbogadoRepository.findById(idAsignacion)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        contextoSeguridad.verificarAccesoAAbogado(asignacion.getAbogado());
        equipoAbogadoRepository.delete(asignacion);
    }

    /**
     * N4: firma de alcance para los listados por firma. Devuelve null solo
     * para el admin SIN firma resoluble (súper admin global o bootstrap):
     * esos listados usan la variante GLOBAL del repositorio, nunca lista
     * vacía. Un no-admin sin firma sigue recibiendo el 403 de
     * idFirmaAutenticadaRequerida().
     */
    private Integer firmaDeAlcanceONullParaAdminSinFirma() {
        // Fase 2B-FIX (G1): los listados de equipo son personal de firma;
        // sin esta guarda un CLIENTE con firma veía las asignaciones de
        // TODA su firma (esta vía no pasa por verificarAccesoAAbogado ni
        // por verificarMismaPersona: la firma presente se devolvía tal cual).
        contextoSeguridad.exigirPersonalDeFirma();
        Optional<Integer> firma = contextoSeguridad.idFirmaAutenticada();
        if (firma.isPresent()) {
            return firma.get();
        }
        if (contextoSeguridad.esAdmin()) {
            return null;
        }
        return contextoSeguridad.idFirmaAutenticadaRequerida();
    }
}
