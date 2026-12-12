package com.example.lexcloud.flujos;

import com.example.lexcloud.dto.request.ConfiguracionFlujosRequestDTO;
import com.example.lexcloud.dto.request.DuplicarFlujoRequestDTO;
import com.example.lexcloud.dto.request.EditarFlujoRequestDTO;
import com.example.lexcloud.dto.response.FlujoDetalleResponseDTO;
import com.example.lexcloud.entidades.ChecklistEtapa;
import com.example.lexcloud.entidades.EtapaFlujo;
import com.example.lexcloud.entidades.EventoPlazo;
import com.example.lexcloud.entidades.Firma;
import com.example.lexcloud.entidades.FlujoRama;
import com.example.lexcloud.entidades.PlazoEtapa;
import com.example.lexcloud.entidades.TipoChecklistItem;
import com.example.lexcloud.entidades.TipoTermino;
import com.example.lexcloud.entidades.TipoTransicion;
import com.example.lexcloud.entidades.Tipo_Caso;
import com.example.lexcloud.entidades.TransicionEtapa;
import com.example.lexcloud.repositorios.CasoFlujo_Repository;
import com.example.lexcloud.repositorios.ChecklistEtapa_Repository;
import com.example.lexcloud.repositorios.EtapaFlujo_Repository;
import com.example.lexcloud.repositorios.Firma_Repository;
import com.example.lexcloud.repositorios.FlujoRama_Repository;
import com.example.lexcloud.repositorios.PlazoEtapa_Repository;
import com.example.lexcloud.repositorios.TransicionEtapa_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import com.example.lexcloud.service.AuditoriaSeguridadService;
import com.example.lexcloud.service.impl.FlujoEditorServiceImpl;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Editor de flujo de la firma (fase 3) e interruptor de plazos
 * automáticos (fase 2): solo admin, global no editable (403), copia de
 * otra firma 404, duplicar copia profunda sin duplicar copias activas,
 * editar con validaciones de grafo.
 */
class FlujoEditorServiceImplTest {

    private FlujoRama_Repository flujoRepository;
    private EtapaFlujo_Repository etapaRepository;
    private TransicionEtapa_Repository transicionRepository;
    private ChecklistEtapa_Repository checklistRepository;
    private PlazoEtapa_Repository plazoRepository;
    private CasoFlujo_Repository casoFlujoRepository;
    private Firma_Repository firmaRepository;
    private ContextoSeguridad contexto;
    private FlujoEditorServiceImpl servicio;

    private Firma miFirma;
    private FlujoRama global;
    private EtapaFlujo inicio;
    private EtapaFlujo cierre;

    @BeforeEach
    void preparar() {
        flujoRepository = mock(FlujoRama_Repository.class);
        etapaRepository = mock(EtapaFlujo_Repository.class);
        transicionRepository = mock(TransicionEtapa_Repository.class);
        checklistRepository = mock(ChecklistEtapa_Repository.class);
        plazoRepository = mock(PlazoEtapa_Repository.class);
        casoFlujoRepository = mock(CasoFlujo_Repository.class);
        firmaRepository = mock(Firma_Repository.class);
        contexto = mock(ContextoSeguridad.class);
        servicio = new FlujoEditorServiceImpl(flujoRepository, etapaRepository,
                transicionRepository, checklistRepository, plazoRepository,
                casoFlujoRepository, firmaRepository, contexto,
                mock(AuditoriaSeguridadService.class));

        when(contexto.esAdmin()).thenReturn(true);
        when(contexto.esSuperAdmin()).thenReturn(false);
        when(contexto.idFirmaAutenticada()).thenReturn(Optional.of(10));
        when(contexto.idFirmaAutenticadaRequerida()).thenReturn(10);

        miFirma = new Firma();
        miFirma.setId(10);
        miFirma.setNombre("Mi firma");
        miFirma.setCrearPlazosAutomaticos(true);
        when(firmaRepository.findById(10)).thenReturn(Optional.of(miFirma));

        Tipo_Caso civil = new Tipo_Caso();
        civil.setId(1);
        civil.setNombre("Civil");
        global = new FlujoRama();
        global.setId(1);
        global.setClave("civil-verbal");
        global.setNombre("Civil — Verbal");
        global.setTipoCaso(civil);
        global.setActivo(true);
        inicio = etapa(11, global, "demanda", 1, false);
        cierre = etapa(12, global, "sentencia", 2, true);
        when(flujoRepository.findById(1)).thenReturn(Optional.of(global));
        when(etapaRepository.findByFlujo_IdOrderByOrdenAsc(1))
                .thenReturn(List.of(inicio, cierre));
        when(checklistRepository.findByEtapa_IdOrderByOrdenAsc(any()))
                .thenReturn(List.of());
        when(plazoRepository.findByEtapa_IdOrderByIdAsc(any())).thenReturn(List.of());
        when(transicionRepository.findByEtapaOrigen_Flujo_Id(1)).thenReturn(List.of());
        when(flujoRepository.save(any(FlujoRama.class)))
                .thenAnswer(inv -> {
                    FlujoRama f = inv.getArgument(0);
                    if (f.getId() == null) {
                        f.setId(50);
                    }
                    return f;
                });
        when(etapaRepository.save(any(EtapaFlujo.class)))
                .thenAnswer(inv -> {
                    EtapaFlujo e = inv.getArgument(0);
                    if (e.getId() == null) {
                        e.setId(60 + e.getOrden());
                    }
                    return e;
                });
    }

