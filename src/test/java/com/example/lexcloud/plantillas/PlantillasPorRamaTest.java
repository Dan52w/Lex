package com.example.lexcloud.plantillas;

import com.example.lexcloud.dto.request.PlantillaRequestDTO;
import com.example.lexcloud.dto.response.PlantillaResponseDTO;
import com.example.lexcloud.entidades.Caso;
import com.example.lexcloud.entidades.PlantillaDocumento;
import com.example.lexcloud.entidades.Subtipo_Caso;
import com.example.lexcloud.entidades.Tipo_Caso;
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
import com.example.lexcloud.service.NotificacionService;
import com.example.lexcloud.service.impl.PlantillaServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Plantillas etiquetadas por rama (fase 3, V19): filtro ?idTipoCaso=,
 * recomendadas primero al listar para generar desde un caso y etiqueta
 * inexistente = 400 al crear.
 */
class PlantillasPorRamaTest {

    private PlantillaDocumento_Repository plantillaRepository;
    private Caso_Repository casoRepository;
    private TipoCaso_Repository tipoCasoRepository;
    private ContextoSeguridad contexto;
    private PlantillaServiceImpl servicio;

    @BeforeEach
    void preparar() {
        plantillaRepository = mock(PlantillaDocumento_Repository.class);
        casoRepository = mock(Caso_Repository.class);
        tipoCasoRepository = mock(TipoCaso_Repository.class);
        contexto = mock(ContextoSeguridad.class);
        servicio = new PlantillaServiceImpl(plantillaRepository, casoRepository,
                mock(Firma_Repository.class), mock(Persona_Repository.class),
                mock(Abogado_Repository.class), mock(VinculoCaso_Repository.class),
                mock(TipoDocumento_Repository.class), mock(DocumentoService.class),
                mock(FileStorageService.class), mock(NotificacionService.class),
                mock(AuditoriaSeguridadService.class), contexto,
                tipoCasoRepository, mock(CasoCampoExtra_Repository.class));
        when(contexto.idPersonaAutenticada()).thenReturn(7);
        when(contexto.idFirmaAutenticada()).thenReturn(Optional.of(10));
        when(contexto.esAdmin()).thenReturn(true);
        when(contexto.idFirmaAutenticadaRequerida()).thenReturn(10);
        Tipo_Caso administrativo = new Tipo_Caso();
        administrativo.setId(6);
        administrativo.setNombre("Administrativo");
        when(tipoCasoRepository.findById(6)).thenReturn(Optional.of(administrativo));
    }

    @Test
    void listarParaCasoPoneRecomendadasPrimero() {
        PlantillaDocumento poder = plantilla(1, "Poder especial", null);
        PlantillaDocumento peticion = plantilla(2, "Derecho de petición", 6);
        when(plantillaRepository.findVisiblesParaFirmaYPersona(10, 7))
                .thenReturn(List.of(poder, peticion));
        Caso caso = casoAdministrativo();
        when(casoRepository.findById(100)).thenReturn(Optional.of(caso));

        List<PlantillaResponseDTO> resultado = servicio.listar(null, 100);

        assertEquals("Derecho de petición", resultado.get(0).nombre());
        assertTrue(resultado.get(0).recomendada());
        assertEquals("Administrativo", resultado.get(0).nombreRama());
        assertEquals(false, resultado.get(1).recomendada());
    }

    @Test
    void filtroPorRamaSoloEtiquetadas() {
        when(plantillaRepository.findVisiblesParaFirmaYPersona(10, 7))
                .thenReturn(List.of(plantilla(1, "Poder especial", null),
                        plantilla(2, "Derecho de petición", 6)));

        List<PlantillaResponseDTO> resultado = servicio.listar(6, null);

        assertEquals(1, resultado.size());
        assertEquals(6, resultado.get(0).idTipoCaso());
    }

    @Test
    void crearConRamaInexistenteEs400() {
        when(tipoCasoRepository.findById(999)).thenReturn(Optional.empty());
        when(plantillaRepository.contarDuplicadas(any(), any(), any(), any()))
                .thenReturn(0L);
        PlantillaRequestDTO request = new PlantillaRequestDTO(
                "Mi plantilla", null, "Contenido", null, true, "FIRMA",
                null, null, 999);
        assertThrows(IllegalArgumentException.class, () -> servicio.crear(request));
    }

    private PlantillaDocumento plantilla(int id, String nombre, Integer idTipoCaso) {
        PlantillaDocumento plantilla = new PlantillaDocumento();
        plantilla.setId(id);
        plantilla.setNombre(nombre);
        plantilla.setContenido("Contenido");
        plantilla.setActivo(true);
        plantilla.setIdTipoCaso(idTipoCaso);
        return plantilla;
    }

    private Caso casoAdministrativo() {
        Tipo_Caso administrativo = new Tipo_Caso();
        administrativo.setId(6);
        administrativo.setNombre("Administrativo");
        Subtipo_Caso subtipo = new Subtipo_Caso();
        subtipo.setId(60);
        subtipo.setNombre("Nulidad y Restablecimiento");
        subtipo.setTipoCaso(administrativo);
        Caso caso = new Caso();
        caso.setId(100);
        caso.setSubtipo_Caso(subtipo);
        return caso;
    }
}
