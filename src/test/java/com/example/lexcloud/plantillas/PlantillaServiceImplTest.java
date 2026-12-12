package com.example.lexcloud.plantillas;

import com.example.lexcloud.dto.request.PlantillaRequestDTO;
import com.example.lexcloud.dto.response.PlantillaResponseDTO;
import com.example.lexcloud.entidades.PlantillaDocumento;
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
import com.example.lexcloud.service.NotificacionService;
import com.example.lexcloud.service.impl.PlantillaServiceImpl;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Alcance personal y tipografía de plantillas (V14, 11-dic-2026):
 * la personal de otro no se ve ni se edita (404 neutro), el abogado
 * solo crea personales (FIRMA/GLOBAL = 403), el admin elige firma o
 * personal, y la fuente/tamaño fuera de lista/rango es 400.
 *
 * <p>Unitarios con Mockito, sin Spring ni base de datos. Se ejecutan
 * en el PC de Daniel con:
 * {@code .\gradlew.bat test --tests "com.example.lexcloud.plantillas.PlantillaServiceImplTest"}</p>
 */
class PlantillaServiceImplTest {

    private static final int YO = 7;
    private static final int OTRO = 8;
    private static final int MI_FIRMA = 10;

    private PlantillaDocumento_Repository plantillaRepository;
    private ContextoSeguridad contexto;
    private PlantillaServiceImpl servicio;

    @BeforeEach
    void preparar() {
        plantillaRepository = mock(PlantillaDocumento_Repository.class);
        contexto = mock(ContextoSeguridad.class);
        servicio = new PlantillaServiceImpl(
                plantillaRepository,
                mock(Caso_Repository.class),
                mock(Firma_Repository.class),
                mock(Persona_Repository.class),
                mock(Abogado_Repository.class),
                mock(VinculoCaso_Repository.class),
                mock(TipoDocumento_Repository.class),
                mock(DocumentoService.class),
                mock(FileStorageService.class),
                mock(NotificacionService.class),
                mock(AuditoriaSeguridadService.class),
                contexto,
                mock(com.example.lexcloud.repositorios.TipoCaso_Repository.class),
                mock(com.example.lexcloud.repositorios.CasoCampoExtra_Repository.class));
        when(contexto.idPersonaAutenticada()).thenReturn(YO);
        when(contexto.idFirmaAutenticada()).thenReturn(Optional.of(MI_FIRMA));
        when(contexto.idFirmaAutenticadaRequerida()).thenReturn(MI_FIRMA);
        when(plantillaRepository.contarDuplicadas(any(), any(), any(), any()))
                .thenReturn(0L);
        when(plantillaRepository.save(any(PlantillaDocumento.class)))
                .thenAnswer(inv -> {
                    PlantillaDocumento p = inv.getArgument(0);
                    if (p.getId() == null) {
                        p.setId(99);
                    }
                    return p;
                });
    }

    private void comoAbogado() {
        when(contexto.esAdmin()).thenReturn(false);
        when(contexto.esSuperAdmin()).thenReturn(false);
    }

    private void comoAdmin() {
        when(contexto.esAdmin()).thenReturn(true);
        when(contexto.esSuperAdmin()).thenReturn(false);
    }

    private static PlantillaRequestDTO pedido(String alcance, String fuente, Integer tamano) {
        return new PlantillaRequestDTO("Mi poder", null, "Contenido {{cliente.nombre}}",
                null, true, alcance, fuente, tamano, null);
    }

    private PlantillaDocumento plantillaPersonalDe(int idPersona) {
        PlantillaDocumento p = new PlantillaDocumento();
        p.setId(5);
        p.setNombre("Personal ajena");
        p.setContenido("Texto");
        p.setIdPersona(idPersona);
        p.setActivo(true);
        when(plantillaRepository.findById(5)).thenReturn(Optional.of(p));
        return p;
    }

