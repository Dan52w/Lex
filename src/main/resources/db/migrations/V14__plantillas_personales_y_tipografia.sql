-- ============================================================================
-- V14__plantillas_personales_y_tipografia.sql
-- Plantillas personales por abogado y tipografía configurable
-- (11-dic-2026, pedido de Daniel tras probar V13):
--
--   1. Alcance PERSONAL: id_persona no nulo (id_firma NULL) = plantilla
--      privada de esa persona; solo ella la ve, la edita y genera con
--      ella (el súper admin ve todas, como hasta ahora). Alcances:
--        global   = id_firma NULL  e id_persona NULL
--        firma    = id_firma dado  e id_persona NULL
--        personal = id_persona dado e id_firma NULL
--   2. Tipografía por plantilla: fuente (lista blanca validada en el
--      servicio) y tamano_fuente 9-16; el .docx generado las aplica al
--      título y al cuerpo. Las plantillas existentes quedan en el
--      Calibri 11 de siempre.
--   3. Índices únicos parciales por alcance: se rehacen los de V13
--      (el global ahora exige también id_persona NULL, si no una
--      personal chocaría con la global del mismo nombre) y se añade
--      el personal. Sin pérdida de datos: solo cambian los índices.
--
-- Idempotente (IF NOT EXISTS / DROP INDEX IF EXISTS), igual que
-- V8/V12/V13, para reintentar sin error si falla a mitad.
-- ============================================================================

ALTER TABLE plantillas_documento
    ADD COLUMN IF NOT EXISTS id_persona INTEGER
        REFERENCES personas(id) ON DELETE CASCADE;
-- CASCADE como id_firma en V13: si la persona se borra físicamente,
-- sus plantillas personales no tienen sentido (el borrado habitual de
-- personas es lógico; es solo la red de seguridad referencial).

ALTER TABLE plantillas_documento
    ADD COLUMN IF NOT EXISTS fuente VARCHAR(60) NOT NULL DEFAULT 'Calibri';
ALTER TABLE plantillas_documento
    ADD COLUMN IF NOT EXISTS tamano_fuente INTEGER NOT NULL DEFAULT 11;

-- Rango de tamaño también en BD (el servicio valida con 400 antes).
-- Sin CHECK de fuente: la lista blanca vive en el servicio, para poder
-- ampliarla sin migración (mismo criterio que V12 con sus ventanas).
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint
        WHERE conname = 'chk_plantillas_tamano_fuente'
    ) THEN
        ALTER TABLE plantillas_documento
            ADD CONSTRAINT chk_plantillas_tamano_fuente
            CHECK (tamano_fuente BETWEEN 9 AND 16);
    END IF;
END $$;

-- Unicidad de nombre por alcance (la misma plantilla «Poder especial»
-- puede existir global, en una firma y en el cajón personal de cada
-- abogado, pero no dos veces en el mismo alcance).
DROP INDEX IF EXISTS uq_plantillas_global_nombre;
CREATE UNIQUE INDEX IF NOT EXISTS uq_plantillas_global_nombre
    ON plantillas_documento (nombre)
    WHERE id_firma IS NULL AND id_persona IS NULL;
DROP INDEX IF EXISTS uq_plantillas_firma_nombre;
CREATE UNIQUE INDEX IF NOT EXISTS uq_plantillas_firma_nombre
    ON plantillas_documento (id_firma, nombre)
    WHERE id_persona IS NULL AND id_firma IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_plantillas_personal_nombre
    ON plantillas_documento (id_persona, nombre)
    WHERE id_persona IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_plantillas_documento_persona
    ON plantillas_documento (id_persona);
