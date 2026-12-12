package com.example.lexcloud.flujos;

import com.example.lexcloud.dto.request.CambiarEtapaRequestDTO;
import com.example.lexcloud.dto.request.FechasCasoRequestDTO;
import com.example.lexcloud.entidades.Abogado;
import com.example.lexcloud.entidades.Agenda;
import com.example.lexcloud.entidades.Caso;
import com.example.lexcloud.entidades.CasoFlujo;
import com.example.lexcloud.entidades.EtapaFlujo;
import com.example.lexcloud.entidades.EventoPlazo;
import com.example.lexcloud.entidades.Firma;
import com.example.lexcloud.entidades.FlujoRama;
import com.example.lexcloud.entidades.Persona;
import com.example.lexcloud.entidades.PlazoEtapa;
import com.example.lexcloud.entidades.TipoTermino;
import com.example.lexcloud.entidades.TipoTransicion;
import com.example.lexcloud.entidades.Tipo_Agenda;
import com.example.lexcloud.entidades.TransicionEtapa;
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
import com.example.lexcloud.service.NotificacionService;
import com.example.lexcloud.service.impl.FlujoCasoServiceImpl;
import com.example.lexcloud.service.impl.GuardaPermisosVinculo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Plazos automáticos de flujo (fase 2, V18): al avanzar de etapa se
 * crean las agendas de los plazos ENTRADA_ETAPA calculables con aviso
 * al Principal; interruptor de firma apagado = propuestas de fase 1;
 * sin duplicados y sin resucitar descartados (tombstone); registrar la
 * fecha disparadora crea los plazos de ese evento.
 */
class PlazosAutomaticosTest {

    private EtapaFlujo_Repository etapaRepository;
    private TransicionEtapa_Repository transicionRepository;
    private ChecklistEtapa_Repository checklistRepository;
    private PlazoEtapa_Repository plazoRepository;
    private CasoFlujo_Repository casoFlujoRepository;
    private Caso_Repository casoRepository;
    private Persona_Repository personaRepository;
    private Abogado_Repository abogadoRepository;
    private Agenda_Repository agendaRepository;
    private TipoAgenda_Repository tipoAgendaRepository;
    private VinculoCaso_Repository vinculoCasoRepository;
    private PlazoFlujoDescartado_Repository descartadoRepository;
    private NotificacionService notificacionService;
    private ContextoSeguridad contexto;
    private FlujoCasoServiceImpl servicio;

    private Caso caso;
    private FlujoRama flujo;
    private EtapaFlujo demanda;
    private EtapaFlujo admision;
    private PlazoEtapa traslado;

