package com.example.lexcloud.exception;

/**
 * Demasiados intentos (429) por bloqueo temporal de cuenta en el login
 * (fusión Fase 1A, B7). La lanza {@code AuthController.login} cuando la
 * cuenta acumula 5 fallos en 15 minutos; {@code GlobalExceptionHandler}
 * la traduce a 429 con el mismo formato {@code ErrorResponse} y header
 * {@code Retry-After} que el filtro por IP.
 */
public class DemasiadosIntentosException extends RuntimeException {

    /** Segundos hasta que el bloqueo vence (para el header Retry-After). */
    private final long retryAfterSegundos;

    public DemasiadosIntentosException(String message, long retryAfterSegundos) {
        super(message);
        this.retryAfterSegundos = retryAfterSegundos;
    }

    public long getRetryAfterSegundos() {
        return retryAfterSegundos;
    }
}
