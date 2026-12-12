package com.example.lexcloud.asignaciones;

import com.example.lexcloud.dto.mappers.CasoMapper;
import com.example.lexcloud.dto.mappers.DocumentoMapper;
import com.example.lexcloud.dto.request.AplicarCasosApoyoRequestDTO;
import com.example.lexcloud.dto.request.CasoRequestDTO;
import com.example.lexcloud.dto.request.DocumentoRequestDTO;
import com.example.lexcloud.dto.response.AplicarCasosApoyoResponseDTO;
import com.example.lexcloud.entidades.Abogado;
import com.example.lexcloud.entidades.AsignacionApoyo;
import com.example.lexcloud.entidades.Caso;
import com.example.lexcloud.entidades.Documento;
import com.example.lexcloud.entidades.Cliente;
import com.example.lexcloud.entidades.Estado;
import com.example.lexcloud.entidades.EstadoVinculo;
import com.example.lexcloud.entidades.Firma;
import com.example.lexcloud.entidades.Persona;
import com.example.lexcloud.entidades.Rol;
import com.example.lexcloud.entidades.Vinculo;
import com.example.lexcloud.entidades.Vinculo_Caso;
import com.example.lexcloud.repositorios.Abogado_Repository;
import com.example.lexcloud.repositorios.AsignacionApoyo_Repository;
import com.example.lexcloud.repositorios.Caso_Repository;
import com.example.lexcloud.repositorios.Cliente_Repository;
import com.example.lexcloud.repositorios.Documento_Repository;
import com.example.lexcloud.repositorios.Estado_Repository;
import com.example.lexcloud.repositorios.Firma_Repository;
import com.example.lexcloud.repositorios.HistorialCambio_Repository;
import com.example.lexcloud.repositorios.Persona_Repository;
import com.example.lexcloud.repositorios.SubtipoCaso_Repository;
import com.example.lexcloud.repositorios.TipoDocumento_Repository;
import com.example.lexcloud.repositorios.VinculoCaso_Repository;
import com.example.lexcloud.repositorios.Vinculo_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import com.example.lexcloud.service.AuditoriaSeguridadService;
import com.example.lexcloud.service.FileStorageService;
import com.example.lexcloud.service.GeneradorRadicados;
import com.example.lexcloud.service.HistorialCambioService;
import com.example.lexcloud.service.NotificacionService;
import com.example.lexcloud.service.impl.AsignacionApoyoServiceImpl;
import com.example.lexcloud.service.impl.CasoServiceImpl;
import com.example.lexcloud.service.impl.DocumentoServiceImpl;
import com.example.lexcloud.service.impl.GuardaPermisosVinculo;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pieza A del lote V15 (11-dic-2026): la SECRETARIA no crea casos,
 * aplicar-casos con alcance ACTIVOS excluye los estados terminales y es
 * idempotente, y sin {@code puede_documentos} no se sube un documento.
 *
 * <p>Unitarios con Mockito, sin Spring ni base de datos. Se ejecutan en
 * el PC de Daniel con:
 * {@code .\gradlew.bat test --tests "com.example.lexcloud.asignaciones.AsignacionApoyoServiceImplTest"}</p>
 */
class AsignacionApoyoServiceImplTest {

    private static Persona persona(int id, String nombre, String rol) {
        Persona persona = new Persona();
        persona.setId(id);
        persona.setNombre(nombre);
        persona.setApellido("Prueba");
        persona.setActivo(true);
        Rol r = new Rol();
        r.setNombre(rol);
        r.setEsAdmin(false);
        persona.setRol(r);
        return persona;
    }

    private static Caso caso(int id, String nombreEstado) {
        Caso caso = new Caso();
        caso.setId(id);
        caso.setTitulo("Caso " + id);
        caso.setActivo(true);
        Estado estado = new Estado();
        estado.setNombre(nombreEstado);
        caso.setEstado(estado);
        return caso;
    }