    @BeforeEach
    void preparar() {
        etapaRepository = mock(EtapaFlujo_Repository.class);
        transicionRepository = mock(TransicionEtapa_Repository.class);
        checklistRepository = mock(ChecklistEtapa_Repository.class);
        plazoRepository = mock(PlazoEtapa_Repository.class);
        casoFlujoRepository = mock(CasoFlujo_Repository.class);
        casoRepository = mock(Caso_Repository.class);
        personaRepository = mock(Persona_Repository.class);
        abogadoRepository = mock(Abogado_Repository.class);
        agendaRepository = mock(Agenda_Repository.class);
        tipoAgendaRepository = mock(TipoAgenda_Repository.class);
        vinculoCasoRepository = mock(VinculoCaso_Repository.class);
        descartadoRepository = mock(PlazoFlujoDescartado_Repository.class);
        notificacionService = mock(NotificacionService.class);
        contexto = mock(ContextoSeguridad.class);
        servicio = new FlujoCasoServiceImpl(
                mock(FlujoRama_Repository.class), etapaRepository,
                transicionRepository, checklistRepository, plazoRepository,
                casoFlujoRepository, mock(CasoChecklist_Repository.class),
                casoRepository, personaRepository, abogadoRepository,
                agendaRepository, tipoAgendaRepository, vinculoCasoRepository,
                mock(HistorialCambio_Repository.class),
                mock(SubtipoCaso_Repository.class), contexto,
                mock(GuardaPermisosVinculo.class),
                mock(AuditoriaSeguridadService.class),
                descartadoRepository, notificacionService);

        Firma firma = new Firma();
        firma.setId(10);
        firma.setCrearPlazosAutomaticos(true);
        caso = new Caso();
        caso.setId(100);
        caso.setTitulo("Caso 100");
        caso.setActivo(true);
        caso.setFirma(firma);
        caso.setFecha_Inicio(LocalDate.of(2026, 12, 11));

        flujo = new FlujoRama();
        flujo.setId(1);
        flujo.setClave("civil-verbal");
        flujo.setNombre("Civil — Verbal");
        flujo.setActivo(true);
        demanda = etapa(12, "demanda", 2);
        admision = etapa(13, "admision-traslado", 3);

        traslado = new PlazoEtapa();
        traslado.setId(500);
        traslado.setEtapa(admision);
        traslado.setNombre("Traslado al demandado");
        traslado.setCantidad(20);
        traslado.setTipoTermino(TipoTermino.HABIL);
        traslado.setEvento(EventoPlazo.ENTRADA_ETAPA);
        traslado.setEsCaducidad(false);

        CasoFlujo casoFlujo = new CasoFlujo();
        casoFlujo.setId(1);
        casoFlujo.setCaso(caso);
        casoFlujo.setFlujo(flujo);
        casoFlujo.setEtapaActual(demanda);
        casoFlujo.setEntroEn(OffsetDateTime.now());
        when(casoRepository.findById(100)).thenReturn(Optional.of(caso));
        when(casoFlujoRepository.findByCaso_Id(100)).thenReturn(Optional.of(casoFlujo));
        when(etapaRepository.findById(13)).thenReturn(Optional.of(admision));
        TransicionEtapa transicion = new TransicionEtapa();
        transicion.setEtapaOrigen(demanda);
        transicion.setEtapaDestino(admision);
        transicion.setTipo(TipoTransicion.SIGUIENTE);
        when(transicionRepository.findByEtapaOrigen_Id(12)).thenReturn(List.of(transicion));
        when(transicionRepository.findByEtapaOrigen_Id(13)).thenReturn(List.of());
        when(checklistRepository.findByEtapa_IdOrderByOrdenAsc(any()))
                .thenReturn(List.of());
        when(etapaRepository.findByFlujo_IdOrderByOrdenAsc(1))
                .thenReturn(List.of(demanda, admision));
        when(plazoRepository.findByEtapa_IdOrderByIdAsc(12)).thenReturn(List.of());
        when(plazoRepository.findByEtapa_IdOrderByIdAsc(13)).thenReturn(List.of(traslado));
        when(agendaRepository.findByCaso_IdAndIdPlazoEtapa(any(), any()))
                .thenReturn(List.of());
        when(vinculoCasoRepository.findPrincipalesDelCaso(any(), any(), any()))
                .thenReturn(List.of());
        when(contexto.idPersonaAutenticada()).thenReturn(7);
        Persona ana = persona(7);
        when(personaRepository.findById(7)).thenReturn(Optional.of(ana));
        Abogado abogado = new Abogado();
        abogado.setId(70);
        abogado.setPersona(ana);
        abogado.setFirma(firma);
        when(abogadoRepository.findByPersonaIdActivo(7)).thenReturn(Optional.of(abogado));
        Tipo_Agenda vencimiento = new Tipo_Agenda();
        vencimiento.setId(5);
        vencimiento.setNombre("Vencimiento");
        when(tipoAgendaRepository.findByNombre("Vencimiento"))
                .thenReturn(Optional.of(vencimiento));
        when(agendaRepository.save(any(Agenda.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void alAvanzarCreaAgendaAutomaticaYNotificaAlPrincipal() {
        servicio.cambiarEtapa(100, new CambiarEtapaRequestDTO(13));

        ArgumentCaptor<Agenda> captor = ArgumentCaptor.forClass(Agenda.class);
        verify(agendaRepository).save(captor.capture());
        assertEquals("FLUJO", captor.getValue().getOrigen());
        assertEquals(500, captor.getValue().getIdPlazoEtapa());
        assertEquals(70, captor.getValue().getAbogado().getId());
        verify(notificacionService).notificar(eq(7),
                eq(NotificacionService.TIPO_PLAZO_FLUJO_CREADO),
                any(), any(), eq(100));
    }

    @Test
    void interruptorApagadoNoCreaNada() {
        caso.getFirma().setCrearPlazosAutomaticos(false);

        servicio.cambiarEtapa(100, new CambiarEtapaRequestDTO(13));

        verify(agendaRepository, never()).save(any(Agenda.class));
        verify(notificacionService, never()).notificar(any(), any(), any(), any(), any());
    }

    @Test
    void plazoYaAgendadoNoSeDuplica() {
        Agenda existente = new Agenda();
        existente.setId(900);
        existente.setActiva(true);
        existente.setOrigen("FLUJO");
        existente.setIdPlazoEtapa(500);
        when(agendaRepository.findByCaso_IdAndIdPlazoEtapa(100, 500))
                .thenReturn(List.of(existente));

        servicio.cambiarEtapa(100, new CambiarEtapaRequestDTO(13));

        verify(agendaRepository, never()).save(any(Agenda.class));
    }

    @Test
    void plazoDescartadoNoResucita() {
        when(descartadoRepository.existsByCaso_IdAndPlazoEtapa_Id(100, 500))
                .thenReturn(true);

        servicio.cambiarEtapa(100, new CambiarEtapaRequestDTO(13));

        verify(agendaRepository, never()).save(any(Agenda.class));
    }

    @Test
    void registrarFechaAudienciaCreaPlazoDeAudiencia() {
        PlazoEtapa apelacion = new PlazoEtapa();
        apelacion.setId(501);
        apelacion.setEtapa(demanda);
        apelacion.setNombre("Sustentar apelación");
        apelacion.setCantidad(5);
        apelacion.setTipoTermino(TipoTermino.HABIL);
        apelacion.setEvento(EventoPlazo.AUDIENCIA);
        apelacion.setEsCaducidad(false);
        when(plazoRepository.findByEtapa_IdOrderByIdAsc(12))
                .thenReturn(List.of(apelacion));
        when(plazoRepository.findByEtapa_Flujo_IdAndEsCaducidadTrueOrderByIdAsc(1))
                .thenReturn(List.of());

        servicio.registrarFechas(100, new FechasCasoRequestDTO(
                null, null, LocalDate.of(2026, 12, 11), null));

        assertEquals(LocalDate.of(2026, 12, 11), caso.getFechaAudiencia());
        ArgumentCaptor<Agenda> captor = ArgumentCaptor.forClass(Agenda.class);
        verify(agendaRepository).save(captor.capture());
        assertEquals(501, captor.getValue().getIdPlazoEtapa());
        // 5 días hábiles desde el viernes 2026-12-11 → 2026-12-18 17:00.
        assertEquals(LocalDate.of(2026, 12, 18),
                captor.getValue().getFechaExp().toLocalDate());
    }

    @Test
    void alAutorizarPrincipalCreaPlazosPendientesDeLaEtapaActual() {
        // Caso creado por el administrador: etapa actual con plazo
        // calculable y ningún Principal abogado todavía.
        PlazoEtapa correccion = plazoEntrada(502, demanda);
        when(plazoRepository.findByEtapa_IdOrderByIdAsc(12))
                .thenReturn(List.of(correccion));
        when(plazoRepository.findByEtapa_Flujo_IdAndEsCaducidadTrueOrderByIdAsc(1))
                .thenReturn(List.of());
        // Al autorizar, el Principal (persona 7) ya es abogado activo.
        com.example.lexcloud.entidades.Vinculo_Caso principal =
                new com.example.lexcloud.entidades.Vinculo_Caso();
        principal.setPersonaFirma(persona(7));
        when(vinculoCasoRepository.findPrincipalesDelCaso(any(), any(), any()))
                .thenReturn(List.of(principal));

        servicio.alAutorizarPrincipal(caso, 3);

        ArgumentCaptor<Agenda> captor = ArgumentCaptor.forClass(Agenda.class);
        verify(agendaRepository).save(captor.capture());
        assertEquals(502, captor.getValue().getIdPlazoEtapa());
        assertEquals(70, captor.getValue().getAbogado().getId());
        verify(notificacionService).notificar(eq(7),
                eq(NotificacionService.TIPO_PLAZO_FLUJO_CREADO),
                any(), any(), eq(100));
    }

    @Test
    void dtoAvisaPlazosPendientesSinPrincipal() {
        PlazoEtapa correccion = plazoEntrada(502, demanda);
        when(plazoRepository.findByEtapa_IdOrderByIdAsc(12))
                .thenReturn(List.of(correccion));
        when(plazoRepository.findByEtapa_Flujo_IdAndEsCaducidadTrueOrderByIdAsc(1))
                .thenReturn(List.of());

        // Sin Principal abogado: aviso visible, nada silencioso.
        assertTrue(servicio.obtenerFlujoCaso(100).plazosPendientesSinPrincipal());

        // Con Principal abogado autorizado: ya no hay pendientes por eso.
        com.example.lexcloud.entidades.Vinculo_Caso principal =
                new com.example.lexcloud.entidades.Vinculo_Caso();
        principal.setPersonaFirma(persona(7));
        when(vinculoCasoRepository.findPrincipalesDelCaso(any(), any(), any()))
                .thenReturn(List.of(principal));
        assertFalse(servicio.obtenerFlujoCaso(100).plazosPendientesSinPrincipal());
    }

    private PlazoEtapa plazoEntrada(int id, EtapaFlujo etapa) {
        PlazoEtapa plazo = new PlazoEtapa();
        plazo.setId(id);
        plazo.setEtapa(etapa);
        plazo.setNombre("Corrección");
        plazo.setCantidad(3);
        plazo.setTipoTermino(TipoTermino.HABIL);
        plazo.setEvento(EventoPlazo.ENTRADA_ETAPA);
        plazo.setEsCaducidad(false);
        return plazo;
    }

    private EtapaFlujo etapa(int id, String clave, int orden) {
        EtapaFlujo etapa = new EtapaFlujo();
        etapa.setId(id);
        etapa.setFlujo(flujo);
        etapa.setClave(clave);
        etapa.setNombre(clave);
        etapa.setOrden(orden);
        etapa.setEsTerminal(false);
        etapa.setEsSalidaAnticipada(false);
        return etapa;
    }

    private Persona persona(int id) {
        Persona persona = new Persona();
        persona.setId(id);
        persona.setNombre("Ana");
        persona.setApellido("Abogada");
        return persona;
    }
}
