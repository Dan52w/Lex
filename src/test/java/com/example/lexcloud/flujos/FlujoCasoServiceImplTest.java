package com.example.lexcloud.flujos;

import com.example.lexcloud.dto.request.CambiarEtapaRequestDTO;
import com.example.lexcloud.dto.response.FlujoCasoResponseDTO;
import com.example.lexcloud.entidades.Abogado;
import com.example.lexcloud.entidades.Agenda;
import com.example.lexcloud.entidades.Caso;
import com.example.lexcloud.entidades.CasoFlujo;
import com.example.lexcloud.entidades.ChecklistEtapa;
import com.example.lexcloud.entidades.EtapaFlujo;
import com.example.lexcloud.entidades.EventoPlazo;
import com.example.lexcloud.entidades.Firma;
import com.example.lexcloud.entidades.FlujoRama;
import com.example.lexcloud.entidades.Persona;
import com.example.lexcloud.entidades.PlazoEtapa;
import com.example.lexcloud.entidades.Subtipo_Caso;
import com.example.lexcloud.entidades.TipoChecklistItem;
import com.example.lexcloud.entidades.TipoTermino;
import com.example.lexcloud.entidades.TipoTransicion;
import com.example.lexcloud.entidades.Tipo_Agenda;
import com.example.lexcloud.entidades.Tipo_Caso;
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
import com.example.lexcloud.repositorios.TipoAgenda_Repository;
import com.example.lexcloud.repositorios.TransicionEtapa_Repository;
import com.example.lexcloud.repositorios.VinculoCaso_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import com.example.lexcloud.service.AuditoriaSeguridadService;
import com.example.lexcloud.service.impl.FlujoCasoServiceImpl;
import com.example.lexcloud.service.impl.GuardaPermisosVinculo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Flujos por rama (V16): resolución versionada, grafo de etapas,
 * checklist que avisa sin bloquear y caducidad agendada al crear.
 * Unitarios con Mockito, sin Spring ni BD. En el PC de Daniel:
 * {@code .\gradlew.bat test --tests "com.example.lexcloud.flujos.FlujoCasoServiceImplTest"}
 *
 * <p>La vigencia por fecha la filtra la JPQL de
 * {@code FlujoRama_Repository.findCandidatos}; aquí el mock devuelve los
 * candidatos ya filtrados y se prueba la preferencia del servicio.</p>
 */
class FlujoCasoServiceImplTest {

    private FlujoRama_Repository flujoRepository;
    private EtapaFlujo_Repository etapaRepository;
    private TransicionEtapa_Repository transicionRepository;
    private ChecklistEtapa_Repository checklistEtapaRepository;
    private PlazoEtapa_Repository plazoRepository;
    private CasoFlujo_Repository casoFlujoRepository;
    private CasoChecklist_Repository casoChecklistRepository;
    private Caso_Repository casoRepository;
    private Persona_Repository personaRepository;
    private Abogado_Repository abogadoRepository;
    private Agenda_Repository agendaRepository;
    private TipoAgenda_Repository tipoAgendaRepository;
    private VinculoCaso_Repository vinculoCasoRepository;
    private ContextoSeguridad contexto;
    private FlujoCasoServiceImpl servicio;