    private static Vinculo_Caso vinculo(Persona persona, Caso caso, String tipo) {
        Cliente cliente = new Cliente();
        cliente.setId(500 + caso.getId());
        cliente.setActivo(true);
        Vinculo vinculo = new Vinculo();
        vinculo.setNombre(tipo);
        Vinculo_Caso vc = new Vinculo_Caso();
        vc.setPersonaFirma(persona);
        vc.setCliente(cliente);
        vc.setCaso(caso);
        vc.setVinculo(vinculo);
        vc.setEstado(EstadoVinculo.AUTORIZADO);
        return vc;
    }

    @Test
    void secretariaNoCreaCaso() {
        Persona_Repository personaRepository = mock(Persona_Repository.class);
        Caso_Repository casoRepository = mock(Caso_Repository.class);
        ContextoSeguridad contexto = mock(ContextoSeguridad.class);
        when(contexto.idPersonaAutenticada()).thenReturn(7);
        when(personaRepository.findById(7))
                .thenReturn(Optional.of(persona(7, "Sara", "SECRETARIA")));

        CasoServiceImpl servicio = new CasoServiceImpl(
                casoRepository,
                mock(Estado_Repository.class),
                mock(SubtipoCaso_Repository.class),
                personaRepository,
                mock(Abogado_Repository.class),
                mock(VinculoCaso_Repository.class),
                mock(HistorialCambio_Repository.class),
                mock(Vinculo_Repository.class),
                mock(Cliente_Repository.class),
                mock(Firma_Repository.class),
                mock(CasoMapper.class),
                contexto,
                mock(GeneradorRadicados.class),
                mock(AuditoriaSeguridadService.class),
                mock(NotificacionService.class),
                mock(GuardaPermisosVinculo.class),
                mock(com.example.lexcloud.service.FlujoCasoService.class),
                mock(com.example.lexcloud.repositorios.CasoFlujo_Repository.class));

        CasoRequestDTO request = new CasoRequestDTO(
                null, 1, "Título", "Descripción", null, 1, 1,
                LocalDate.now(), 10, null, null, null, null, null, null);
        assertThrows(SecurityException.class, () -> servicio.guardar(request));
        verify(casoRepository, never()).save(any(Caso.class));
    }

