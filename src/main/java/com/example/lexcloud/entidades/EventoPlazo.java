package com.example.lexcloud.entidades;

/** Evento que dispara el conteo de un plazo de etapa (V16). */
public enum EventoPlazo {
    /** Desde que el caso entró a la etapa (caso_flujo.entro_en). */
    ENTRADA_ETAPA,
    /**
     * Desde la notificación registrada en el caso (fecha_notificacion).
     * La notificación electrónica se entiende surtida 2 días hábiles
     * después del envío (Ley 2213/2022 arts. 6-8; CPACA art. 199;
     * Ley 2452 art. 209): la fecha que se guarda en el caso YA es la
     * fecha en que se entiende notificado, con el +2 aplicado por quien
     * la registra. El motor no suma el +2 otra vez.
     */
    NOTIFICACION,
    /** Desde una audiencia (fecha no guardada: propuesta sin fecha). */
    AUDIENCIA,
    /** Desde la ejecutoria (fecha no guardada: propuesta sin fecha). */
    EJECUTORIA,
    /** Desde el hecho (casos.fecha_hecho): caducidad/prescripción. */
    HECHO,
    /** Sin disparador automático: el abogado fija la fecha. */
    MANUAL
}
