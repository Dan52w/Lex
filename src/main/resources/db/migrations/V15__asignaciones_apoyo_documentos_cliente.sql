-- ============================================================================
-- V15__asignaciones_apoyo_documentos_cliente.sql
-- Lote 11-dic-2026 noche (pedido de Daniel):
--
--   1. Asignaciones de apoyo: una secretaria o un abogado aprendiz apoya
--      a un abogado de su firma. El admin crea la asignación; el abogado
--      decide a qué casos darle acceso (todos / solo activos / ninguno),
--      lo que crea vínculos AUTORIZADO tipo 'Apoyo'. Desactivar la
--      asignación NO quita los vínculos ya creados (decisión: se retiran
--      a mano desde el caso, para no cortar acceso sin aviso).
--   2. Permisos por vínculo: puede_editar / puede_documentos /
--      puede_agendar en vinculo_casos. Los vínculos existentes quedan
--      con todo en TRUE (como hoy); el admin o el Principal del caso
--      puede recortarlos para el apoyo.
--   3. Documentos desde el cliente sin caso: archivo temporal con
--      enlace de descarga válido 7 días (token hasheado, reutilizable
--      hasta vencer) y registro en historial_cliente. Vencido el plazo
--      se borran archivo y registro (limpieza oportunista + diaria).
--
-- Idempotente (IF NOT EXISTS), igual que V8/V12/V13/V14.
-- ============================================================================

CREATE TABLE IF NOT EXISTS asignaciones_apoyo (
    id SERIAL PRIMARY KEY,
    -- Persona de apoyo: SECRETARIA o ABOGADO (aprendiz) de la firma.
    id_persona_apoyo INTEGER NOT NULL REFERENCES personas(id) ON DELETE CASCADE,
    -- Abogado apoyado (FK a abogados: debe tener registro de abogado).
    id_abogado INTEGER NOT NULL REFERENCES abogados(id) ON DELETE CASCADE,
    id_firma INTEGER NOT NULL REFERENCES firmas(id),
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    creado_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    desactivado_en TIMESTAMP
);
-- Un par apoyo+abogado solo puede tener UNA asignación activa; el
-- historial de asignaciones desactivadas se conserva.
CREATE UNIQUE INDEX IF NOT EXISTS uq_asignaciones_apoyo_activa
    ON asignaciones_apoyo (id_persona_apoyo, id_abogado)
    WHERE activo = TRUE;
CREATE INDEX IF NOT EXISTS idx_asignaciones_apoyo_firma
    ON asignaciones_apoyo (id_firma, activo);
CREATE INDEX IF NOT EXISTS idx_asignaciones_apoyo_persona
    ON asignaciones_apoyo (id_persona_apoyo, activo);
CREATE INDEX IF NOT EXISTS idx_asignaciones_apoyo_abogado
    ON asignaciones_apoyo (id_abogado, activo);

-- Tipo de vínculo que crea aplicar-casos. 'Principal' no se puede usar
-- (trigger V4 + guarda A8) y 'SIN VÍNCULO' tampoco (guarda M29).
-- 'Apoyo' ya existe en el seed de demo; esta siembra hace que V15 sea
-- autocontenida en una BD sin seed, igual que V9 sembró 'Co-Abogado'.
INSERT INTO vinculos (nombre) VALUES ('Apoyo')
ON CONFLICT (nombre) DO NOTHING;

-- Permisos por vínculo. DEFAULT TRUE: nadie pierde acceso al migrar.
ALTER TABLE vinculo_casos
    ADD COLUMN IF NOT EXISTS puede_editar BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE vinculo_casos
    ADD COLUMN IF NOT EXISTS puede_documentos BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE vinculo_casos
    ADD COLUMN IF NOT EXISTS puede_agendar BOOLEAN NOT NULL DEFAULT TRUE;

CREATE TABLE IF NOT EXISTS documentos_cliente (
    id SERIAL PRIMARY KEY,
    id_cliente INTEGER NOT NULL REFERENCES clientes(id) ON DELETE CASCADE,
    -- Quién lo generó. SET NULL conserva el registro si la persona
    -- desaparece físicamente (el borrado habitual es lógico).
    id_persona INTEGER REFERENCES personas(id) ON DELETE SET NULL,
    id_plantilla INTEGER REFERENCES plantillas_documento(id) ON DELETE SET NULL,
    nombre VARCHAR(255) NOT NULL,
    -- Ruta en storage del archivo temporal; NULL tras la limpieza.
    ruta_storage TEXT,
    -- SHA-256 hex del token de descarga (el token en claro nunca se
    -- guarda). Se regenera al listar para personal de la firma.
    token_hash VARCHAR(64) UNIQUE,
    expira_en TIMESTAMP NOT NULL,
    creado_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    eliminado_en TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_documentos_cliente_cliente
    ON documentos_cliente (id_cliente, eliminado_en);
CREATE INDEX IF NOT EXISTS idx_documentos_cliente_expira
    ON documentos_cliente (expira_en)
    WHERE eliminado_en IS NULL;

CREATE TABLE IF NOT EXISTS historial_cliente (
    id SERIAL PRIMARY KEY,
    id_cliente INTEGER NOT NULL REFERENCES clientes(id) ON DELETE CASCADE,
    id_persona INTEGER REFERENCES personas(id) ON DELETE SET NULL,
    descripcion TEXT NOT NULL,
    creado_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_historial_cliente_cliente
    ON historial_cliente (id_cliente, creado_en DESC);