    @BeforeEach
    void preparar() {
        flujoRepository = mock(FlujoRama_Repository.class);
        etapaRepository = mock(EtapaFlujo_Repository.class);
        transicionRepository = mock(TransicionEtapa_Repository.class);
        checklistEtapaRepository = mock(ChecklistEtapa_Repository.class);
        plazoRepository = mock(PlazoEtapa_Repository.class);
        casoFlujoRepository = mock(CasoFlujo_Repository.class);
        casoChecklistRepository = mock(CasoChecklist_Repository.class);
        casoRepository = mock(Caso_Repository.class);
        personaRepository = mock(Persona_Repository.class);
        abogadoRepository = mock(Abogado_Repository.class);
        agendaRepository = mock(Agenda_Repository.class);
        tipoAgendaRepository = mock(TipoAgenda_Repository.class);
        vinculoCasoRepository = mock(VinculoCaso_Repository.class);
        contexto = mock(ContextoSeguridad.class);
        // Fase 2: el motor de plazos automáticos consulta estas listas;
        // por defecto vacías (cada test siembra lo suyo).
        when(plazoRepository.findByEtapa_IdOrderByIdAsc(any())).thenReturn(List.of());
        when(plazoRepository.findByEtapa_Flujo_IdAndEsCaducidadTrueOrderByIdAsc(any()))
                .thenReturn(List.of());
        when(agendaRepository.findByCaso_IdAndIdPlazoEtapa(any(), any()))
                .thenReturn(List.of());
        when(vinculoCasoRepository.findPrincipalesDelCaso(any(), any(), any()))
                .thenReturn(List.of());
        servicio = new FlujoCasoServiceImpl(
                flujoRepository, etapaRepository, transicionRepository,
                checklistEtapaRepository, plazoRepository, casoFlujoRepository,
                casoChecklistRepository, casoRepository, personaRepository,
                abogadoRepository, agendaRepository, tipoAgendaRepository,
                vinculoCasoRepository,
                mock(HistorialCambio_Repository.class),
                mock(com.example.lexcloud.repositorios.SubtipoCaso_Repository.class),
                contexto, mock(GuardaPermisosVinculo.class),
                mock(AuditoriaSeguridadService.class),
                mock(com.example.lexcloud.repositorios.PlazoFlujoDescartado_Repository.class),
                mock(com.example.lexcloud.service.NotificacionService.class));
        when(contexto.idPersonaAutenticada()).thenReturn(7);
        when(personaRepository.findById(7)).thenReturn(Optional.of(persona(7)));
    }

    // ------------------------------------------------------------------
    // Resolución: laboral versionado, subtipo vs general, firma vs global
    // ------------------------------------------------------------------

    @Test
    void laboralVersionadoPorFechaDeInicio() {
        FlujoRama anterior = flujo(1, "laboral-anterior", null, null, null,
                LocalDate.of(2026, 4, 5));
        FlujoRama nuevo = flujo(2, "laboral-2452", null, null,
                LocalDate.of(2026, 4, 6), null);
        // La JPQL filtra por vigencia: antes del 6-abr-2026 solo el
        // anterior es candidato; desde ese día, solo el nuevo.
        when(flujoRepository.findCandidatos(3, 30, 10, LocalDate.of(2026, 4, 5)))
                .thenReturn(List.of(anterior));
        when(flujoRepository.findCandidatos(3, 30, 10, LocalDate.of(2026, 4, 6)))
                .thenReturn(List.of(nuevo));

        assertEquals("laboral-anterior", servicio.resolverFlujo(
                3, 30, 10, LocalDate.of(2026, 4, 5)).orElseThrow().getClave());
        assertEquals("laboral-2452", servicio.resolverFlujo(
                3, 30, 10, LocalDate.of(2026, 4, 6)).orElseThrow().getClave());
    }

    @Test
    void subtipoExactoGanaAlGeneralYFirmaAlGlobal() {
        Subtipo_Caso abreviado = subtipo(31, "Penal Abreviado", tipo(2, "Penal"));
        FlujoRama general = flujo(1, "penal-ordinario", null, null, null, null);
        FlujoRama exacto = flujo(2, "penal-abreviado", abreviado, null, null, null);
        when(flujoRepository.findCandidatos(eq(2), eq(31), eq(10), any()))
                .thenReturn(List.of(general, exacto));
        assertEquals("penal-abreviado", servicio.resolverFlujo(
                2, 31, 10, LocalDate.of(2026, 12, 11)).orElseThrow().getClave());

        // Lesiones Personales (sin flujo propio) cae al general penal.
        when(flujoRepository.findCandidatos(eq(2), eq(32), eq(10), any()))
                .thenReturn(List.of(general));
        assertEquals("penal-ordinario", servicio.resolverFlujo(
                2, 32, 10, LocalDate.of(2026, 12, 11)).orElseThrow().getClave());

        Firma firma = new Firma();
        firma.setId(10);
        FlujoRama copiaFirma = flujo(3, "penal-ordinario-firma10", null, firma, null, null);
        when(flujoRepository.findCandidatos(eq(2), eq(32), eq(10), any()))
                .thenReturn(List.of(general, copiaFirma));
        assertEquals("penal-ordinario-firma10", servicio.resolverFlujo(
                2, 32, 10, LocalDate.of(2026, 12, 11)).orElseThrow().getClave());
    }

