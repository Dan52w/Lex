package com.example.lexcloud.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Autoedición del perfil propio (PUT /api/auth/me/perfil).
 *
 * <p>Lista blanca estricta: SOLO nombre, apellido y teléfono. No existen
 * campos para contraseña, correo, rol, firma, activo ni documento de
 * identidad, así que aunque el JSON los traiga no hay dónde mapearlos;
 * {@code ignoreUnknown} los descarta en silencio (sin oráculo: la
 * respuesta es la misma vengan o no). La contraseña en particular queda
 * fuera por decisión de producto: en la demo pública nadie debe poder
 * cambiar la contraseña de las cuentas de prueba, y en general el cambio
 * de contraseña exige su propio flujo con verificación, no este.</p>
 *
 * <p>Los límites y mensajes siguen el criterio de
 * {@link PersonaRequestDTO} (nombre/apellido 150, teléfono 20).</p>
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PerfilUpdateRequestDTO(
        @NotBlank(message = "El nombre no puede ir vacío")
        @Size(max = 150, message = "El nombre no debe superar los 150 caracteres")
        String nombre,
        @NotBlank(message = "El apellido no puede ir vacío")
        @Size(max = 150, message = "El apellido no debe superar los 150 caracteres")
        String apellido,
        @NotBlank(message = "El teléfono no puede ir vacío")
        @Size(max = 20, message = "El teléfono no debe superar los 20 caracteres")
        String telefono
) {
}