    @Test
    void abogadoNoPuedeUsarElEditor() {
        when(contexto.esAdmin()).thenReturn(false);
        assertThrows(SecurityException.class, () -> servicio.listarFlujos(null));
        assertThrows(SecurityException.class,
                () -> servicio.obtenerConfiguracion(null));
    }

    @Test
    void configuracionSeApagaYEnciende() {
        var dto = servicio.actualizarConfiguracion(
                new ConfiguracionFlujosRequestDTO(false, null));
        assertEquals(false, dto.crearPlazosAutomaticos());
        assertEquals(false, miFirma.getCrearPlazosAutomaticos());
    }

    @Test
    void duplicarGlobalCopiaProfundaALaFirma() {
        ChecklistEtapa item = new ChecklistEtapa();
        item.setId(70);
        item.setEtapa(inicio);
        item.setTexto("Demanda con anexos");
        item.setTipo(TipoChecklistItem.DOCUMENTO);
        item.setSugerido(true);
        item.setOrden(1);
        when(checklistRepository.findByEtapa_IdOrderByOrdenAsc(11))
                .thenReturn(List.of(item));
        PlazoEtapa plazo = new PlazoEtapa();
        plazo.setId(80);
        plazo.setEtapa(inicio);
        plazo.setNombre("Traslado");
        plazo.setCantidad(20);
        plazo.setTipoTermino(TipoTermino.HABIL);
        plazo.setEvento(EventoPlazo.ENTRADA_ETAPA);
        plazo.setEsCaducidad(false);
        when(plazoRepository.findByEtapa_IdOrderByIdAsc(11)).thenReturn(List.of(plazo));
        TransicionEtapa transicion = new TransicionEtapa();
        transicion.setEtapaOrigen(inicio);
        transicion.setEtapaDestino(cierre);
        transicion.setTipo(TipoTransicion.SIGUIENTE);
        when(transicionRepository.findByEtapaOrigen_Flujo_Id(1))
                .thenReturn(List.of(transicion));
        // Detalle de la copia (id 50): etapas nuevas 61/62.
        when(etapaRepository.findByFlujo_IdOrderByOrdenAsc(50))
                .thenReturn(List.of());
        when(transicionRepository.findByEtapaOrigen_Flujo_Id(50))
                .thenReturn(List.of());

        FlujoDetalleResponseDTO dto = servicio.duplicarFlujo(1, null);

        assertEquals("FIRMA", dto.alcance());
        assertEquals(10, dto.idFirma());
        assertEquals("civil-verbal-f10", dto.clave());
        verify(checklistRepository).save(any(ChecklistEtapa.class));
        verify(plazoRepository).save(any(PlazoEtapa.class));
        verify(transicionRepository).save(any(TransicionEtapa.class));
    }

    @Test
    void duplicarConCopiaActivaExistenteEs409() {
        when(flujoRepository.existeCopiaActiva(10, 1, null, null, null))
                .thenReturn(true);
        assertThrows(IllegalStateException.class,
                () -> servicio.duplicarFlujo(1, new DuplicarFlujoRequestDTO(null, null)));
    }

    @Test
    void globalNoSeEditaNiDesactiva() {
        EditarFlujoRequestDTO request = new EditarFlujoRequestDTO(
                "Otro nombre", null, null, null, null,
                List.of(new EditarFlujoRequestDTO.EtapaDTO(
                        null, null, "Inicio", 1, false, false, null, null, null),
                        new EditarFlujoRequestDTO.EtapaDTO(
                                null, null, "Cierre", 2, true, false, null, null, null)),
                null);
        assertThrows(SecurityException.class, () -> servicio.editarFlujo(1, request));
        assertThrows(SecurityException.class, () -> servicio.desactivarFlujo(1));
    }

    @Test
    void copiaDeOtraFirmaEs404() {
        Firma otra = new Firma();
        otra.setId(99);
        FlujoRama ajeno = new FlujoRama();
        ajeno.setId(2);
        ajeno.setClave("civil-verbal-f99");
        ajeno.setNombre("Copia ajena");
        ajeno.setTipoCaso(global.getTipoCaso());
        ajeno.setFirma(otra);
        ajeno.setActivo(true);
        when(flujoRepository.findById(2)).thenReturn(Optional.of(ajeno));

        assertThrows(EntityNotFoundException.class, () -> servicio.obtenerFlujo(2));
        assertThrows(EntityNotFoundException.class, () -> servicio.desactivarFlujo(2));
    }

