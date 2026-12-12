package com.example.lexcloud.entidades;

/** Tipo de transición entre etapas de un flujo (V16, grafo con ramas). */
public enum TipoTransicion {
    SIGUIENTE,
    SALIDA_ANTICIPADA,
    /** El proceso se convierte en otro trámite (monitorio → verbal sumario). */
    CONVERSION
}
