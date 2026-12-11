package com.example.lexcloud.service;

import com.example.lexcloud.dto.request.PlantillaRequestDTO;
import com.example.lexcloud.dto.response.DocumentoResponseDTO;
import com.example.lexcloud.dto.response.PlantillaResponseDTO;

import java.util.List;

/**
 * Plantillas de documento y generación de documentos desde un caso
 * (V13, 11-dic-2026).
 *
 * <p>Alcance: plantilla global ({@code id_firma} NULL, visible para
 * todas las firmas, gestionada solo por el súper admin) o de una firma
 * (visible solo para ella, gestionada por su administrador). El
 * abogado lista y genera; el CLIENTE no entra (403, guarda G1).</p>
 */
public interface PlantillaService {

    /** Globales + las de mi firma (súper admin: todas). Incluye inactivas. */
    List<PlantillaResponseDTO> listar();

    /** Una plantilla visible para mí; otra firma o inexistente: 404 neutro. */
    PlantillaResponseDTO buscarPorId(Integer id);

    /** Crear (solo admin; el alcance lo decide el rol, ver DTO). */
    PlantillaResponseDTO crear(PlantillaRequestDTO request);

    /** Actualizar (solo admin con alcance sobre la plantilla). */
    PlantillaResponseDTO actualizar(Integer id, PlantillaRequestDTO request);

    /** Desactivación lógica (solo admin con alcance). */
    void desactivar(Integer id);

    /**
     * Duplica una plantilla visible (global o de la propia firma) como
     * plantilla editable de la firma del administrador, con nombre
     * «&lt;nombre&gt; (copia)» (sufijo numérico si choca), activa y con la
     * descripción heredada. Solo ADMINISTRADOR (y SUPER_ADMIN, que al no
     * tener firma copia en el mismo alcance del original); ABOGADO y
     * CLIENTE reciben 403 y una plantilla no visible, 404 neutro. Así el
     * admin de cada firma puede ajustar una global sin tocar la global.
     */
    PlantillaResponseDTO duplicar(Integer id);

    /**
     * Genera el .docx de la plantilla relleno con los datos del caso,
     * lo guarda como documento del caso y devuelve su registro para
     * mostrarlo y descargarlo por la vía existente.
     */
    DocumentoResponseDTO generarDocumento(Integer idCaso, Integer idPlantilla);
}