    // ------------------------------------------------------------------
    // Grafo: transición inválida y checklist incompleto que no bloquea
    // ------------------------------------------------------------------

    @Test
    void transicionInvalidaSeRechaza() {
        Caso caso = caso(100);
        FlujoRama flujo = flujo(1, "civil-verbal", null, null, null, null);
        EtapaFlujo demanda = etapa(11, flujo, "demanda", 2);
        EtapaFlujo sentencia = etapa(14, flujo, "sentencia", 7);
        prepararCasoConFlujo(caso, flujo, demanda);
        when(etapaRepository.findById(14)).thenReturn(Optional.of(sentencia));
        when(transicionRepository.findByEtapaOrigen_Id(11)).thenReturn(List.of());

        assertThrows(IllegalArgumentException.class, () ->
                servicio.cambiarEtapa(100, new CambiarEtapaRequestDTO(14)));
        verify(casoFlujoRepository, never()).save(any(CasoFlujo.class));
    }

    @Test
    void retrocesoPermitidoYSalidaSoloPorTransicion() {
        Caso caso = caso(100);
        FlujoRama flujo = flujo(1, "penal-ordinario", null, null, null, null);
        EtapaFlujo juicio = etapa(16, flujo, "juicio", 6);
        EtapaFlujo acusacion = etapa(14, flujo, "acusacion", 4);
        EtapaFlujo oportunidad = etapa(21, flujo, "oportunidad", 11);
        oportunidad.setEsSalidaAnticipada(true);
        prepararCasoConFlujo(caso, flujo, juicio);
        when(transicionRepository.findByEtapaOrigen_Id(16)).thenReturn(List.of());
        when(etapaRepository.findByFlujo_IdOrderByOrdenAsc(1))
                .thenReturn(List.of(acusacion, juicio, oportunidad));
        when(checklistEtapaRepository.findByEtapa_IdOrderByOrdenAsc(any()))
                .thenReturn(List.of());
        when(plazoRepository.findByEtapa_IdOrderByIdAsc(any())).thenReturn(List.of());

        // Retroceso a una etapa anterior del trámite: permitido.
        when(etapaRepository.findById(14)).thenReturn(Optional.of(acusacion));
        FlujoCasoResponseDTO dto = servicio.cambiarEtapa(100, new CambiarEtapaRequestDTO(14));
        assertEquals("acusacion", dto.etapaActual().clave());

        // A una salida anticipada sin transición desde la actual: no.
        CasoFlujo cf = casoFlujoRepository.findByCaso_Id(100).orElseThrow();
        cf.setEtapaActual(juicio);
        when(etapaRepository.findById(21)).thenReturn(Optional.of(oportunidad));
        assertThrows(IllegalArgumentException.class, () ->
                servicio.cambiarEtapa(100, new CambiarEtapaRequestDTO(21)));
    }

