package com.example.lexcloud.dto.response;

/**
 * Perfil del usuario autenticado (GET/PUT /api/auth/me/perfil).
 *
 * <p>Mezcla campos editables por el propio usuario (nombre, apellido,
 * teléfono) con datos de solo lectura para mostrar en la pantalla de
 * perfil (correo, cc, nombreRol, firma). Nunca lleva la contraseña ni
 * su hash. {@code nombreFirma} es null cuando la persona no pertenece a
 * una firma (súper admin, cliente sin firma): el front lo muestra como
 * «Sin firma».</p>
 */
public record PerfilResponseDTO(
        Integer personaId,
        String nombre,
        String apellido,
        String telefono,
        String correo,
        String cc,
        String nombreRol,
        Integer idFirma,
        String nombreFirma
) {
}
