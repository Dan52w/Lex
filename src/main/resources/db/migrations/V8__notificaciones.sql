-- ============================================================================
-- V8__notificaciones.sql
-- Fase 2A-2 — Notificaciones en app + enlaces firmados de descarga.
--
-- Contenido:
--   1. Tabla notificaciones (bandeja en app por persona: tipo, título,
--      mensaje, caso opcional, leída, creada_en).
--   2. Tabla tokens_descarga_documento (enlaces firmados de descarga
--      mediados por el backend: hash del token, documento, emisor,
--      expiración corta, un solo uso).
--
-- Todo es IDEMPOTENTE (CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT
-- EXISTS) para que la migración pueda reintentarse sin error si falla a
-- mitad, igual que V2, V5 y V6.
--
-- APLICACIÓN MANUAL: Flyway no migra en el PC de Daniel (no hay
-- flyway_schema_history pese a la configuración correcta), así que esta V8
-- se aplica a mano en pgAdmin, igual que V1–V6. NO editar V1–V6.
--
-- NOTA DE ALCANCE (8-dic-2026): WhatsApp Business y correo quedan FUERA
-- de este lote por decisión de alcance. Las notificaciones de esta fase
-- son SOLO en app; el correo queda como trabajo futuro aparte (tal vez
-- verificación de usuarios). No hay ninguna tabla ni código de
-- notificadores externos en esta migración.
-- ============================================================================

CREATE TABLE IF NOT EXISTS notificaciones (
    id SERIAL PRIMARY KEY,
    -- Destinatario: la persona que ve la notificación en su bandeja.
    -- ON DELETE CASCADE: la bandeja es personal; si la persona se borra
    -- físicamente, sus notificaciones no tienen sentido (el borrado
    -- habitual es lógico, activo = false, y no toca esta tabla).
    id_persona INTEGER NOT NULL REFERENCES personas(id) ON DELETE CASCADE,
    -- Tipo de evento. Valores que emite el código (ver
    -- NotificacionService): DOCUMENTO_SUBIDO, CAMBIO_ESTADO_CASO y
    -- ASIGNACION_DISTRITO (este último lo emitirá el agente de asignación
    -- por distrito, Fase 2A-3; esta migración ya lo admite). Sin CHECK:
    -- el servicio valida el tipo en código.
    tipo VARCHAR(50) NOT NULL,
    titulo VARCHAR(200) NOT NULL,
    mensaje TEXT NOT NULL,
    -- Caso relacionado, si el evento es de un caso. Nullable: no todos los
    -- tipos futuros tienen por qué referirse a un caso. SET NULL conserva
    -- la notificación aunque el caso se borre físicamente.
    id_caso INTEGER REFERENCES casos(id) ON DELETE SET NULL,
    leida BOOLEAN NOT NULL DEFAULT FALSE,
    creada_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
-- Bandeja de una persona, no leídas primero (la consulta ordena por
-- creada_en DESC; el índice cubre el filtro por persona + leída).
CREATE INDEX IF NOT EXISTS idx_notificaciones_persona_leida
    ON notificaciones(id_persona, leida, creada_en DESC);
CREATE INDEX IF NOT EXISTS idx_notificaciones_caso
    ON notificaciones(id_caso);

CREATE TABLE IF NOT EXISTS tokens_descarga_documento (
    id SERIAL PRIMARY KEY,
    -- SHA-256 en hexadecimal del token (43 caracteres en base64url, 32
    -- bytes aleatorios). UNIQUE: el token solo se puede canjear una vez;
    -- el segundo intento no encuentra fila usable. El token en claro
    -- NUNCA se guarda ni se registra en log: solo su hash.
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    -- Documento que el enlace permite descargar. CASCADE: si el documento
    -- se borra, sus enlaces mueren con él.
    id_documento INTEGER NOT NULL REFERENCES documentos(id) ON DELETE CASCADE,
    -- Quién generó el enlace (el usuario autenticado que pidió el enlace).
    -- SET NULL conserva el registro del token aunque la persona ya no
    -- exista; el canje exige además que la persona exista y esté activa.
    id_persona INTEGER REFERENCES personas(id) ON DELETE SET NULL,
    -- Expiración corta (10 minutos desde la creación, ver
    -- EnlaceDescargaService.MINUTOS_VALIDEZ). Pasada ella, el canje es
    -- 404 y la fila se puede purgar.
    expira_en TIMESTAMP NOT NULL,
    -- Momento del canje. NULL = sin usar; con valor = ya consumido y no
    -- se puede volver a canjear.
    usado_en TIMESTAMP,
    creado_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
-- Purga oportunista de enlaces vencidos (la hace EnlaceDescargaService en
-- cada generación/canje; no hay scheduler en el proyecto).
CREATE INDEX IF NOT EXISTS idx_tokens_descarga_expira_en
    ON tokens_descarga_documento(expira_en);
