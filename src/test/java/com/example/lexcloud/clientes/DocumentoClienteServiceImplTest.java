package com.example.lexcloud.clientes;

import com.example.lexcloud.entidades.Cliente;
import com.example.lexcloud.entidades.DocumentoCliente;
import com.example.lexcloud.entidades.Firma;
import com.example.lexcloud.entidades.PlantillaDocumento;
import com.example.lexcloud.repositorios.Abogado_Repository;
import com.example.lexcloud.repositorios.Cliente_Repository;
import com.example.lexcloud.repositorios.DocumentoCliente_Repository;
import com.example.lexcloud.repositorios.HistorialCliente_Repository;
import com.example.lexcloud.repositorios.Persona_Repository;
import com.example.lexcloud.repositorios.PlantillaDocumento_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import com.example.lexcloud.service.AuditoriaSeguridadService;
import com.example.lexcloud.service.DocumentoClienteService;
import com.example.lexcloud.service.FileStorageService;
import com.example.lexcloud.service.impl.DocumentoClienteServiceImpl;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Documentos desde el cliente sin caso (V15, 11-dic-2026): el enlace
 * vencido responde 404 neutro (y el vigente es reutilizable, no se
 * consume) y generar con la plantilla personal de otro es 404 sin
 * subir nada a storage.
 *
 * <p>Unitarios con Mockito, sin Spring ni base de datos. Se ejecutan
 * en el PC de Daniel con:
 * {@code .\gradlew.bat test --tests "com.example.lexcloud.clientes.DocumentoClienteServiceImplTest"}</p>
 */
class DocumentoClienteServiceImplTest {

    private static final int YO = 7;
    private static final int OTRO = 8;
    private static final int MI_FIRMA = 10;
    private static final int ID_CLIENTE = 20;

    private DocumentoCliente_Repository documentoClienteRepository;
    private Cliente_Repository clienteRepository;
    private PlantillaDocumento_Repository plantillaRepository;
    private FileStorageService fileStorageService;
    private ContextoSeguridad contexto;
    private DocumentoClienteServiceImpl servicio;

    @BeforeEach
    void preparar() {
        documentoClienteRepository = mock(DocumentoCliente_Repository.class);
        clienteRepository = mock(Cliente_Repository.class);
        plantillaRepository = mock(PlantillaDocumento_Repository.class);
        fileStorageService = mock(FileStorageService.class);
        contexto = mock(ContextoSeguridad.class);
        servicio = new DocumentoClienteServiceImpl(
                documentoClienteRepository,
                mock(HistorialCliente_Repository.class),
                clienteRepository,
                plantillaRepository,
                mock(Persona_Repository.class),
                mock(Abogado_Repository.class),
                fileStorageService,
                mock(AuditoriaSeguridadService.class),
                contexto);
        when(contexto.idPersonaAutenticada()).thenReturn(YO);
    }

    private Cliente clienteDeMiFirma() {
        Firma firma = new Firma();
        firma.setId(MI_FIRMA);
        firma.setNombre("Firma Norte");
        firma.setNit("900123456");
        Cliente cliente = new Cliente();
        cliente.setId(ID_CLIENTE);
        cliente.setFirma(firma);
        cliente.setActivo(true);
        cliente.setNombres("Ana");
        cliente.setPrimerApellido("Pérez");
        when(clienteRepository.findById(ID_CLIENTE)).thenReturn(Optional.of(cliente));
        return cliente;
    }

    private DocumentoCliente documentoTemporal(LocalDateTime expiraEn) {
        DocumentoCliente documento = new DocumentoCliente();
        documento.setId(30);
        documento.setIdCliente(ID_CLIENTE);
        documento.setIdPersona(YO);
        documento.setNombre("Poder especial — Ana Pérez.docx");
        documento.setRutaStorage("firma_900123456_clientes/uuid_Poder.docx");
        documento.setTokenHash("hash-guardado");
        documento.setCreadoEn(expiraEn.minusDays(DocumentoClienteService.DIAS_VALIDEZ));
        documento.setExpiraEn(expiraEn);
        when(documentoClienteRepository.findByTokenHash(anyString()))
                .thenReturn(Optional.of(documento));
        return documento;
    }

    @Test
    void enlaceVencidoResponde404Neutro() {
        documentoTemporal(LocalDateTime.now().minusMinutes(1));
        assertThrows(EntityNotFoundException.class,
                () -> servicio.resolverDescarga("token-vencido"));
    }

    @Test
    void enlaceEliminadoResponde404Neutro() {
        DocumentoCliente documento =
                documentoTemporal(LocalDateTime.now().plusDays(1));
        documento.setEliminadoEn(LocalDateTime.now());
        documento.setRutaStorage(null);
        documento.setTokenHash(null);
        assertThrows(EntityNotFoundException.class,
                () -> servicio.resolverDescarga("token-eliminado"));
    }

    @Test
    void enlaceVigenteEsReutilizableNoSeConsume() {
        clienteDeMiFirma();
        documentoTemporal(LocalDateTime.now().plusDays(1));
        DocumentoClienteService.DescargaAutorizada primera =
                servicio.resolverDescarga("token-vigente");
        DocumentoClienteService.DescargaAutorizada segunda =
                servicio.resolverDescarga("token-vigente");
        assertEquals(primera.idDocumentoCliente(), segunda.idDocumentoCliente());
        assertEquals(MI_FIRMA, primera.idFirma());
        // Resolver no marca ni borra nada: el token sigue vivo.
        verify(documentoClienteRepository, never()).save(any());
        verify(fileStorageService, never()).eliminarArchivo(anyString());
    }

    @Test
    void generarConPlantillaPersonalAjenaEs404SinSubirNada() {
        clienteDeMiFirma();
        PlantillaDocumento ajena = new PlantillaDocumento();
        ajena.setId(5);
        ajena.setNombre("Personal ajena");
        ajena.setContenido("Texto {{cliente.nombre}}");
        ajena.setIdPersona(OTRO);
        ajena.setActivo(true);
        when(plantillaRepository.findById(5)).thenReturn(Optional.of(ajena));

        assertThrows(EntityNotFoundException.class,
                () -> servicio.generar(ID_CLIENTE, 5));
        verify(fileStorageService, never())
                .guardarBytes(any(), anyString(), anyString(), anyString());
        verify(documentoClienteRepository, never()).save(any());
    }

    @Test
    void generarConPlantillaInactivaEs404() {
        clienteDeMiFirma();
        PlantillaDocumento inactiva = new PlantillaDocumento();
        inactiva.setId(6);
        inactiva.setNombre("Global inactiva");
        inactiva.setContenido("Texto");
        inactiva.setActivo(false);
        when(plantillaRepository.findById(6)).thenReturn(Optional.of(inactiva));

        assertThrows(EntityNotFoundException.class,
                () -> servicio.generar(ID_CLIENTE, 6));
        verify(fileStorageService, never())
                .guardarBytes(any(), anyString(), anyString(), anyString());
    }
}
