package com.example.lexcloud.service;

import com.example.lexcloud.dto.request.AplicarCasosApoyoRequestDTO;
import com.example.lexcloud.dto.request.AsignacionApoyoRequestDTO;
import com.example.lexcloud.dto.response.AplicarCasosApoyoResponseDTO;
import com.example.lexcloud.dto.response.AsignacionApoyoResponseDTO;

import java.util.List;

/**
 * Asignaciones de apoyo (V15): una secretaria o un abogado aprendiz
 * apoya a un abogado de su firma. El administrador crea la asignación;
 * el abogado destino decide a qué casos darle acceso
 * ({@link #aplicarCasos}), lo que crea vínculos AUTORIZADO tipo 'Apoyo'
 * con los permisos indicados. Desactivar la asignación NO quita los
 * vínculos ya creados.
 */
public interface AsignacionApoyoService {

    /**
     * Crea la asignación. Solo ADMINISTRADOR de la firma del abogado
     * destino (o SUPER_ADMIN). Apoyo SECRETARIA o ABOGADO activo de la
     * misma firma; destino ABOGADO activo; nadie se asigna a sí mismo;
     * duplicada activa = 409. Notifica en app a ambos y audita
     * (fail-closed).
     */
    AsignacionApoyoResponseDTO crear(AsignacionApoyoRequestDTO request);

    /**
     * Desactiva la asignación (activo=false). Solo admin de la firma o
     * súper admin. NO quita los vínculos ya creados. Ya desactivada =
     * 409. Notifica a ambos y audita (fail-closed).
     */
    void desactivar(Integer id);

    /**
     * Alcance por rol: admin, las de su firma; abogado destino o persona
     * de apoyo, las suyas; súper admin, todas (o las de {@code idFirma}
     * si viene). Incluye activas e inactivas (historial).
     */
    List<AsignacionApoyoResponseDTO> listar(Integer idFirma);

    /**
     * Aplica la asignación a los casos del abogado destino según el
     * alcance (TODOS / ACTIVOS / NINGUNO). Solo el abogado destino o un
     * admin de la firma. Crea vínculos AUTORIZADO tipo 'Apoyo' donde la
     * persona de apoyo no tenga ya un vínculo con el caso (no pisa
     * existentes ni su estado). Idempotente. Asignación inactiva = 400.
     * Notifica a la persona de apoyo con el resultado y audita.
     */
    AplicarCasosApoyoResponseDTO aplicarCasos(Integer id, AplicarCasosApoyoRequestDTO request);
}