    @Test
    void editarCopiaValidaGrafoYReemplaza() {
        FlujoRama copia = copiaPropia();
        EtapaFlujo etapaA = etapa(21, copia, "demanda", 1, false);
        EtapaFlujo etapaB = etapa(22, copia, "sentencia", 2, true);
        when(etapaRepository.findByFlujo_IdOrderByOrdenAsc(50))
                .thenReturn(List.of(etapaA, etapaB));
        when(transicionRepository.findByEtapaOrigen_Flujo_Id(50))
                .thenReturn(List.of());

        EditarFlujoRequestDTO request = new EditarFlujoRequestDTO(
                "Civil de la firma", null, null, null, null,
                List.of(
                        new EditarFlujoRequestDTO.EtapaDTO(21, null, "Demanda ajustada",
                                1, false, false, null,
                                List.of(new EditarFlujoRequestDTO.ChecklistDTO(
                                        null, "Poder", "DOCUMENTO", true, 1)),
                                List.of(new EditarFlujoRequestDTO.PlazoDTO(
                                        null, "Traslado", 20, "HABIL",
                                        "ENTRADA_ETAPA", false, null))),
                        new EditarFlujoRequestDTO.EtapaDTO(22, null, "Sentencia",
                                2, true, false, null, null, null),
                        new EditarFlujoRequestDTO.EtapaDTO(null, null, "Conciliación previa",
                                0 + 3, true, true, null, null, null)),
                List.of(
                        new EditarFlujoRequestDTO.TransicionDTO(
                                "demanda", "sentencia", "SIGUIENTE"),
                        new EditarFlujoRequestDTO.TransicionDTO(
                                "demanda", "conciliacion-previa", "SIGUIENTE")));

        FlujoDetalleResponseDTO dto = servicio.editarFlujo(50, request);

        assertEquals("Civil de la firma", dto.nombre());
        verify(transicionRepository, org.mockito.Mockito.times(2))
                .save(any(TransicionEtapa.class));
        verify(checklistRepository).save(any(ChecklistEtapa.class));
        verify(plazoRepository).save(any(PlazoEtapa.class));
    }

    @Test
    void editarSinTerminalOTransicionIncoherenteEs400() {
        copiaPropia();
        EtapaFlujo etapaA = etapa(21, copiaPropiaRef, "demanda", 1, false);
        when(etapaRepository.findByFlujo_IdOrderByOrdenAsc(50))
                .thenReturn(List.of(etapaA));

        EditarFlujoRequestDTO sinTerminal = new EditarFlujoRequestDTO(
                "X", null, null, null, null,
                List.of(new EditarFlujoRequestDTO.EtapaDTO(
                        21, null, "Demanda", 1, false, false, null, null, null)),
                List.of());
        assertThrows(IllegalArgumentException.class,
                () -> servicio.editarFlujo(50, sinTerminal));

        EditarFlujoRequestDTO incoherente = new EditarFlujoRequestDTO(
                "X", null, null, null, null,
                List.of(new EditarFlujoRequestDTO.EtapaDTO(
                                21, null, "Demanda", 1, false, false, null, null, null),
                        new EditarFlujoRequestDTO.EtapaDTO(
                                null, null, "Cierre", 2, true, false, null, null, null)),
                List.of(new EditarFlujoRequestDTO.TransicionDTO(
                        "demanda", "no-existe", "SIGUIENTE")));
        assertThrows(IllegalArgumentException.class,
                () -> servicio.editarFlujo(50, incoherente));
        verify(flujoRepository, never()).save(any(FlujoRama.class));
    }

    @Test
    void desactivarCopiaPropia() {
        FlujoRama copia = copiaPropia();
        servicio.desactivarFlujo(50);
        assertEquals(false, copia.getActivo());
        assertTrue(true);
    }

    private FlujoRama copiaPropiaRef;

    private FlujoRama copiaPropia() {
        FlujoRama copia = new FlujoRama();
        copia.setId(50);
        copia.setClave("civil-verbal-f10");
        copia.setNombre("Civil — Verbal");
        copia.setTipoCaso(global.getTipoCaso());
        copia.setFirma(miFirma);
        copia.setActivo(true);
        copiaPropiaRef = copia;
        when(flujoRepository.findById(50)).thenReturn(Optional.of(copia));
        return copia;
    }

    private EtapaFlujo etapa(int id, FlujoRama flujo, String clave, int orden,
                             boolean terminal) {
        EtapaFlujo etapa = new EtapaFlujo();
        etapa.setId(id);
        etapa.setFlujo(flujo);
        etapa.setClave(clave);
        etapa.setNombre(clave);
        etapa.setOrden(orden);
        etapa.setEsTerminal(terminal);
        etapa.setEsSalidaAnticipada(false);
        return etapa;
    }
}
