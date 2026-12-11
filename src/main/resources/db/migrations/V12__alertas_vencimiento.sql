-- ============================================================================
-- V12__alertas_vencimiento.sql
-- Control de alertas de vencimientos (11-dic-2026): que no se pase un plazo.
--
-- Contenido:
--   1. Tabla alertas_vencimiento: registro de cada alerta de agenda ya
--      generada (agenda + destinatario + ventana + fecha de la agenda).
--      Es la deduplicación: la restricción UNIQUE hace que cada alerta se
--      genere UNA sola vez aunque la revisión corra cada hora, al abrir la
--      campana o tras un reinicio del proceso. Incluir fecha_agenda en la
--      clave permite alertas nuevas si la agenda se reprograma a otra
--      fecha (la alerta de la fecha vieja ya enviada no se repite ni se
--      borra; simplemente deja de aplicar).
--
-- La notificación visible vive en notificaciones (V8) con tipo
-- VENCIMIENTO_AGENDA; id_notificacion enlaza a ella para trazabilidad
-- (SET NULL si la notificación se borra físicamente).
--
-- Todo es IDEMPOTENTE (CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT
-- EXISTS), igual que V8, para reintentar sin error si falla a mitad.
-- ============================================================================

CREATE TABLE IF NOT EXISTS alertas_vencimiento (
    id SERIAL PRIMARY KEY,
    -- Agenda que vence. CASCADE: si la agenda se borra físicamente, sus
    -- alertas no tienen sentido (el borrado habitual es lógico,
    -- agendas.activa = false, y no toca esta tabla; la revisión solo
    -- mira agendas activas).
    id_agenda INTEGER NOT NULL REFERENCES agendas(id) ON DELETE CASCADE,
    -- Destinatario de la alerta (persona, igual que notificaciones).
    id_persona INTEGER NOT NULL REFERENCES personas(id) ON DELETE CASCADE,
    -- Ventana de aviso: TRES_DIAS, UN_DIA o MISMO_DIA (ver
    -- VentanaAlerta en el código). Sin CHECK: el servicio valida.
    ventana VARCHAR(20) NOT NULL,
    -- Fecha/hora de la agenda al momento de alertar (snapshot). Forma
    -- parte de la clave única: reprogramar la agenda genera alertas
    -- nuevas para la fecha nueva.
    fecha_agenda TIMESTAMP NOT NULL,
    -- Notificación creada en la bandeja (V8). Nullable: se rellena tras
    -- crearla; SET NULL la conserva si la notificación se borra.
    id_notificacion INTEGER REFERENCES notificaciones(id) ON DELETE SET NULL,
    creada_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_alertas_vencimiento_unica
        UNIQUE (id_agenda, id_persona, ventana, fecha_agenda)
);
-- La revisión busca por agenda al reclamar; el índice de la UNIQUE ya
-- cubre ese prefijo. Este cubre la limpieza/trazabilidad por persona.
CREATE INDEX IF NOT EXISTS idx_alertas_vencimiento_persona
    ON alertas_vencimiento(id_persona);
