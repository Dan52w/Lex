package com.example.lexcloud.service.impl;

import com.example.lexcloud.dto.request.CamposRamaRequestDTO;
import com.example.lexcloud.dto.response.CamposRamaResponseDTO;
import com.example.lexcloud.entidades.CampoRama;
import com.example.lexcloud.entidades.Caso;
import com.example.lexcloud.entidades.CasoCampoExtra;
import com.example.lexcloud.entidades.TipoCampoRama;
import com.example.lexcloud.repositorios.CampoRama_Repository;
import com.example.lexcloud.repositorios.CasoCampoExtra_Repository;
import com.example.lexcloud.repositorios.Caso_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import com.example.lexcloud.service.AuditoriaSeguridadService;
import com.example.lexcloud.service.CamposRamaService;
import com.example.lexcloud.util.Validaciones;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Campos extra por rama (V18). La rama del caso sale de su subtipo
 * (subtipo → tipo), igual que la resolución del flujo. Validación por
 * tipo al guardar; el valor se normaliza y se guarda como texto:
 * NUMERO decimal canónico sin separadores de miles (acepta coma
 * decimal), FECHA ISO yyyy-MM-dd, SELECCION la opción con su grafía
 * sembrada, TEXTO recortado (máx. 2000). {@code requeridoSugerido}
 * nunca bloquea: guardar parcial es válido.
 */
@Service
@Transactional(readOnly = true)
public class CamposRamaServiceImpl implements CamposRamaService {

    private final Caso_Repository casoRepository;
    private final CampoRama_Repository campoRamaRepository;
    private final CasoCampoExtra_Repository casoCampoExtraRepository;
    private final ContextoSeguridad contextoSeguridad;
    private final GuardaPermisosVinculo guardaPermisosVinculo;
    private final AuditoriaSeguridadService auditoriaService;

    public CamposRamaServiceImpl(Caso_Repository casoRepository,
                                 CampoRama_Repository campoRamaRepository,
                                 CasoCampoExtra_Repository casoCampoExtraRepository,
                                 ContextoSeguridad contextoSeguridad,
                                 GuardaPermisosVinculo guardaPermisosVinculo,
                                 AuditoriaSeguridadService auditoriaService) {
        this.casoRepository = casoRepository;
        this.campoRamaRepository = campoRamaRepository;
        this.casoCampoExtraRepository = casoCampoExtraRepository;
        this.contextoSeguridad = contextoSeguridad;
        this.guardaPermisosVinculo = guardaPermisosVinculo;
        this.auditoriaService = auditoriaService;
    }

    @Override
    public CamposRamaResponseDTO obtenerCampos(Integer idCaso) {
        contextoSeguridad.verificarAccesoACaso(idCaso);
        return construirDTO(cargarCaso(idCaso));
    }

    @Override
    @Transactional
    public CamposRamaResponseDTO guardarCampos(Integer idCaso,
                                               CamposRamaRequestDTO request) {
        Validaciones.requerirNoNulo(request, "request");
        if (request.valores() == null || request.valores().isEmpty()) {
            throw new IllegalArgumentException("Debe enviar al menos un campo.");
        }
        if (request.valores().size() > 100) {
            throw new IllegalArgumentException(
                    "No se pueden guardar más de 100 campos por petición.");
        }
        contextoSeguridad.verificarAccesoACaso(idCaso);
        guardaPermisosVinculo.exigirPuedeEditar(idCaso);
        Caso caso = cargarCaso(idCaso);
        if (!Boolean.TRUE.equals(caso.getActivo())) {
            throw new IllegalArgumentException(
                    "No se pueden guardar campos en un caso inactivo.");
        }
        Map<String, CampoRama> porClave = camposDeRama(caso).stream()
                .collect(Collectors.toMap(CampoRama::getClave, Function.identity()));
        // Validar TODO antes de tocar la BD: un valor inválido no deja
        // el guardado a medias.
        Map<String, String> normalizados = new java.util.LinkedHashMap<>();
        for (Map.Entry<String, String> entrada : request.valores().entrySet()) {
            String clave = entrada.getKey() != null ? entrada.getKey().trim() : "";
            CampoRama campo = porClave.get(clave);
            if (campo == null) {
                throw new IllegalArgumentException(
                        "El campo «" + clave + "» no pertenece a la rama de este caso.");
            }
            normalizados.put(clave, normalizarValor(campo, entrada.getValue()));
        }
        for (Map.Entry<String, String> entrada : normalizados.entrySet()) {
            CampoRama campo = porClave.get(entrada.getKey());
            var existente = casoCampoExtraRepository
                    .findByCaso_IdAndCampo_Id(idCaso, campo.getId());
            if (entrada.getValue() == null) {
                existente.ifPresent(casoCampoExtraRepository::delete);
            } else {
                CasoCampoExtra fila = existente.orElseGet(() -> {
                    CasoCampoExtra nueva = new CasoCampoExtra();
                    nueva.setCaso(caso);
                    nueva.setCampo(campo);
                    return nueva;
                });
                fila.setValor(entrada.getValue());
                casoCampoExtraRepository.save(fila);
            }
        }
        auditoriaService.registrar(AuditoriaSeguridadService.ACCION_CAMPOS_RAMA,
                "CASO", caso.getId(),
                caso.getFirma() != null ? caso.getFirma().getId() : null,
                "Campos de rama actualizados: "
                        + String.join(", ", normalizados.keySet()));
        return construirDTO(caso);
    }

