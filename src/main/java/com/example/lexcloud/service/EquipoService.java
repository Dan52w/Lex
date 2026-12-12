package com.example.lexcloud.service;

import com.example.lexcloud.dto.response.EquipoResponseDTO;

import java.util.List;

/**
 * Equipo completo de una firma (GET /api/equipo): personal activo
 * con rol ADMINISTRADOR, ABOGADO o SECRETARIA, tenga o no registro
 * de abogado. Complementa {@code GET /api/abogados}, que solo lista
 * abogados y deja fuera a la secretaria.
 *
 * <p>Alcance: el personal de una firma ve SOLO su firma. El súper
 * admin (y el admin bootstrap sin firma, legado) sin {@code idFirma}
 * ve el personal de TODAS las firmas, con {@code idFirma} en cada
 * fila; con {@code idFirma} ve solo esa. Pedir otra firma siendo
 * personal de una firma es 403 ({@code verificarMismaFirma}, mismo
 * criterio que el resto de listados por firma). Rol CLIENTE: 403.</p>
 */
public interface EquipoService {

    /**
     * @param idFirmaSolicitada firma pedida por query (opcional; ver
     *                          alcance en el javadoc de la interfaz)
     */
    List<EquipoResponseDTO> listarEquipo(Integer idFirmaSolicitada, int page, int size);
}
