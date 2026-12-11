package com.example.lexcloud.service;

import com.example.lexcloud.dto.request.PerfilUpdateRequestDTO;
import com.example.lexcloud.dto.response.PerfilResponseDTO;

/**
 * Perfil propio del usuario autenticado.
 *
 * <p>Ambas operaciones actúan SOLO sobre la persona del token: el id no
 * viene ni de la ruta ni del cuerpo, así que es imposible editar el
 * perfil de otra persona por esta vía. La actualización aplica la lista
 * blanca de {@link PerfilUpdateRequestDTO} (nombre, apellido, teléfono);
 * contraseña, correo, rol, firma, activo y documento quedan fuera.</p>
 */
public interface PerfilService {

    /** Perfil de la persona del token, para poblar la pantalla. */
    PerfilResponseDTO obtenerPerfil();

    /**
     * Actualiza nombre, apellido y teléfono de la persona del token y
     * devuelve el perfil ya actualizado. Queda auditado (fail-closed).
     */
    PerfilResponseDTO actualizarPerfil(PerfilUpdateRequestDTO request);
}
