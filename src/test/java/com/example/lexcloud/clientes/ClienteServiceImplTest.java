package com.example.lexcloud.clientes;

import com.example.lexcloud.dto.mappers.ClienteMapper;
import com.example.lexcloud.dto.request.ClienteRequestDTO;
import com.example.lexcloud.dto.request.VincularPersonaPortalRequestDTO;
import com.example.lexcloud.dto.response.ClienteResponseDTO;
import com.example.lexcloud.entidades.Cliente;
import com.example.lexcloud.entidades.Firma;
import com.example.lexcloud.entidades.Persona;
import com.example.lexcloud.entidades.Rol;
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
import com.example.lexcloud.service.impl.ClienteServiceImpl;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Creación de clientes por rol (V15, 11-dic-2026): la SECRETARIA no
 * crea clientes (403 en el servicio, segunda capa tras el
 * {@code @PreAuthorize} del controlador), y tampoco el CLIENTE.
 *
 * <p>También cubre el vínculo de portal
 * (PUT /api/clientes/{id}/persona-portal): admin de la firma, 404
 * neutro inter-firma, persona no CLIENTE 400, conflictos 409 e
 * idempotencia.</p>
 *
 * <p>Unitarios con Mockito, sin Spring ni base de datos. Se ejecutan
 * en el PC de Daniel con:
 * {@code .\gradlew.bat test --tests "com.example.lexcloud.clientes.ClienteServiceImplTest"}</p>
 */
class ClienteServiceImplTest {

    private ContextoSeguridad contexto;
    private Cliente_Repository clienteRepository;
    private Persona_Repository personaRepository;
    private HistorialCliente_Repository historialClienteRepository;
    private AuditoriaSeguridadService auditoriaService;
    private ClienteServiceImpl servicio;

    @BeforeEach
    void preparar() {
        contexto = mock(ContextoSeguridad.class);
        clienteRepository = mock(Cliente_Repository.class);
        personaRepository = mock(Persona_Repository.class);
        historialClienteRepository = mock(HistorialCliente_Repository.class);
        auditoriaService = mock(AuditoriaSeguridadService.class);
        ClienteMapper clienteMapper = mock(ClienteMapper.class);
        // El mapper real (MapStruct) copia idPersona por nombre; aquí se
        // refleja el de la entidad para verificar el vínculo en la salida.
        when(clienteMapper.toResponse(any(Cliente.class))).thenAnswer(inv -> {
            Cliente cliente = inv.getArgument(0);
            return new ClienteResponseDTO(
                    cliente.getId(), null, null, null, null, null, null,
                    cliente.getFirma() == null ? null : cliente.getFirma().getId(),
                    null, null, null, null, null, null, null, cliente.getActivo(),
                    null, null, null, null, null, null, null, null, null,
                    null, null, null, null, null, null, null, null, null, null,
                    null, null, null, null, null, null, cliente.getIdPersona());
        });
        servicio = new ClienteServiceImpl(
                clienteRepository,
                clienteMapper,
                contexto,
                mock(Firma_Repository.class),
                mock(TipoCliente_Repository.class),
                mock(TipoIdentificacion_Repository.class),
                mock(Genero_Repository.class),
                mock(EstadoCivil_Repository.class),
                mock(EstratoEconomico_Repository.class),
                mock(TipoVivienda_Repository.class),
                mock(NivelSalarial_Repository.class),
                mock(TipoEmpleado_Repository.class),
                mock(GradoEscolaridad_Repository.class),
                mock(Discapacidad_Repository.class),
                personaRepository,
                historialClienteRepository,
                auditoriaService);
        when(contexto.esAdmin()).thenReturn(false);
        when(contexto.esSuperAdmin()).thenReturn(false);
        when(contexto.idPersonaAutenticada()).thenReturn(99);
        when(contexto.idFirmaAutenticada()).thenReturn(Optional.of(1));
    }

    private static ClienteRequestDTO pedido() {
        return new ClienteRequestDTO(
                "1020304050", "Ana", "Pérez", null,
                LocalDate.of(1990, 1, 1),
                null, null, null, null, null, null, null, null, null,
                "3001234567", "ana@example.com",
                null, 1,
                null, null, null, null, null, null, null, null, null);
    }

    @Test
    void secretariaNoCreaClientes() {
        when(contexto.rolAutenticado()).thenReturn("SECRETARIA");
        assertThrows(SecurityException.class, () -> servicio.guardar(pedido()));
    }

    @Test
    void clienteNoCreaClientes() {
        when(contexto.rolAutenticado()).thenReturn("CLIENTE");
        assertThrows(SecurityException.class, () -> servicio.guardar(pedido()));
    }

    // =====================================================================
    // Vínculo de portal: PUT /api/clientes/{id}/persona-portal
    // Ficha 10 de la firma 1; persona CLIENTE 20 de la firma 1.
    // =====================================================================

