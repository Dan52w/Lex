package com.example.lexcloud.dto.response;

import java.time.LocalDateTime;

/**
 * Plantilla de documento (V13; alcance personal y tipografía en V14).
 * {@code alcance} es {@code GLOBAL}, {@code FIRMA} o {@code PERSONAL}
 * para pintar la insignia sin deducirlo de los ids; {@code idFirma}/
 * {@code nombreFirma} solo vienen en las de firma e {@code idPersona}
 * solo en las personales. {@code fuente} y {@code tamanoFuente} son la
 * tipografía con la que se genera el .docx. {@code idTipoCaso}/
 * {@code nombreRama} (V19) etiquetan la rama sugerida (null = todas) y
 * {@code recomendada} es true cuando se lista con {@code ?idCaso=} y la
 * plantilla es de la rama de ese caso.
 */
public record PlantillaResponseDTO(Integer id,
                                   String nombre,
                                   String descripcion,
                                   String contenido,
                                   Integer idFirma,
                                   String nombreFirma,
                                   boolean esGlobal,
                                   Boolean activo,
                                   LocalDateTime creadaEn,
                                   LocalDateTime actualizadaEn,
                                   Integer idPersona,
                                   String alcance,
                                   String fuente,
                                   Integer tamanoFuente,
                                   Integer idTipoCaso,
                                   String nombreRama,
                                   Boolean recomendada) {
}