    @Test
    void checklistIncompletoAvisaPeroNoBloquea() {
        Caso caso = caso(100);
        FlujoRama flujo = flujo(1, "civil-verbal", null, null, null, null);
        EtapaFlujo demanda = etapa(12, flujo, "demanda", 2);
        EtapaFlujo admision = etapa(13, flujo, "admision-traslado", 3);
        prepararCasoConFlujo(caso, flujo, demanda);
        when(etapaRepository.findById(13)).thenReturn(Optional.of(admision));
        TransicionEtapa transicion = new TransicionEtapa();
        transicion.setEtapaOrigen(demanda);
        transicion.setEtapaDestino(admision);
        transicion.setTipo(TipoTransicion.SIGUIENTE);
        when(transicionRepository.findByEtapaOrigen_Id(12)).thenReturn(List.of(transicion));
        when(transicionRepository.findByEtapaOrigen_Id(13)).thenReturn(List.of());
        ChecklistEtapa item = new ChecklistEtapa();
        item.setId(50);
        item.setEtapa(demanda);
        item.setTexto("Demanda con anexos");
        item.setTipo(TipoChecklistItem.DOCUMENTO);
        item.setSugerido(true);
        item.setOrden(1);
        when(checklistEtapaRepository.findByEtapa_IdOrderByOrdenAsc(12))
                .thenReturn(List.of(item));
        when(checklistEtapaRepository.findByEtapa_IdOrderByOrdenAsc(13))
                .thenReturn(List.of());
        when(casoChecklistRepository.findByCaso_IdAndItem_IdIn(eq(100), any()))
                .thenReturn(List.of());
        when(plazoRepository.findByEtapa_IdOrderByIdAsc(any())).thenReturn(List.of());
        when(etapaRepository.findByFlujo_IdOrderByOrdenAsc(1))
                .thenReturn(List.of(demanda, admision));

        FlujoCasoResponseDTO dto = servicio.cambiarEtapa(100, new CambiarEtapaRequestDTO(13));

        assertEquals("admision-traslado", dto.etapaActual().clave());
        assertTrue(dto.checklistIncompleto());
    }

    // ------------------------------------------------------------------
    // Creación: primera etapa + caducidad automática
    // ------------------------------------------------------------------

