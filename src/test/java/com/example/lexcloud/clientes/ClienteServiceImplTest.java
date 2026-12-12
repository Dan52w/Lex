package com.example.lexcloud.clientes;

import com.example.lexcloud.dto.mappers.ClienteMapper;
import com.example.lexcloud.dto.request.ClienteRequestDTO;
import com.example.lexcloud.repositorios.Cliente_Repository;
import com.example.lexcloud.repositorios.Discapacidad_Repository;
import com.example.lexcloud.repositorios.EstadoCivil_Repository;
import com.example.lexcloud.repositorios.EstratoEconomico_Repository;
import com.example.lexcloud.repositorios.Firma_Repository;
import com.example.lexcloud.repositorios.Genero_Repository;
import com.example.lexcloud.repositorios.GradoEscolaridad_Repository;
import com.example.lexcloud.repositorios.NivelSalarial_Repository;
import com.example.lexcloud.repositorios.TipoCliente_Repository;
import com.example.lexcloud.repositorios.TipoEmpleado_Repository;
import com.example.lexcloud.repositorios.TipoIdentificacion_Repository;
import com.example.lexcloud.repositorios.TipoVivienda_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import com.example.lexcloud.service.impl.ClienteServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Creación de clientes por rol (V15, 11-dic-2026): la SECRETARIA no
 * crea clientes (403 en el servicio, segunda capa tras el
 * {@code @PreAuthorize} del controlador), y tampoco el CLIENTE.
 *
 * <p>Unitarios con Mockito, sin Spring ni base de datos. Se ejecutan
 * en el PC de Daniel con:
 * {@code .\gradlew.bat test --tests "com.example.lexcloud.clientes.ClienteServiceImplTest"}</p>
 */
class ClienteServiceImplTest {

    private ContextoSeguridad contexto;
    private ClienteServiceImpl servicio;

    @BeforeEach
    void preparar() {
        contexto = mock(ContextoSeguridad.class);
        servicio = new ClienteServiceImpl(
                mock(Cliente_Repository.class),
                mock(ClienteMapper.class),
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
                mock(Discapacidad_Repository.class));
        when(contexto.esAdmin()).thenReturn(false);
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
}