    private static Cliente ficha(Integer idFirma, Integer idPersona) {
        Firma firma = new Firma();
        firma.setId(idFirma);
        Cliente cliente = new Cliente();
        cliente.setId(10);
        cliente.setFirma(firma);
        cliente.setActivo(true);
        cliente.setIdPersona(idPersona);
        return cliente;
    }

    private static Persona persona(String rol, Integer idFirma) {
        Rol r = new Rol();
        r.setNombre(rol);
        r.setEsAdmin(false);
        Persona persona = new Persona();
        persona.setId(20);
        persona.setNombre("Mariana");
        persona.setApellido("Torres Gómez");
        persona.setActivo(true);
        persona.setRol(r);
        persona.setIdFirma(idFirma);
        return persona;
    }

    private void adminDeFirma1ConFichaYPersona(Cliente ficha, Persona persona) {
        when(contexto.rolAutenticado()).thenReturn("ADMINISTRADOR");
        when(clienteRepository.findById(10)).thenReturn(Optional.of(ficha));
        when(personaRepository.findById(20)).thenReturn(Optional.of(persona));
    }

    @Test
    void vincularPersonaPortalOk() {
        Cliente ficha = ficha(1, null);
        adminDeFirma1ConFichaYPersona(ficha, persona("CLIENTE", 1));
        when(clienteRepository.findByIdPersona(20)).thenReturn(Optional.empty());
        when(clienteRepository.save(ficha)).thenReturn(ficha);

        ClienteResponseDTO respuesta = servicio.vincularPersonaPortal(
                10, new VincularPersonaPortalRequestDTO(20));

        assertEquals(20, respuesta.idPersona());
        assertEquals(20, ficha.getIdPersona());
        verify(historialClienteRepository).save(any());
        verify(auditoriaService).registrar(
                eq(AuditoriaSeguridadService.ACCION_CLIENTE_PORTAL_VINCULADO),
                eq("CLIENTE"), eq(10), eq(1), any());
    }

    @Test
    void vincularPersonaPortalOtraFirma404Neutro() {
        // Admin de la firma 1, ficha de la firma 2: 404 neutro y ni
        // siquiera se carga la persona (sin oráculo inter-firma).
        when(contexto.rolAutenticado()).thenReturn("ADMINISTRADOR");
        when(clienteRepository.findById(10)).thenReturn(Optional.of(ficha(2, null)));

        assertThrows(EntityNotFoundException.class, () -> servicio.vincularPersonaPortal(
                10, new VincularPersonaPortalRequestDTO(20)));
        verify(personaRepository, never()).findById(any());
        verify(clienteRepository, never()).save(any());
    }

    @Test
    void vincularPersonaPortalPersonaNoCliente400() {
        adminDeFirma1ConFichaYPersona(ficha(1, null), persona("ABOGADO", 1));

        assertThrows(IllegalArgumentException.class, () -> servicio.vincularPersonaPortal(
                10, new VincularPersonaPortalRequestDTO(20)));
        verify(clienteRepository, never()).save(any());
    }

    @Test
    void vincularPersonaPortalPersonaYaVinculadaAOtraFicha409() {
        Cliente otra = ficha(1, 20);
        otra.setId(11);
        adminDeFirma1ConFichaYPersona(ficha(1, null), persona("CLIENTE", 1));
        when(clienteRepository.findByIdPersona(20)).thenReturn(Optional.of(otra));

        assertThrows(IllegalStateException.class, () -> servicio.vincularPersonaPortal(
                10, new VincularPersonaPortalRequestDTO(20)));
        verify(clienteRepository, never()).save(any());
    }

    @Test
    void vincularPersonaPortalFichaYaVinculadaAOtraPersona409() {
        adminDeFirma1ConFichaYPersona(ficha(1, 21), persona("CLIENTE", 1));

        assertThrows(IllegalStateException.class, () -> servicio.vincularPersonaPortal(
                10, new VincularPersonaPortalRequestDTO(20)));
        verify(clienteRepository, never()).save(any());
    }

    @Test
    void vincularPersonaPortalIdempotente() {
        Cliente ficha = ficha(1, 20);
        adminDeFirma1ConFichaYPersona(ficha, persona("CLIENTE", 1));
        when(clienteRepository.findByIdPersona(20)).thenReturn(Optional.of(ficha));

        ClienteResponseDTO respuesta = servicio.vincularPersonaPortal(
                10, new VincularPersonaPortalRequestDTO(20));

        assertEquals(20, respuesta.idPersona());
        verify(clienteRepository, never()).save(any());
        verify(historialClienteRepository, never()).save(any());
        verify(auditoriaService, never()).registrar(any(), any(), any(), any(), any());
    }

    @Test
    void vincularPersonaPortalAbogado403() {
        when(contexto.rolAutenticado()).thenReturn("ABOGADO");

        assertThrows(SecurityException.class, () -> servicio.vincularPersonaPortal(
                10, new VincularPersonaPortalRequestDTO(20)));
        verify(clienteRepository, never()).findById(any());
    }
}
