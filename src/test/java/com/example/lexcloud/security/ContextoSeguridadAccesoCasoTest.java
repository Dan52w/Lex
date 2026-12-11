package com.example.lexcloud.security;

import com.example.lexcloud.entidades.Caso;
import com.example.lexcloud.entidades.EstadoVinculo;
import com.example.lexcloud.entidades.Firma;
import com.example.lexcloud.entidades.Persona;
import com.example.lexcloud.entidades.Rol;
import com.example.lexcloud.repositorios.Abogado_Repository;
import com.example.lexcloud.repositorios.Caso_Repository;
import com.example.lexcloud.repositorios.Cliente_Repository;
import com.example.lexcloud.repositorios.Persona_Repository;
import com.example.lexcloud.repositorios.VinculoCaso_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import com.example.lexcloud.security.service.UserDetailsImpl;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Criterio de acceso a un caso (endurecido el 11-dic-2026): SUPER_ADMIN
 * global; ADMINISTRADOR solo su firma; ABOGADO/EQUIPO solo con vínculo
 * AUTORIZADO (pertenecer a la firma ya no basta); CLIENTE 403 antes de
 * cargar el caso; sin acceso, 404 neutro.
 *
 * <p>Unitarios con Mockito, sin Spring ni base de datos. Se ejecutan en
 * el PC de Daniel con:
 * {@code .\gradlew.bat test --tests "com.example.lexcloud.security.ContextoSeguridadAccesoCasoTest"}</p>
 */
class ContextoSeguridadAccesoCasoTest {

    private static final int ID_PERSONA = 7;
    private static final int ID_CASO = 42;
    private static final int FIRMA_PROPIA = 10;
    private static final int FIRMA_AJENA = 20;

    private Abogado_Repository abogadoRepository;
    private Caso_Repository casoRepository;
    private VinculoCaso_Repository vinculoCasoRepository;
    private Persona_Repository personaRepository;
    private ContextoSeguridad contexto;

    @BeforeEach
    void preparar() {
        abogadoRepository = mock(Abogado_Repository.class);
        casoRepository = mock(Caso_Repository.class);
        vinculoCasoRepository = mock(VinculoCaso_Repository.class);
        personaRepository = mock(Persona_Repository.class);
        contexto = new ContextoSeguridad(abogadoRepository, casoRepository,
                vinculoCasoRepository, personaRepository,
                mock(Cliente_Repository.class));
        // Sin registro de abogado: la firma se resuelve por personas.id_firma.
        when(abogadoRepository.findByPersonaIdActivo(ID_PERSONA))
                .thenReturn(Optional.empty());
    }

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    private void autenticarComo(String nombreRol, boolean esAdmin, Integer idFirma) {
        Rol rol = new Rol();
        rol.setNombre(nombreRol);
        rol.setEsAdmin(esAdmin);
        Persona persona = new Persona();
        persona.setId(ID_PERSONA);
        persona.setRol(rol);
        persona.setIdFirma(idFirma);
        when(personaRepository.findById(ID_PERSONA)).thenReturn(Optional.of(persona));
        UserDetailsImpl principal = new UserDetailsImpl(ID_PERSONA,
                "persona@lexdemo.local", "x", "Persona Prueba", "123",
                nombreRol, List.of());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, List.of()));
    }

    private void casoDeLaFirma(int idFirma) {
        Firma firma = new Firma();
        firma.setId(idFirma);
        Caso caso = new Caso();
        caso.setId(ID_CASO);
        caso.setFirma(firma);
        when(casoRepository.findById(ID_CASO)).thenReturn(Optional.of(caso));
    }

    private void conVinculoAutorizado(boolean autorizado) {
        when(vinculoCasoRepository.existsByPersonaFirma_IdAndCaso_IdAndEstado(
                ID_PERSONA, ID_CASO, EstadoVinculo.AUTORIZADO))
                .thenReturn(autorizado);
    }

    @Test
    void abogadoSinVinculoNoEntraAunqueSeaSuFirma() {
        autenticarComo("ABOGADO", false, FIRMA_PROPIA);
        casoDeLaFirma(FIRMA_PROPIA);
        conVinculoAutorizado(false);
        assertThrows(EntityNotFoundException.class,
                () -> contexto.verificarAccesoACaso(ID_CASO));
    }

    @Test
    void abogadoConVinculoAutorizadoEntra() {
        autenticarComo("ABOGADO", false, FIRMA_PROPIA);
        casoDeLaFirma(FIRMA_PROPIA);
        conVinculoAutorizado(true);
        assertDoesNotThrow(() -> contexto.verificarAccesoACaso(ID_CASO));
    }

    @Test
    void equipoSinVinculoNoEntraAunqueSeaSuFirma() {
        autenticarComo("EQUIPO", false, FIRMA_PROPIA);
        casoDeLaFirma(FIRMA_PROPIA);
        conVinculoAutorizado(false);
        assertThrows(EntityNotFoundException.class,
                () -> contexto.verificarAccesoACaso(ID_CASO));
    }

    @Test
    void administradorEntraACasoDeSuFirmaSinVinculo() {
        autenticarComo("ADMINISTRADOR", true, FIRMA_PROPIA);
        casoDeLaFirma(FIRMA_PROPIA);
        conVinculoAutorizado(false);
        assertDoesNotThrow(() -> contexto.verificarAccesoACaso(ID_CASO));
    }

    @Test
    void administradorNoEntraACasoDeOtraFirmaNiConVinculo() {
        autenticarComo("ADMINISTRADOR", true, FIRMA_PROPIA);
        casoDeLaFirma(FIRMA_AJENA);
        conVinculoAutorizado(true);
        assertThrows(EntityNotFoundException.class,
                () -> contexto.verificarAccesoACaso(ID_CASO));
    }

    @Test
    void superAdminEntraACualquierCaso() {
        autenticarComo("SUPER_ADMIN", true, null);
        casoDeLaFirma(FIRMA_AJENA);
        conVinculoAutorizado(false);
        assertDoesNotThrow(() -> contexto.verificarAccesoACaso(ID_CASO));
    }

    @Test
    void administradorBootstrapSinFirmaSigueGlobal() {
        autenticarComo("ADMINISTRADOR", true, null);
        casoDeLaFirma(FIRMA_AJENA);
        conVinculoAutorizado(false);
        assertDoesNotThrow(() -> contexto.verificarAccesoACaso(ID_CASO));
    }

    @Test
    void clienteRecibe403AntesDeCargarElCaso() {
        autenticarComo("CLIENTE", false, FIRMA_PROPIA);
        // Sin stub del caso: si la guarda lo cargara, sería 404, no 403.
        assertThrows(SecurityException.class,
                () -> contexto.verificarAccesoACaso(ID_CASO));
    }

    @Test
    void casoRaizSigueRechazado() {
        autenticarComo("SUPER_ADMIN", true, null);
        Caso raiz = new Caso();
        raiz.setId(1);
        when(casoRepository.findById(1)).thenReturn(Optional.of(raiz));
        assertThrows(SecurityException.class,
                () -> contexto.verificarAccesoACaso(1));
    }
}