    @Test
    void alCrearAgendaCaducidadDesdeNotificacion() {
        Tipo_Caso administrativo = tipo(6, "Administrativo");
        Subtipo_Caso nulidad = subtipo(60, "Nulidad y Restablecimiento", administrativo);
        Caso caso = caso(200);
        caso.setSubtipo_Caso(nulidad);
        caso.setFecha_Inicio(LocalDate.of(2026, 12, 11));
        caso.setFechaNotificacion(LocalDate.of(2026, 10, 15));

        FlujoRama flujo = flujo(9, "admin-nulidad-restablecimiento", nulidad, null, null, null);
        EtapaFlujo via = etapa(91, flujo, "via-administrativa", 1);
        when(flujoRepository.findCandidatos(6, 60, 10, LocalDate.of(2026, 12, 11)))
                .thenReturn(List.of(flujo));
        when(etapaRepository.findFirstByFlujo_IdOrderByOrdenAsc(9))
                .thenReturn(Optional.of(via));

        PlazoEtapa caducidad = new PlazoEtapa();
        caducidad.setId(900);
        caducidad.setEtapa(via);
        caducidad.setNombre("Caducidad nulidad y restablecimiento");
        caducidad.setCantidad(4);
        caducidad.setTipoTermino(TipoTermino.MESES);
        caducidad.setEvento(EventoPlazo.NOTIFICACION);
        caducidad.setEsCaducidad(true);
        when(plazoRepository.findByEtapa_Flujo_IdAndEsCaducidadTrueOrderByIdAsc(9))
                .thenReturn(List.of(caducidad));

        Abogado abogado = new Abogado();
        abogado.setId(70);
        abogado.setPersona(persona(7));
        abogado.setFirma(caso.getFirma());
        when(abogadoRepository.findByPersonaIdActivo(7)).thenReturn(Optional.of(abogado));
        Tipo_Agenda vencimiento = new Tipo_Agenda();
        vencimiento.setId(5);
        vencimiento.setNombre("Vencimiento");
        when(tipoAgendaRepository.findByNombre("Vencimiento"))
                .thenReturn(Optional.of(vencimiento));
        when(agendaRepository.save(any(Agenda.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        servicio.asignarFlujoAlCrearCaso(caso, 7);

        ArgumentCaptor<CasoFlujo> captorFlujo = ArgumentCaptor.forClass(CasoFlujo.class);
        verify(casoFlujoRepository).save(captorFlujo.capture());
        assertEquals("via-administrativa",
                captorFlujo.getValue().getEtapaActual().getClave());
        ArgumentCaptor<Agenda> captorAgenda = ArgumentCaptor.forClass(Agenda.class);
        verify(agendaRepository).save(captorAgenda.capture());
        // 4 meses desde 2026-10-15 → 2027-02-15 17:00 (CPACA art. 164).
        assertEquals(LocalDateTime.of(2027, 2, 15, 17, 0),
                captorAgenda.getValue().getFechaExp());
        assertEquals(70, captorAgenda.getValue().getAbogado().getId());
    }

    @Test
    void alCrearSinFlujoAplicableNoRompe() {
        Caso caso = caso(201);
        caso.setSubtipo_Caso(subtipo(99, "Otro", tipo(99, "Otro")));
        caso.setFecha_Inicio(LocalDate.of(2026, 12, 11));
        when(flujoRepository.findCandidatos(any(), any(), any(), any()))
                .thenReturn(List.of());

        servicio.asignarFlujoAlCrearCaso(caso, 7);

        verify(casoFlujoRepository, never()).save(any(CasoFlujo.class));
        verify(agendaRepository, never()).save(any(Agenda.class));
    }

    // ------------------------------------------------------------------
    // Utilidades
    // ------------------------------------------------------------------

    private void prepararCasoConFlujo(Caso caso, FlujoRama flujo, EtapaFlujo etapaActual) {
        CasoFlujo casoFlujo = new CasoFlujo();
        casoFlujo.setId(1);
        casoFlujo.setCaso(caso);
        casoFlujo.setFlujo(flujo);
        casoFlujo.setEtapaActual(etapaActual);
        casoFlujo.setEntroEn(OffsetDateTime.now());
        when(casoRepository.findById(caso.getId())).thenReturn(Optional.of(caso));
        when(casoFlujoRepository.findByCaso_Id(caso.getId()))
                .thenReturn(Optional.of(casoFlujo));
    }

    private Caso caso(int id) {
        Firma firma = new Firma();
        firma.setId(10);
        Caso caso = new Caso();
        caso.setId(id);
        caso.setTitulo("Caso " + id);
        caso.setActivo(true);
        caso.setFirma(firma);
        caso.setFecha_Inicio(LocalDate.of(2026, 12, 11));
        return caso;
    }

    private Persona persona(int id) {
        Persona persona = new Persona();
        persona.setId(id);
        persona.setNombre("Ana");
        persona.setApellido("Abogada");
        return persona;
    }

    private Tipo_Caso tipo(int id, String nombre) {
        Tipo_Caso tipo = new Tipo_Caso();
        tipo.setId(id);
        tipo.setNombre(nombre);
        return tipo;
    }

    private Subtipo_Caso subtipo(int id, String nombre, Tipo_Caso tipo) {
        Subtipo_Caso subtipo = new Subtipo_Caso();
        subtipo.setId(id);
        subtipo.setNombre(nombre);
        subtipo.setTipoCaso(tipo);
        return subtipo;
    }

    private FlujoRama flujo(int id, String clave, Subtipo_Caso subtipo, Firma firma,
                            LocalDate desde, LocalDate hasta) {
        FlujoRama flujo = new FlujoRama();
        flujo.setId(id);
        flujo.setClave(clave);
        flujo.setNombre(clave);
        flujo.setSubtipoCaso(subtipo);
        flujo.setFirma(firma);
        flujo.setVigenciaDesde(desde);
        flujo.setVigenciaHasta(hasta);
        flujo.setActivo(true);
        return flujo;
    }

    private EtapaFlujo etapa(int id, FlujoRama flujo, String clave, int orden) {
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
}
