package com.example.lexcloud.dto.response;

/**
 * Resultado de aplicar una asignación de apoyo a los casos del abogado
 * (V15): vínculos 'Apoyo' nuevos creados, vínculos 'Apoyo' retirados al
 * bajar el alcance y el alcance elegido por el abogado apoyado.
 */
public record AplicarCasosApoyoResponseDTO(
        int vinculados,
        int retirados,
        String alcance) {
}
