package com.example.lexcloud.service;

import com.example.lexcloud.dto.request.PlantillaRequestDTO;
import com.example.lexcloud.dto.response.DocumentoResponseDTO;
import com.example.lexcloud.dto.response.PlantillaResponseDTO;

import java.util.List;

/**
 * Plantillas de documento y generación de documentos desde un caso
 * (V13; alcance personal y tipografía en V14, 11-dic-2026).
 *
 * <p>Alcances: global ({@code id_firma} e {@code id_persona} NULL,
 * visible para todas las firmas, gestionada solo por el súper admin),
 * de firma (visible solo para ella, gestionada por su administrador)
 * y personal (visible y editable solo por su dueño; cualquier
 * personal de firma puede tener las suyas). El CLIENTE no entra (403,
 * guarda G1) y las personales de otro responden 404 neutro.</p>
 */
public interface PlantillaService {

    /**
     * Globales + las de mi firma + mis personales (súper admin: todas).
     * Incluye inactivas. Fase 3 (V19): {@code idTipoCaso} filtra solo
     * las etiquetadas con esa rama; {@code idCaso} marca
     * {@code recomendada=true} en las de la rama del caso y las pone
     * primero (listado para generar desde el caso; guardas de acceso al
     * caso como en documentos). Ambos null = listado histórico.
     */
    List<PlantillaResponseDTO> listar(Integer idTipoCaso, Integer idCaso);

    /** Una plantilla visible para mí; ajena o inexistente: 404 neutro. */
    PlantillaResponseDTO buscarPorId(Integer id);

    /**
     * Crear en el alcance pedido en el DTO, validado contra el rol
     * (GLOBAL solo súper admin, FIRMA administrador, PERSONAL
     * cualquier personal de firma y siempre propia; alcance no
     * permitido = 403). Tipografía de lista blanca, tamaño 9-16.
     */
    PlantillaResponseDTO crear(PlantillaRequestDTO request);

    /**
     * Actualizar una plantilla que gestiono (personal: su dueño; de
     * firma: su administrador; global: súper admin). El alcance no se
     * mueve al editar (400 si lo intentan).
     */
    PlantillaResponseDTO actualizar(Integer id, PlantillaRequestDTO request);

    /** Desactivación lógica (mismo alcance de gestión que editar). */
    void desactivar(Integer id);

    /**
     * Duplica una plantilla visible al alcance destino pedido
     * ({@code alcanceSolicitado} GLOBAL/FIRMA/PERSONAL o null para el
     * defecto según rol: administrador → su firma, abogado/secretaría
     * → personal propia, súper admin → el mismo alcance del original),
     * con nombre «&lt;nombre&gt; (copia)» (sufijo numérico si choca en
     * el destino), activa, descripción y tipografía heredadas. Una
     * plantilla no visible (otra firma, personal de otro) da 404
     * neutro y un destino no permitido para el rol, 403.
     */
    PlantillaResponseDTO duplicar(Integer id, String alcanceSolicitado);

    /**
     * Genera el .docx de la plantilla relleno con los datos del caso,
     * lo guarda como documento del caso y devuelve su registro para
     * mostrarlo y descargarlo por la vía existente. La plantilla debe
     * ser global, de la firma del caso o personal de quien genera.
     */
    DocumentoResponseDTO generarDocumento(Integer idCaso, Integer idPlantilla);
}
