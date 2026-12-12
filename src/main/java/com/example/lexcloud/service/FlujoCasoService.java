package com.example.lexcloud.service;

import com.example.lexcloud.dto.request.CambiarEtapaRequestDTO;
import com.example.lexcloud.dto.request.ChecklistCasoRequestDTO;
import com.example.lexcloud.dto.request.ConfirmarPropuestasRequestDTO;
import com.example.lexcloud.dto.response.AgendaResponseDTO;
import com.example.lexcloud.dto.response.FlujoCasoResponseDTO;
import com.example.lexcloud.dto.response.FlujoResponseDTO;
import com.example.lexcloud.entidades.Caso;
import com.example.lexcloud.entidades.FlujoRama;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Flujos procesales por rama (V16): resolución del flujo aplicable,
 * etapa actual del caso en grafo, checklist y propuestas de plazos.
 * El sistema avisa y propone; el abogado decide (nada bloquea por
 * checklist incompleto).
 */
public interface FlujoCasoService {

    /**
     * Flujo aplicable a tipo+subtipo en una fecha: prefiere copia de la
     * firma sobre global y flujo del subtipo sobre general de rama;
     * la vigencia filtra por fecha (laboral pre/post Ley 2452/2025).
     */
    Optional<FlujoRama> resolverFlujo(Integer idTipoCaso, Integer idSubtipo,
                                      Integer idFirma, LocalDate fecha);

    /** Flujo aplicable con etapas, o 404 si ninguno. CLIENTE: 403. */
    FlujoResponseDTO flujoAplicable(Integer idTipoCaso, Integer idSubtipo, LocalDate fecha);

    /** Estado del flujo del caso (asignado=false si aún no tiene). */
    FlujoCasoResponseDTO obtenerFlujoCaso(Integer idCaso);

    /** Asigna el flujo de su rama a un caso existente sin flujo. */
    FlujoCasoResponseDTO asignarFlujo(Integer idCaso);

    /** Avanza por una transición del grafo o retrocede (admin/Principal). */
    FlujoCasoResponseDTO cambiarEtapa(Integer idCaso, CambiarEtapaRequestDTO request);

    /** Marca/desmarca un ítem del checklist del flujo del caso. */
    FlujoCasoResponseDTO marcarChecklist(Integer idCaso, Integer idItem,
                                         ChecklistCasoRequestDTO request);

    /** Propuestas de plazo de la etapa actual (vacío si sin flujo). */
    List<FlujoCasoResponseDTO.PropuestaDTO> propuestas(Integer idCaso);

    /** Crea agendas de vencimiento de las propuestas confirmadas. */
    List<AgendaResponseDTO> confirmarPropuestas(Integer idCaso,
                                                ConfirmarPropuestasRequestDTO request);

    /**
     * Al crear un caso: entra a la primera etapa de su flujo y, si hay
     * plazo de caducidad/prescripción con evento HECHO/NOTIFICACION y
     * la fecha viene en el caso, agenda ese vencimiento (única agenda
     * automática). Sin flujo aplicable no hace nada: el caso se crea
     * igual. Sin guardas propias: el llamador ya validó la creación.
     */
    void asignarFlujoAlCrearCaso(Caso caso, Integer idPersonaCreador);
}