    @Test
    void personalDeOtroNoSeVeNiSeEdita() {
        comoAbogado();
        plantillaPersonalDe(OTRO);
        assertThrows(EntityNotFoundException.class, () -> servicio.buscarPorId(5));
        assertThrows(EntityNotFoundException.class,
                () -> servicio.actualizar(5, pedido("PERSONAL", null, null)));
        assertThrows(EntityNotFoundException.class, () -> servicio.duplicar(5, null));
    }

    @Test
    void abogadoNoCreaDeFirmaNiGlobal() {
        comoAbogado();
        assertThrows(SecurityException.class,
                () -> servicio.crear(pedido("FIRMA", null, null)));
        assertThrows(SecurityException.class,
                () -> servicio.crear(pedido("GLOBAL", null, null)));
    }

    @Test
    void abogadoCreaPersonalConTipografiaCanonica() {
        comoAbogado();
        PlantillaResponseDTO creada =
                servicio.crear(pedido("PERSONAL", "times new roman", 12));
        assertEquals("PERSONAL", creada.alcance());
        assertEquals(YO, creada.idPersona());
        assertNull(creada.idFirma());
        assertEquals("Times New Roman", creada.fuente());
        assertEquals(12, creada.tamanoFuente());
    }

    @Test
    void abogadoSinAlcanceCreaPersonalPorDefecto() {
        comoAbogado();
        PlantillaResponseDTO creada = servicio.crear(pedido(null, null, null));
        assertEquals("PERSONAL", creada.alcance());
        assertEquals("Calibri", creada.fuente());
        assertEquals(11, creada.tamanoFuente());
    }

    @Test
    void fuenteFueraDeListaYTamanoFueraDeRangoSon400() {
        comoAbogado();
        assertThrows(IllegalArgumentException.class,
                () -> servicio.crear(pedido("PERSONAL", "Comic Sans MS", 11)));
        assertThrows(IllegalArgumentException.class,
                () -> servicio.crear(pedido("PERSONAL", "Arial", 8)));
        assertThrows(IllegalArgumentException.class,
                () -> servicio.crear(pedido("PERSONAL", "Arial", 17)));
    }

    @Test
    void adminEligeFirmaOPersonal() {
        comoAdmin();
        PlantillaResponseDTO deFirma = servicio.crear(pedido("FIRMA", "Garamond", 13));
        assertEquals("FIRMA", deFirma.alcance());
        assertEquals(MI_FIRMA, deFirma.idFirma());
        assertNull(deFirma.idPersona());

        PlantillaResponseDTO personal = servicio.crear(pedido("PERSONAL", null, null));
        assertEquals("PERSONAL", personal.alcance());
        assertEquals(YO, personal.idPersona());
        assertNull(personal.idFirma());
    }

    @Test
    void duplicarGlobalComoAbogadoCaeEnPersonalPropia() {
        comoAbogado();
        PlantillaDocumento global = new PlantillaDocumento();
        global.setId(1);
        global.setNombre("Poder especial");
        global.setContenido("Texto");
        global.setFuente("Georgia");
        global.setTamanoFuente(12);
        global.setActivo(true);
        when(plantillaRepository.findById(1)).thenReturn(Optional.of(global));

        PlantillaResponseDTO copia = servicio.duplicar(1, null);
        assertEquals("Poder especial (copia)", copia.nombre());
        assertEquals("PERSONAL", copia.alcance());
        assertEquals(YO, copia.idPersona());
        assertEquals("Georgia", copia.fuente());
        assertEquals(12, copia.tamanoFuente());
    }

    @Test
    void editarNoMueveElAlcance() {
        comoAbogado();
        plantillaPersonalDe(YO);
        assertThrows(IllegalArgumentException.class,
                () -> servicio.actualizar(5, pedido("FIRMA", null, null)));
        // Sin alcance en el DTO, la edición conserva el personal.
        PlantillaResponseDTO editada =
                servicio.actualizar(5, pedido(null, "Verdana", 10));
        assertEquals("PERSONAL", editada.alcance());
        assertEquals("Verdana", editada.fuente());
        assertEquals(10, editada.tamanoFuente());
    }
}
