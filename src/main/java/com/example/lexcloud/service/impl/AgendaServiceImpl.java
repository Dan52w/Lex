package com.example.lexcloud.service.impl;

import com.example.lexcloud.dto.mappers.AgendaMapper;
import com.example.lexcloud.dto.request.AgendaRequestDTO;
import com.example.lexcloud.dto.response.AgendaResponseDTO;
import com.example.lexcloud.entidades.Abogado;
import com.example.lexcloud.entidades.Agenda;
import com.example.lexcloud.entidades.Caso;
import com.example.lexcloud.entidades.EstadoVinculo;
import com.example.lexcloud.entidades.PlazoFlujoDescartado;
import com.example.lexcloud.entidades.Tipo_Agenda;
import com.example.lexcloud.repositorios.Abogado_Repository;
import com.example.lexcloud.repositorios.Agenda_Repository;
import com.example.lexcloud.repositorios.Caso_Repository;
import com.example.lexcloud.repositorios.Persona_Repository;
import com.example.lexcloud.repositorios.PlazoEtapa_Repository;
import com.example.lexcloud.repositorios.PlazoFlujoDescartado_Repository;
import com.example.lexcloud.repositorios.TipoAgenda_Repository;
import com.example.lexcloud.repositorios.VinculoCaso_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import com.example.lexcloud.service.AgendaService;
import com.example.lexcloud.util.Paginacion;
import com.example.lexcloud.util.Validaciones;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class AgendaServiceImpl implements AgendaService {

    /** Zona horaria de operación (B6). */
    private static final ZoneId ZONA_BOGOTA = ZoneId.of("America/Bogota");

    private final Caso_Repository casoRepository;
    private final Abogado_Repository abogadoRepository;
    private final TipoAgenda_Repository tipoAgendaRepository;
    private final Agenda_Repository agendaRepository;
    private final AgendaMapper agendaMapper;
    private final ContextoSeguridad contextoSeguridad;
    private final GuardaPermisosVinculo guardaPermisosVinculo;
    private final VinculoCaso_Repository vinculoCasoRepository;
    private final PlazoFlujoDescartado_Repository plazoDescartadoRepository;
    private final PlazoEtapa_Repository plazoEtapaRepository;
    private final Persona_Repository personaRepository;

    public AgendaServiceImpl(Caso_Repository casoRepository,
                             Abogado_Repository abogadoRepository,
                             TipoAgenda_Repository tipoAgendaRepository,
                             Agenda_Repository agendaRepository,
                             AgendaMapper agendaMapper,
                             ContextoSeguridad contextoSeguridad,
                             GuardaPermisosVinculo guardaPermisosVinculo,
                             VinculoCaso_Repository vinculoCasoRepository,
                             PlazoFlujoDescartado_Repository plazoDescartadoRepository,
                             PlazoEtapa_Repository plazoEtapaRepository,
                             Persona_Repository personaRepository) {
        this.casoRepository = casoRepository;
        this.abogadoRepository = abogadoRepository;
        this.tipoAgendaRepository = tipoAgendaRepository;
        this.agendaRepository = agendaRepository;
        this.agendaMapper = agendaMapper;
        this.contextoSeguridad = contextoSeguridad;
        this.guardaPermisosVinculo = guardaPermisosVinculo;
        this.vinculoCasoRepository = vinculoCasoRepository;
        this.plazoDescartadoRepository = plazoDescartadoRepository;
        this.plazoEtapaRepository = plazoEtapaRepository;
        this.personaRepository = personaRepository;
    }

    @Override
    @Transactional
    public AgendaResponseDTO guardar(AgendaRequestDTO request) {
        Validaciones.requerirNoNulo(request, "request");
        Validaciones.requerirId(request.idCaso(), "idCaso");
        Validaciones.requerirId(request.idAbogado(), "idAbogado");
        Validaciones.requerirId(request.idTipoAgenda(), "idTipoAgenda");

        // M25: verificarAccesoACaso ya rechaza el caso raíz.
        contextoSeguridad.verificarAccesoACaso(request.idCaso());
        // V15: crear agendas del caso exige puede_agendar, salvo admin o
        // Principal autorizado.
        guardaPermisosVinculo.exigirPuedeAgendar(request.idCaso());
        // A7: la fecha debe ser futura, también en el servicio (además del
        // @Future del DTO, que solo actúa si el controlador valida).
        validarFechaFutura(request.fechaExp());

        Agenda agenda = agendaMapper.toEntity(request);

        // B6: descripción null en guardar -> "" (la columna es NOT NULL);
        // en actualizar null conserva el valor actual (ver actualizar()).
        if (agenda.getActiva() == null) {
            agenda.setActiva(true);
        }
        if (agenda.getDescripcion() == null) {
            agenda.setDescripcion("");
        }

        Abogado abogado = abogadoRepository.findById(request.idAbogado())
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        // A1: acceso por el helper central + abogado y persona activos.
        verificarAbogadoActivo(abogado);
        verificarAbogadoVinculadoAlCaso(abogado, request.idCaso());
        agenda.setAbogado(abogado);

        Caso caso = casoRepository.findById(request.idCaso())
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        // A1: no se agenda sobre un caso inactivo.
        verificarCasoActivo(caso);
        agenda.setCaso(caso);

        agenda.setTipo_Agenda(tipoAgendaRepository.findById(request.idTipoAgenda())
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado")));

        // A7: sin doble reserva del mismo abogado en la misma fecha/hora.
        verificarSinDobleReserva(abogado.getId(), agenda.getFechaExp(), null);

        return agendaMapper.toResponse(agendaRepository.save(agenda));
    }

    @Override
    public List<AgendaResponseDTO> listarAbogado(Integer idAbogado) {
        return listarAbogado(idAbogado, 0, Paginacion.TAMANO_POR_DEFECTO);
    }

    @Override
    public List<AgendaResponseDTO> listarAbogado(Integer idAbogado, int page, int size) {
        verificarAccesoAAgendaDeAbogado(idAbogado);
        List<Agenda> agendas = agendaRepository.findByAbogadoId(idAbogado, Paginacion.crear(page, size));

        return agendaMapper.toResponseList(agendas);
    }

    @Override
    public List<AgendaResponseDTO> listarCaso(Integer idCaso) {
        return listarCaso(idCaso, 0, Paginacion.TAMANO_POR_DEFECTO);
    }

    @Override
    public List<AgendaResponseDTO> listarCaso(Integer idCaso, int page, int size) {
        // M25: el caso raíz devuelve lista vacía (nunca tiene agendas).
        if (!tieneAccesoACasoParaListado(idCaso)) {
            return List.of();
        }
        List<Agenda> agendas = agendaRepository.findByCasoId(idCaso, Paginacion.crear(page, size));

        return agendaMapper.toResponseList(agendas);
    }

    @Override
    public List<AgendaResponseDTO> listarAbogadoFechaRange(Integer idAbogado, LocalDateTime inicio, LocalDateTime fin) {
        return listarAbogadoFechaRange(idAbogado, inicio, fin, 0, Paginacion.TAMANO_POR_DEFECTO);
    }

    @Override
    public List<AgendaResponseDTO> listarAbogadoFechaRange(Integer idAbogado, LocalDateTime inicio, LocalDateTime fin, int page, int size) {
        validarRango(inicio, fin);
        verificarAccesoAAgendaDeAbogado(idAbogado);
        List<Agenda> agendas = agendaRepository.findAgendaByAbogadoAndFechaRange(idAbogado, inicio, fin, Paginacion.crear(page, size));

        return agendaMapper.toResponseList(agendas);
    }

    @Override
    public List<AgendaResponseDTO> listarCasoFechaRange(Integer idCaso, LocalDateTime inicio, LocalDateTime fin) {
        return listarCasoFechaRange(idCaso, inicio, fin, 0, Paginacion.TAMANO_POR_DEFECTO);
    }

    @Override
    public List<AgendaResponseDTO> listarCasoFechaRange(Integer idCaso, LocalDateTime inicio, LocalDateTime fin, int page, int size) {
        validarRango(inicio, fin);
        // M25: el caso raíz devuelve lista vacía (nunca tiene agendas).
        if (!tieneAccesoACasoParaListado(idCaso)) {
            return List.of();
        }
        List<Agenda> agendas = agendaRepository.findByCasoIdAndFechaRange(idCaso, inicio, fin, Paginacion.crear(page, size));

        return agendaMapper.toResponseList(agendas);
    }

    @Override
    public List<AgendaResponseDTO> listarProximaCitas(Integer idAbogado) {
        return listarProximaCitas(idAbogado, 0, Paginacion.TAMANO_POR_DEFECTO);
    }

    @Override
    public List<AgendaResponseDTO> listarProximaCitas(Integer idAbogado, int page, int size) {
        verificarAccesoAAgendaDeAbogado(idAbogado);
        List<Agenda> agendas = agendaRepository.findProximasCitasByAbogado(idAbogado, Paginacion.crear(page, size));

        return agendaMapper.toResponseList(agendas);
    }

    @Override
    public List<AgendaResponseDTO> listarMisAgendas(LocalDateTime inicio, LocalDateTime fin) {
        return listarMisAgendas(inicio, fin, 0, Paginacion.TAMANO_POR_DEFECTO);
    }

    @Override
    public List<AgendaResponseDTO> listarMisAgendas(LocalDateTime inicio, LocalDateTime fin, int page, int size) {
        // Fase 2B-FIX (G1): la agenda es alcance del personal de firma
        // (esta vía no pasa por verificarAccesoACaso).
        contextoSeguridad.exigirPersonalDeFirma();
        validarRango(inicio, fin);
        // V5 (dashboard): la agenda es del ALCANCE del usuario, no de un
        // abogado concreto. Antes el front resolvía el abogado por persona
        // (GET /api/abogados/persona/{id}) y el súper admin, el admin sin
        // perfil de abogado y la secretaria caían en 404: el dashboard
        // entero quedaba en estado de error aunque casos y clientes sí
        // cargaran. Ese endpoint por abogado se conserva; este es el
        // listado por alcance:
        // - Súper admin o admin bootstrap (sin firma resoluble): TODAS las
        //   firmas (idFirmaAutenticada() es vacío para ambos).
        // - Admin CON firma: todas las agendas activas de su firma.
        // - Abogado u otro rol CON firma: solo su propia agenda (perfil de
        //   abogado activo; sin perfil no hay agenda propia: lista vacía,
        //   nunca 403 ni 404).
        // - No-admin SIN firma resoluble: lista vacía (fail-closed, como
        //   ClienteServiceImpl.listarMiFirma).
        Optional<Integer> firma = contextoSeguridad.idFirmaAutenticada();
        if (firma.isPresent()) {
            if (contextoSeguridad.esAdmin()) {
                return agendaMapper.toResponseList(agendaRepository.findByFirmaEnRango(
                        firma.get(), inicio, fin, Paginacion.crear(page, size)));
            }
            return abogadoRepository.findByPersonaIdActivo(contextoSeguridad.idPersonaAutenticada())
                    .map(abogado -> agendaRepository.findAgendaByAbogadoAndFechaRange(
                            abogado.getId(), inicio, fin, Paginacion.crear(page, size)))
                    .map(agendaMapper::toResponseList)
                    .orElse(List.of());
        }
        if (contextoSeguridad.esAdmin()) {
            return agendaMapper.toResponseList(agendaRepository.findActivasEnRango(
                    inicio, fin, Paginacion.crear(page, size)));
        }
        return List.of();
    }

    @Override
    public Optional<AgendaResponseDTO> buscarPorId(Integer id) {
        return agendaRepository.findById(id)
                .map(agenda -> {
                    // M6: un agenda sin caso no puede verificarse: 404
                    // genérico en lugar de NPE.
                    if (agenda.getCaso() == null) {
                        throw new EntityNotFoundException("Recurso no encontrado");
                    }
                    contextoSeguridad.verificarAccesoACaso(agenda.getCaso().getId());
                    return agendaMapper.toResponse(agenda);
                });
    }

    @Override
    @Transactional
    public AgendaResponseDTO actualizar(Integer id, AgendaRequestDTO request) {
        Validaciones.requerirId(id, "id");
        Validaciones.requerirNoNulo(request, "request");
        Validaciones.requerirId(request.idCaso(), "idCaso");
        Validaciones.requerirId(request.idAbogado(), "idAbogado");
        Validaciones.requerirId(request.idTipoAgenda(), "idTipoAgenda");

        Agenda oldAgenda = agendaRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        // M9 + A7: una agenda inactiva no se modifica ni se reactiva (no hay
        // flujo de reactivación de agendas).
        if (!Boolean.TRUE.equals(oldAgenda.getActiva())) {
            throw new IllegalArgumentException("No se puede modificar una agenda inactiva.");
        }

        // Solo se puede modificar una agenda de un caso al que se tiene acceso,
        // y el caso destino también debe ser accesible. M25: ambas llamadas
        // ya rechazan el caso raíz.
        if (oldAgenda.getCaso() == null) {
            throw new EntityNotFoundException("Recurso no encontrado");
        }
        contextoSeguridad.verificarAccesoACaso(oldAgenda.getCaso().getId());
        contextoSeguridad.verificarAccesoACaso(request.idCaso());
        // V15: editar exige puede_agendar en el caso de la agenda y,
        // si se mueve, también en el caso destino.
        guardaPermisosVinculo.exigirPuedeAgendar(oldAgenda.getCaso().getId());
        if (!request.idCaso().equals(oldAgenda.getCaso().getId())) {
            guardaPermisosVinculo.exigirPuedeAgendar(request.idCaso());
        }

        Abogado nuevoAbogado = abogadoRepository.findById(request.idAbogado())
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        // A1: acceso por el helper central + abogado y persona activos.
        verificarAbogadoActivo(nuevoAbogado);
        verificarAbogadoVinculadoAlCaso(nuevoAbogado, request.idCaso());
        Caso nuevoCaso = casoRepository.findById(request.idCaso())
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        // A1: no se mueve una agenda a un caso inactivo.
        verificarCasoActivo(nuevoCaso);
        Tipo_Agenda nuevoTipoAgenda = tipoAgendaRepository.findById(request.idTipoAgenda())
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));

        // Flujos fase 2 (V18): si una agenda de flujo se mueve a otro
        // caso, en el caso origen queda tombstone (no resucita sola) y
        // la agenda pasa a MANUAL sin plazo plantilla en el destino.
        if ("FLUJO".equals(oldAgenda.getOrigen())
                && oldAgenda.getIdPlazoEtapa() != null
                && !request.idCaso().equals(oldAgenda.getCaso().getId())) {
            registrarTombstone(oldAgenda.getCaso(), oldAgenda.getIdPlazoEtapa());
            oldAgenda.setOrigen("MANUAL");
            oldAgenda.setIdPlazoEtapa(null);
        }
        oldAgenda.setAbogado(nuevoAbogado);
        oldAgenda.setCaso(nuevoCaso);
        oldAgenda.setTipo_Agenda(nuevoTipoAgenda);
        // Solo se sobrescriben los opcionales cuando vienen con valor.
        // B6: descripción null -> conserva el valor actual (en guardar,
        // en cambio, null -> "" porque la columna es NOT NULL).
        if (request.descripcion() != null) {
            oldAgenda.setDescripcion(request.descripcion());
        }
        if (request.fechaExp() != null) {
            // A7 + P4/P10: la nueva fecha debe ser futura solo si CAMBIÓ.
            // Sin este chequeo, editar solo la descripción de una agenda
            // vencida daba 400 (el @Future del DTO se quitó por lo mismo:
            // la regla vive aquí, no en el DTO).
            if (!request.fechaExp().equals(oldAgenda.getFechaExp())) {
                validarFechaFutura(request.fechaExp());
            }
            oldAgenda.setFechaExp(request.fechaExp());
        }
        if (request.activa() != null) {
            oldAgenda.setActiva(request.activa());
            if (Boolean.FALSE.equals(request.activa())) {
                registrarTombstoneSiEsDeFlujo(oldAgenda);
            }
        }

        // A7: sin doble reserva del mismo abogado en la misma fecha/hora,
        // excluyendo la propia agenda del chequeo.
        verificarSinDobleReserva(
                nuevoAbogado.getId(), oldAgenda.getFechaExp(), oldAgenda.getId());

        return agendaMapper.toResponse(agendaRepository.save(oldAgenda));
    }

    @Override
    @Transactional
    public void desactivarAgenda(Integer id) {
        Validaciones.requerirId(id, "id");
        Agenda agenda = agendaRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));

        if (agenda.getCaso() == null) {
            throw new EntityNotFoundException("Recurso no encontrado");
        }
        contextoSeguridad.verificarAccesoACaso(agenda.getCaso().getId());
        // V15: desactivar es editar la agenda: misma guarda puede_agendar.
        guardaPermisosVinculo.exigirPuedeAgendar(agenda.getCaso().getId());
        agenda.setActiva(false);
        // Flujos fase 2 (V18): borrar una agenda de flujo deja tombstone
        // para que el motor automático no la resucite.
        registrarTombstoneSiEsDeFlujo(agenda);

        agendaRepository.save(agenda);
    }

    private void registrarTombstoneSiEsDeFlujo(Agenda agenda) {
        if ("FLUJO".equals(agenda.getOrigen())
                && agenda.getIdPlazoEtapa() != null && agenda.getCaso() != null) {
            registrarTombstone(agenda.getCaso(), agenda.getIdPlazoEtapa());
        }
    }

    private void registrarTombstone(Caso caso, Integer idPlazoEtapa) {
        if (plazoDescartadoRepository
                .existsByCaso_IdAndPlazoEtapa_Id(caso.getId(), idPlazoEtapa)) {
            return;
        }
        plazoEtapaRepository.findById(idPlazoEtapa).ifPresent(plazo -> {
            PlazoFlujoDescartado tombstone = new PlazoFlujoDescartado();
            tombstone.setCaso(caso);
            tombstone.setPlazoEtapa(plazo);
            tombstone.setDescartadoPor(personaRepository
                    .findById(contextoSeguridad.idPersonaAutenticada())
                    .orElse(null));
            tombstone.setDescartadoEn(OffsetDateTime.now(ZONA_BOGOTA));
            plazoDescartadoRepository.save(tombstone);
        });
    }


    /**
     * Agenda de un abogado concreto (listados por abogado): solo el propio
     * abogado o un administrador (de su firma; súper admin/bootstrap
     * global, vía {@code verificarAccesoAAbogado}). Endurecido el
     * 11-dic-2026: antes {@code verificarAccesoAAbogadoPorId} dejaba a
     * cualquier compañero de firma listar la agenda de otro, y el DTO trae
     * id y título del caso de cada cita — casos a los que ese compañero ya
     * no tiene acceso sin vínculo AUTORIZADO. Colega sin ser admin: 404
     * neutro, indistinguible de abogado inexistente.
     */
    private void verificarAccesoAAgendaDeAbogado(Integer idAbogado) {
        contextoSeguridad.exigirPersonalDeFirma();
        if (idAbogado == null) {
            throw new IllegalArgumentException("Debe indicar el abogado.");
        }
        Abogado abogado = abogadoRepository.findById(idAbogado)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        boolean esPropio = abogado.getPersona() != null
                && abogado.getPersona().getId().equals(contextoSeguridad.idPersonaAutenticada());
        if (esPropio) {
            return;
        }
        if (!contextoSeguridad.esAdmin()) {
            throw new EntityNotFoundException("Recurso no encontrado");
        }
        // Admin: acotado a su firma (súper admin/bootstrap, global).
        contextoSeguridad.verificarAccesoAAbogado(abogado);
    }

    /**
     * A1: acceso al abogado por el helper CENTRAL de ContextoSeguridad y
     * comprobación de activo (persona y registro de abogado). El helper
     * privado que hacía esto aquí se eliminó (M8).
     */
    private void verificarAbogadoActivo(Abogado abogado) {
        contextoSeguridad.verificarAccesoAAbogado(abogado);
        if (abogado.getPersona() == null
                || !Boolean.TRUE.equals(abogado.getPersona().getActivo())
                || !Boolean.TRUE.equals(abogado.getActivo())) {
            throw new IllegalArgumentException("El abogado no está activo.");
        }
    }

    /**
     * OWASP: el abogado destino de una agenda debe tener vínculo
     * AUTORIZADO con el caso (sin excepción para admin: la agenda le
     * muestra el caso en su listado, así que agendar a un colega sin
     * vínculo le filtraría un caso al que no tiene acceso).
     */
    private void verificarAbogadoVinculadoAlCaso(Abogado abogado, Integer idCaso) {
        if (abogado.getPersona() == null
                || !vinculoCasoRepository.existsByPersonaFirma_IdAndCaso_IdAndEstado(
                        abogado.getPersona().getId(), idCaso, EstadoVinculo.AUTORIZADO)) {
            throw new SecurityException(
                    "El abogado destino no tiene un vínculo autorizado con este caso.");
        }
    }

    /** A1: no se agenda sobre un caso inactivo. */
    private void verificarCasoActivo(Caso caso) {
        if (!Boolean.TRUE.equals(caso.getActivo())) {
            throw new IllegalArgumentException("El caso no está activo.");
        }
    }

    /** A7: la fecha de la cita debe ser posterior al momento actual. */
    private void validarFechaFutura(LocalDateTime fechaExp) {
        if (fechaExp == null || !fechaExp.isAfter(LocalDateTime.now(ZONA_BOGOTA))) {
            throw new IllegalArgumentException("La fecha de la cita debe ser posterior a la actual.");
        }
    }

    /**
     * A7: rechaza la doble reserva (otra agenda ACTIVA del mismo abogado en
     * la misma fecha/hora). {@code idExcluir} excluye la propia agenda en
     * actualizar(); null en guardar().
     */
    private void verificarSinDobleReserva(Integer idAbogado, LocalDateTime fechaExp, Integer idExcluir) {
        boolean existe = (idExcluir == null)
                ? agendaRepository.existsByAbogado_IdAndFechaExpAndActivaTrue(idAbogado, fechaExp)
                : agendaRepository.existsByAbogado_IdAndFechaExpAndActivaTrueAndIdNot(idAbogado, fechaExp, idExcluir);
        if (existe) {
            throw new IllegalStateException("Ya existe una cita activa para ese abogado en esa fecha y hora.");
        }
    }

    /** M6: rango válido (inicio/fin no null, inicio <= fin). */
    private void validarRango(LocalDateTime inicio, LocalDateTime fin) {
        Validaciones.requerirNoNulo(inicio, "inicio");
        Validaciones.requerirNoNulo(fin, "fin");
        if (inicio.isAfter(fin)) {
            throw new IllegalArgumentException("La fecha de inicio debe ser anterior o igual a la fecha de fin.");
        }
    }

    /**
     * M25: acceso a un caso para un LISTADO por caso. Devuelve false solo
     * cuando verificarAccesoACaso deniega con SecurityException por el caso
     * raíz (id 1, que nunca tiene agendas): el listado lo traduce en lista
     * vacía en lugar de 403, sin guarda por id mágico en el servicio. Desde
     * el fix G1 la SecurityException TAMBIÉN la lanza
     * exigirPersonalDeFirma() para CLIENTE, así que ese caso NO se traga:
     * se re-lanza y el llamador recibe 403 (H2, Fase 3). Un caso
     * inexistente o sin acceso sigue dando 404 genérico
     * (EntityNotFoundException, no capturada aquí).
     */
    private boolean tieneAccesoACasoParaListado(Integer idCaso) {
        try {
            contextoSeguridad.verificarAccesoACaso(idCaso);
            return true;
        } catch (SecurityException ex) {
            // H2: solo el caso raíz consultado por personal de firma se
            // traduce en lista vacía; un CLIENTE recibe 403.
            if (!contextoSeguridad.esCliente() && Integer.valueOf(1).equals(idCaso)) {
                return false;
            }
            throw ex;
        }
    }
}
