package com.example.lexcloud.dto.request;

/**
 * Duplicar una plantilla visible (V14): {@code alcance} destino
 * opcional ({@code GLOBAL}/{@code FIRMA}/{@code PERSONAL}), validado
 * contra el rol igual que al crear. Null = defecto según rol:
 * administrador → su firma, abogado/secretaría → personal propia,
 * súper admin → el mismo alcance del original.
 */
public record DuplicarPlantillaRequestDTO(String alcance) {
}
