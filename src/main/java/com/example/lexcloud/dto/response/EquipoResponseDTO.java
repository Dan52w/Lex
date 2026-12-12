package com.example.lexcloud.dto.response;

/**
 * Fila del equipo completo de una firma (GET /api/equipo): personal
 * activo con rol ADMINISTRADOR, ABOGADO o SECRETARIA, tenga o no
 * registro de abogado. Espejo de {@link AbogadoResponseDTO} pero por
 * persona (la secretaria no tiene fila en abogados).
 *
 * <p>{@code idAbogado} y {@code tarjetaProfesional} son null si la
 * persona no tiene registro de abogado ACTIVO. {@code correo} viene
 * del login y puede ser null (persona sin credenciales). {@code rol}
 * es el nombre del rol tal como está en la base de datos.
 * {@code idFirma} es la firma efectiva de la persona (la de su
 * abogado activo o {@code personas.id_firma}); va siempre, para que
 * el listado global del súper admin se pueda agrupar.</p>
 */
public record EquipoResponseDTO(
        Integer idPersona,
        String nombre,
        String apellido,
        String rol,
        String correo,
        String telefono,
        Integer idAbogado,
        String tarjetaProfesional,
        Integer idFirma
) {
}
