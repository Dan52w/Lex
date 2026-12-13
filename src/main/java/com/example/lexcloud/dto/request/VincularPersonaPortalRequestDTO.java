package com.example.lexcloud.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * Vínculo de una ficha de cliente con la persona CLIENTE que inicia
 * sesión en el portal (PUT /api/clientes/{id}/persona-portal,
 * {@code clientes.id_persona}, V10). Solo viaja el id de la persona:
 * la ficha va en la URL y la firma se deriva de la ficha y del token,
 * nunca del cuerpo.
 */
public record VincularPersonaPortalRequestDTO(
        @NotNull(message = "Debe indicar la persona del portal")
        @Positive(message = "La persona del portal debe ser un id válido")
        Integer idPersona) {
}
