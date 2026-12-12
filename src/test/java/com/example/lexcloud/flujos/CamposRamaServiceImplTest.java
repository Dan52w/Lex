package com.example.lexcloud.flujos;

import com.example.lexcloud.dto.request.CamposRamaRequestDTO;
import com.example.lexcloud.dto.response.CamposRamaResponseDTO;
import com.example.lexcloud.entidades.CampoRama;
import com.example.lexcloud.entidades.Caso;
import com.example.lexcloud.entidades.CasoCampoExtra;
import com.example.lexcloud.entidades.Firma;
import com.example.lexcloud.entidades.Subtipo_Caso;
import com.example.lexcloud.entidades.TipoCampoRama;
import com.example.lexcloud.entidades.Tipo_Caso;
import com.example.lexcloud.repositorios.CampoRama_Repository;
import com.example.lexcloud.repositorios.CasoCampoExtra_Repository;
import com.example.lexcloud.repositorios.Caso_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import com.example.lexcloud.service.AuditoriaSeguridadService;
import com.example.lexcloud.service.impl.CamposRamaServiceImpl;
import com.example.lexcloud.service.impl.GuardaPermisosVinculo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Campos extra por rama (fase 2, V18): validación por tipo
 * (NUMERO/FECHA/SELECCION), clave ajena a la rama = 400 y guardado
 * parcial sin bloquear por requerido sugerido.
 */
class CamposRamaServiceImplTest {

    private Caso_Repository casoRepository;
    private CampoRama_Repository campoRepository;
    private CasoCampoExtra_Repository valorRepository;
    private CamposRamaServiceImpl servicio;
    private Caso caso;

    @BeforeEach
    void preparar() {
        casoRepository = mock(Caso_Repository.class);
        campoRepository = mock(CampoRama_Repository.class);
        valorRepository = mock(CasoCampoExtra_Repository.class);
        servicio = new CamposRamaServiceImpl(casoRepository, campoRepository,
                valorRepository, mock(ContextoSeguridad.class),
                mock(GuardaPermisosVinculo.class),
                mock(AuditoriaSeguridadService.class));

        Tipo_Caso penal = new Tipo_Caso();
        penal.setId(2);
        penal.setNombre("Penal");
        Subtipo_Caso subtipo = new Subtipo_Caso();
        subtipo.setId(20);
        subtipo.setNombre("Penal Ordinario");
        subtipo.setTipoCaso(penal);
        Firma firma = new Firma();
        firma.setId(10);
        caso = new Caso();
        caso.setId(100);
        caso.setActivo(true);
        caso.setFirma(firma);
        caso.setSubtipo_Caso(subtipo);
        when(casoRepository.findById(100)).thenReturn(Optional.of(caso));
        when(campoRepository.findByTipoCaso_IdOrderByOrdenAscIdAsc(2)).thenReturn(List.of(
                campo(1, "radicado_spoa", "Radicado SPOA", TipoCampoRama.TEXTO, null, true),
                campo(2, "cuantia", "Cuantía", TipoCampoRama.NUMERO, null, false),
                campo(3, "fecha_imputacion", "Fecha de imputación",
                        TipoCampoRama.FECHA, null, false),
                campo(4, "rol_procesal", "Rol del cliente", TipoCampoRama.SELECCION,
                        "Indiciado / imputado / acusado|Víctima|Acusador privado", true)));
        when(valorRepository.findByCaso_Id(100)).thenReturn(List.of());
        when(valorRepository.findByCaso_IdAndCampo_Id(any(), any()))
                .thenReturn(Optional.empty());
        when(valorRepository.save(any(CasoCampoExtra.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void guardaNormalizandoPorTipo() {
        servicio.guardarCampos(100, new CamposRamaRequestDTO(Map.of(
                "radicado_spoa", " 110016000123202600001 ",
                "cuantia", "1.500.000,50",
                "fecha_imputacion", "2026-12-01",
                "rol_procesal", "víctima")));

        ArgumentCaptor<CasoCampoExtra> captor =
                ArgumentCaptor.forClass(CasoCampoExtra.class);
        verify(valorRepository, org.mockito.Mockito.times(4)).save(captor.capture());
        Map<String, String> guardados = new java.util.HashMap<>();
        captor.getAllValues().forEach(fila ->
                guardados.put(fila.getCampo().getClave(), fila.getValor()));
        assertEquals("110016000123202600001", guardados.get("radicado_spoa"));
        assertEquals("1500000.5", guardados.get("cuantia"));
        assertEquals("2026-12-01", guardados.get("fecha_imputacion"));
        // La selección se guarda con la grafía sembrada.
        assertEquals("Víctima", guardados.get("rol_procesal"));
    }

    @Test
    void claveAjenaALaRamaEs400() {
        assertThrows(IllegalArgumentException.class, () ->
                servicio.guardarCampos(100, new CamposRamaRequestDTO(
                        Map.of("empleador", "ACME"))));
    }

    @Test
    void valoresInvalidosSon400() {
        assertThrows(IllegalArgumentException.class, () ->
                servicio.guardarCampos(100, new CamposRamaRequestDTO(
                        Map.of("cuantia", "no-es-numero"))));
        assertThrows(IllegalArgumentException.class, () ->
                servicio.guardarCampos(100, new CamposRamaRequestDTO(
                        Map.of("cuantia", "-5"))));
        assertThrows(IllegalArgumentException.class, () ->
                servicio.guardarCampos(100, new CamposRamaRequestDTO(
                        Map.of("fecha_imputacion", "01/12/2026"))));
        assertThrows(IllegalArgumentException.class, () ->
                servicio.guardarCampos(100, new CamposRamaRequestDTO(
                        Map.of("rol_procesal", "Juez"))));
    }

    @Test
    void obtenerDevuelveCamposConValor() {
        CasoCampoExtra fila = new CasoCampoExtra();
        fila.setCaso(caso);
        fila.setCampo(campo(1, "radicado_spoa", "Radicado SPOA",
                TipoCampoRama.TEXTO, null, true));
        fila.setValor("11001");
        when(valorRepository.findByCaso_Id(100)).thenReturn(List.of(fila));

        CamposRamaResponseDTO dto = servicio.obtenerCampos(100);

        assertEquals("Penal", dto.nombreRama());
        assertEquals(4, dto.campos().size());
        assertEquals("11001", dto.campos().get(0).valor());
        assertEquals(List.of("Indiciado / imputado / acusado", "Víctima",
                "Acusador privado"), dto.campos().get(3).opciones());
    }

    private CampoRama campo(int id, String clave, String etiqueta,
                            TipoCampoRama tipo, String opciones, boolean requerido) {
        CampoRama campo = new CampoRama();
        campo.setId(id);
        campo.setClave(clave);
        campo.setEtiqueta(etiqueta);
        campo.setTipo(tipo);
        campo.setOpciones(opciones);
        campo.setRequeridoSugerido(requerido);
        campo.setOrden(id);
        return campo;
    }
}
