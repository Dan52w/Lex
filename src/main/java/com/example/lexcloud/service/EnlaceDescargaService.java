package com.example.lexcloud.service;

import java.time.LocalDateTime;

/**
 * Enlaces firmados de descarga de documentos (Fase 2A-2, migración V8).
 *
 * <p>El enlace lo genera un usuario autenticado CON acceso al documento
 * ({@code POST /api/documentos/{id}/enlace}) y se canjea sin Bearer en
 * {@code GET /api/documentos/descargar?token=...}. El token es la
 * credencial: aleatorio (32 bytes), de un solo uso y con expiración corta
 * ({@link #MINUTOS_VALIDEZ} minutos). El token en claro nunca se guarda
 * ni se registra en log: solo su hash SHA-256.</p>
 *
 * <p>La descarga sigue mediada por el backend (el archivo se trae de
 * Supabase con la clave del servidor y se sirve con
 * {@code Content-Disposition: attachment}, como la descarga con Bearer):
 * la URL firmada NO es una URL directa de Supabase y no expone el
 * bucket. La auditoría de la descarga es la misma
 * ({@code DOCUMENTO_DESCARGADO}, Fase 1): el controlador la registra en
 * ambas vías.</p>
 *
 * <p><b>Límite conocido:</b> el enlace firmado resuelve el acceso y la
 * expiración, pero los bytes siguen viniendo de Supabase Storage. Si el
 * bucket está muerto o la clave ya no tiene acceso, la descarga falla
 * igual que la descarga con Bearer de hoy (mismo error, sin regresión).
 * Ver la nota de la fase para lo que Daniel debe verificar del bucket.</p>
 */
public interface EnlaceDescargaService {

    /** Minutos de validez de un enlace desde su creación (expiración corta). */
    int MINUTOS_VALIDEZ = 10;

    /** Enlace recién generado: el token en claro (solo existe aquí) y su expiración. */
    record EnlaceGenerado(String token, LocalDateTime expiraEn) {
    }

    /** Datos que el controlador necesita para servir la descarga canjeada. */
    record DescargaAutorizada(Integer idDocumento, String direccion,
                              String nombre, Integer idCaso, Integer idPersonaEmisor) {
    }

    /**
     * Genera un enlace firmado para un documento.
     *
     * <p>Verifica acceso al caso del documento con
     * {@code ContextoSeguridad} (sin acceso: 404 neutro, igual que la
     * descarga con Bearer) y audita la creación
     * ({@code ENLACE_DESCARGA_CREADO}, fail-closed: si la auditoría
     * falla, no se emite el enlace). El detalle de auditoría nunca lleva
     * el token.</p>
     *
     * @param idDocumento documento a compartir
     * @return el token en claro y su expiración (el controlador construye la URL)
     */
    EnlaceGenerado generarEnlace(Integer idDocumento);

    /**
     * Canjea un token: valida que exista, no esté usado ni expirado, y
     * que la persona que lo generó siga existiendo y activa; luego lo
     * marca como usado (un solo uso) y devuelve los datos del documento.
     *
     * <p>El marcado como usado es ATÓMICO (UPDATE condicional en una
     * sola sentencia, G-E): dos canjes concurrentes del mismo token no
     * pueden prosperar los dos.</p>
     *
     * <p>Un token ausente, inválido, usado, expirado o de una persona
     * desactivada responde {@code EntityNotFoundException} ("Recurso no
     * encontrado", 404): las situaciones son indistinguibles a propósito,
     * para no dar un oráculo de qué tokens existen.</p>
     *
     * <p>El canje se confirma en su propia transacción ANTES de que el
     * controlador cargue el archivo y audite la descarga: si la auditoría
     * fallara después (fail-closed, no se entrega el archivo), el token
     * ya estaría consumido y habría que generar otro enlace. Es el lado
     * seguro: un enlace nunca se puede reutilizar.</p>
     *
     * @param token token en claro, tal como vino en la URL
     * @return los datos del documento que el enlace permite descargar
     */
    DescargaAutorizada consumirToken(String token);
}