    /**
     * Valor validado y normalizado según el tipo; null si viene en
     * blanco (borra el valor). Package-private para tests.
     */
    static String normalizarValor(CampoRama campo, String valorCrudo) {
        if (valorCrudo == null || valorCrudo.isBlank()) {
            return null;
        }
        String valor = valorCrudo.trim();
        return switch (campo.getTipo()) {
            case TEXTO -> {
                if (valor.length() > 2000) {
                    throw new IllegalArgumentException("El campo «"
                            + campo.getEtiqueta()
                            + "» no debe superar los 2000 caracteres.");
                }
                yield valor;
            }
            case NUMERO -> normalizarNumero(campo, valor);
            case FECHA -> {
                try {
                    yield LocalDate.parse(valor).toString();
                } catch (DateTimeParseException e) {
                    throw new IllegalArgumentException("El campo «"
                            + campo.getEtiqueta()
                            + "» debe ser una fecha válida (yyyy-MM-dd).");
                }
            }
            case SELECCION -> campo.opcionesComoLista().stream()
                    .filter(opcion -> opcion.equalsIgnoreCase(valor))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(
                            "El campo «" + campo.getEtiqueta()
                                    + "» debe ser una de: "
                                    + String.join(", ", campo.opcionesComoLista())
                                    + "."));
        };
    }

    /**
     * Número sin separadores de miles: acepta punto o coma decimal
     * («1500000», «1500000.50», «1500000,50») y guarda el decimal
     * canónico. Negativos no: cuantías, salarios y conteos no lo son.
     */
    private static String normalizarNumero(CampoRama campo, String valor) {
        String limpio = valor.replace(" ", "").replace("$", "");
        // Con ambos separadores se asume formato colombiano 1.500.000,50.
        if (limpio.contains(".") && limpio.contains(",")) {
            limpio = limpio.replace(".", "").replace(",", ".");
        } else if (limpio.contains(",")) {
            limpio = limpio.replace(",", ".");
        }
        final BigDecimal numero;
        try {
            numero = new BigDecimal(limpio);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("El campo «"
                    + campo.getEtiqueta() + "» debe ser un número válido.");
        }
        if (numero.signum() < 0) {
            throw new IllegalArgumentException("El campo «"
                    + campo.getEtiqueta() + "» no puede ser negativo.");
        }
        return numero.stripTrailingZeros().toPlainString();
    }

    private CamposRamaResponseDTO construirDTO(Caso caso) {
        List<CampoRama> campos = camposDeRama(caso);
        Map<Integer, String> valores = casoCampoExtraRepository
                .findByCaso_Id(caso.getId()).stream()
                .collect(Collectors.toMap(
                        fila -> fila.getCampo().getId(), CasoCampoExtra::getValor,
                        (primero, segundo) -> primero));
        Integer idTipo = caso.getSubtipo_Caso() != null
                && caso.getSubtipo_Caso().getTipoCaso() != null
                ? caso.getSubtipo_Caso().getTipoCaso().getId() : null;
        String nombreRama = caso.getSubtipo_Caso() != null
                && caso.getSubtipo_Caso().getTipoCaso() != null
                ? caso.getSubtipo_Caso().getTipoCaso().getNombre() : null;
        return new CamposRamaResponseDTO(caso.getId(), idTipo, nombreRama,
                campos.stream().map(campo -> new CamposRamaResponseDTO.CampoDTO(
                        campo.getClave(),
                        campo.getEtiqueta(),
                        campo.getTipo() != null ? campo.getTipo().name() : null,
                        campo.getTipo() == TipoCampoRama.SELECCION
                                ? campo.opcionesComoLista() : List.of(),
                        campo.getRequeridoSugerido(),
                        valores.get(campo.getId()))).toList());
    }

    private List<CampoRama> camposDeRama(Caso caso) {
        if (caso.getSubtipo_Caso() == null
                || caso.getSubtipo_Caso().getTipoCaso() == null) {
            return List.of();
        }
        return campoRamaRepository.findByTipoCaso_IdOrderByOrdenAscIdAsc(
                caso.getSubtipo_Caso().getTipoCaso().getId());
    }

    private Caso cargarCaso(Integer idCaso) {
        return casoRepository.findById(idCaso)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
    }
}
