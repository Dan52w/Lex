package com.example.lexcloud.service;

import com.example.lexcloud.dto.request.ConfiguracionFlujosRequestDTO;
import com.example.lexcloud.dto.request.DuplicarFlujoRequestDTO;
import com.example.lexcloud.dto.request.EditarFlujoRequestDTO;
import com.example.lexcloud.dto.response.ConfiguracionFlujosResponseDTO;
import com.example.lexcloud.dto.response.FlujoDetalleResponseDTO;
import com.example.lexcloud.dto.response.FlujoResumenResponseDTO;

import java.util.List;

/**
 * Editor de flujo de la firma (flujos fase 3) e interruptor de plazos
 * automáticos (fase 2). Solo ADMINISTRADOR de la firma o SUPER_ADMIN:
 * abogado/secretaria reciben 403, la copia de otra firma 404 neutro y
 * el flujo global no se edita ni se desactiva (403: se duplica a la
 * firma y se edita la copia). La resolución al crear un caso ya
 * prefiere la copia activa de la firma sobre el global (V16); los
 * casos en curso conservan el flujo que traían.
 */
public interface FlujoEditorService {

    /** Interruptor de plazos automáticos de mi firma (súper admin: ?idFirma=). */
    ConfiguracionFlujosResponseDTO obtenerConfiguracion(Integer idFirma);

    /** Cambia el interruptor (admin de la firma; súper admin con idFirma). */
    ConfiguracionFlujosResponseDTO actualizarConfiguracion(
            ConfiguracionFlujosRequestDTO request);

    /** Globales + copias de mi firma (súper admin: todas). Filtro opcional por rama. */
    List<FlujoResumenResponseDTO> listarFlujos(Integer idTipoCaso);

    /** Detalle completo (etapas, checklist, plazos, transiciones). */
    FlujoDetalleResponseDTO obtenerFlujo(Integer idFlujo);

    /** Copia profunda de un flujo global a la firma (409 si ya hay copia activa). */
    FlujoDetalleResponseDTO duplicarFlujo(Integer idFlujo,
                                          DuplicarFlujoRequestDTO request);

    /** Edita la copia propia (reemplazo completo validado). Global: 403. */
    FlujoDetalleResponseDTO editarFlujo(Integer idFlujo,
                                        EditarFlujoRequestDTO request);

    /** Desactiva la copia propia (los casos nuevos vuelven al global). */
    void desactivarFlujo(Integer idFlujo);
}
