package com.example.lexcloud.dto.response;

/**
 * Resultado de la asignación de un caso a un abogado por distrito
 * judicial (Fase 2B-1, {@code POST /api/casos/{id}/asignar-por-distrito}).
 *
 * <p>El endpoint siempre responde 200 cuando el intento se procesó,
 * también sin disponibilidad: "no hay abogado disponible" no es un error
 * del cliente, es el resultado que dispara la alerta en app a los
 * administradores de la firma. Los errores (400/403/404/409) quedan para
 * los problemas previos al intento (caso sin distrito, inactivo o en
 * estado terminal, sin acceso, sin cliente asociado).</p>
 */
public record AsignacionDistritoResponseDTO(
        /** Caso al que se intentó asignar abogado. */
        Integer idCaso,
        /** Distrito judicial usado para la asignación (el del caso). */
        String distritoJudicial,
        /** Verdadero si el caso quedó con un abogado asignado por distrito. */
        boolean asignado,
        /** Abogado elegido, o null si no hubo disponibilidad. */
        Integer idAbogado,
        /** Persona del abogado elegido, o null si no hubo disponibilidad. */
        Integer idPersonaAbogado,
        /** Nombre completo del abogado elegido, o null si no hubo disponibilidad. */
        String nombreAbogado,
        /** Casos abiertos (vínculo AUTORIZADO) que ya llevaba el abogado elegido; 0 si no hubo. */
        long casosAbiertosAbogado,
        /**
         * Verdadero si el abogado elegido ya tenía un vínculo PENDIENTE con
         * el caso y la asignación lo autorizó en su sitio (no se creó un
         * vínculo nuevo). Falso cuando se creó el vínculo o no hubo
         * asignación.
         */
        boolean yaVinculado,
        /** Mensaje legible del resultado (asignado o motivo de la falta de disponibilidad). */
        String mensaje) {
}