    @Test
    void aplicarActivosExcluyeTerminalesYEsIdempotente() {
        // Abogado destino (persona 20) con tres casos autorizados: uno
        // activo y dos terminales. Apoyo: persona 30.
        Persona abogadoPersona = persona(20, "Andrés", "ABOGADO");
        Persona apoyo = persona(30, "Sara", "SECRETARIA");
        Firma firma = new Firma();
        firma.setId(10);
        Abogado abogado = new Abogado();
        abogado.setId(5);
        abogado.setPersona(abogadoPersona);
        abogado.setFirma(firma);
        abogado.setActivo(true);

        AsignacionApoyo asignacion = new AsignacionApoyo();
        asignacion.setId(1);
        asignacion.setPersonaApoyo(apoyo);
        asignacion.setAbogado(abogado);
        asignacion.setFirma(firma);
        asignacion.setActivo(true);

        Caso activo = caso(101, "EN TRÁMITE");
        Caso terminado = caso(102, "TERMINADO");
        Caso archivado = caso(103, "ARCHIVADO");
        List<Vinculo_Caso> vinculosAbogado = List.of(
                vinculo(abogadoPersona, activo, "Principal"),
                vinculo(abogadoPersona, terminado, "Principal"),
                vinculo(abogadoPersona, archivado, "Principal"));

        AsignacionApoyo_Repository asignacionRepository =
                mock(AsignacionApoyo_Repository.class);
        VinculoCaso_Repository vinculoCasoRepository =
                mock(VinculoCaso_Repository.class);
        Vinculo_Repository vinculoRepository = mock(Vinculo_Repository.class);
        ContextoSeguridad contexto = mock(ContextoSeguridad.class);

        when(asignacionRepository.findById(1)).thenReturn(Optional.of(asignacion));
        when(contexto.idPersonaAutenticada()).thenReturn(20);
        when(vinculoCasoRepository.findByPersonaFirma_IdAndEstado(
                20, EstadoVinculo.AUTORIZADO)).thenReturn(vinculosAbogado);
        Vinculo tipoApoyo = new Vinculo();
        tipoApoyo.setId(9);
        tipoApoyo.setNombre("Apoyo");
        when(vinculoRepository.findByNombre("Apoyo"))
                .thenReturn(Optional.of(tipoApoyo));

        // Idempotencia: exists refleja los vínculos ya guardados.
        List<Vinculo_Caso> guardados = new ArrayList<>();
        when(vinculoCasoRepository.existsByPersonaFirma_IdAndCaso_Id(eq(30), any()))
                .thenAnswer(inv -> guardados.stream()
                        .anyMatch(vc -> vc.getCaso().getId().equals(inv.getArgument(1))));
        when(vinculoCasoRepository.save(any(Vinculo_Caso.class)))
                .thenAnswer(inv -> {
                    Vinculo_Caso vc = inv.getArgument(0);
                    guardados.add(vc);
                    return vc;
                });

        AsignacionApoyoServiceImpl servicio = new AsignacionApoyoServiceImpl(
                asignacionRepository,
                mock(Persona_Repository.class),
                mock(Abogado_Repository.class),
                vinculoCasoRepository,
                vinculoRepository,
                contexto,
                mock(AuditoriaSeguridadService.class),
                mock(NotificacionService.class),
                mock(HistorialCambioService.class));

        AplicarCasosApoyoRequestDTO request =
                new AplicarCasosApoyoRequestDTO("ACTIVOS", true, false, null);

        AplicarCasosApoyoResponseDTO primera = servicio.aplicarCasos(1, request);
        assertEquals(1, primera.vinculados());
        assertEquals("ACTIVOS", primera.alcance());
        assertEquals(1, guardados.size());
        Vinculo_Caso creado = guardados.get(0);
        assertEquals(101, creado.getCaso().getId());
        assertEquals("Apoyo", creado.getVinculo().getNombre());
        assertEquals(EstadoVinculo.AUTORIZADO, creado.getEstado());
        assertTrue(creado.getPuedeEditar());
        assertFalse(creado.getPuedeDocumentos());
        // puedeAgendar null en el cuerpo = TRUE por defecto.
        assertTrue(creado.getPuedeAgendar());

        // Segunda aplicación: ya vinculado, no crea nada ni pisa permisos.
        AplicarCasosApoyoResponseDTO segunda = servicio.aplicarCasos(1, request);
        assertEquals(0, segunda.vinculados());
        verify(vinculoCasoRepository, times(1)).save(any(Vinculo_Caso.class));
    }

    @Test
    void sinPuedeDocumentosNoSubeDocumento() {
        // Apoyo (persona 30) vinculado AUTORIZADO tipo 'Apoyo' al caso 101
        // con puede_documentos=false: la guarda real debe frenar la subida.
        Persona apoyo = persona(30, "Sara", "SECRETARIA");
        Caso caso = caso(101, "EN TRÁMITE");
        Vinculo_Caso vinculoApoyo = vinculo(apoyo, caso, "Apoyo");
        vinculoApoyo.setPuedeDocumentos(false);

        ContextoSeguridad contexto = mock(ContextoSeguridad.class);
        VinculoCaso_Repository vinculoCasoRepository =
                mock(VinculoCaso_Repository.class);
        when(contexto.esAdmin()).thenReturn(false);
        when(contexto.idPersonaAutenticada()).thenReturn(30);
        when(vinculoCasoRepository.findByPersonaFirma_IdAndCaso_IdAndEstado(
                30, 101, EstadoVinculo.AUTORIZADO))
                .thenReturn(List.of(vinculoApoyo));

        Documento_Repository documentoRepository = mock(Documento_Repository.class);
        DocumentoServiceImpl servicio = new DocumentoServiceImpl(
                documentoRepository,
                mock(Caso_Repository.class),
                mock(TipoDocumento_Repository.class),
                mock(DocumentoMapper.class),
                mock(FileStorageService.class),
                contexto,
                mock(HistorialCambioService.class),
                new GuardaPermisosVinculo(contexto, vinculoCasoRepository),
                mock(AuditoriaSeguridadService.class));

        DocumentoRequestDTO request = new DocumentoRequestDTO(
                101, "Demanda.pdf", "", 1, "900123456");
        assertThrows(SecurityException.class,
                () -> servicio.guardar(request, "firma_900123456/Demanda.pdf", 100L));
        verify(documentoRepository, never()).save(any(Documento.class));
    }
}
