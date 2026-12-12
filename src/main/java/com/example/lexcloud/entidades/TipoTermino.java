package com.example.lexcloud.entidades;

/**
 * Tipo de término de un plazo de etapa (V16). No todos los términos
 * colombianos corren igual: tutela y penal con detenidos no descuentan
 * vacancia, los meses/años son calendario y las horas son corridas.
 */
public enum TipoTermino {
    /** Días hábiles: salta fines de semana, festivos y vacancia judicial. */
    HABIL,
    /** Días hábiles sin descontar vacancia (tutela, penal). */
    HABIL_SIN_VACANCIA,
    /** Días calendario corridos. */
    CALENDARIO,
    /** Meses calendario (mismo día; si inhábil, hábil siguiente). */
    MESES,
    /** Años calendario (mismo día; si inhábil, hábil siguiente). */
    ANOS,
    /** Horas corridas (36 h captura, 48 h tutela, 4 h medida de protección). */
    HORAS
}
