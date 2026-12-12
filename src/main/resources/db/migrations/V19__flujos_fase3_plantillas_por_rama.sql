-- ============================================================================
-- V19__flujos_fase3_plantillas_por_rama.sql
-- Flujos por rama, FASE 3 (12-dic-2026), parte de esquema:
--   Plantillas de documento etiquetadas por rama (id_tipo_caso nullable:
--   NULL = sirve para todas las ramas). Al generar desde un caso, las de
--   su rama se ofrecen primero con recomendada=true; el filtro
--   ?idTipoCaso= lista solo las de esa rama.
--
-- El editor de flujo de la firma (duplicar el global, editar la copia,
-- desactivarla) no necesita esquema nuevo: flujos_rama.id_firma ya existe
-- desde V16 y la resolución ya prefiere la copia activa de la firma sobre
-- el global. Solo se añade un índice para el listado del editor.
--
-- Etiquetado de las globales sembradas en V13, sin duplicar ninguna:
--   - «Poder especial»: todas las ramas (NULL).
--   - «Derecho de petición»: Administrativo (solo cabe una rama; tutela
--     queda sin etiqueta específica y la plantilla sigue visible para
--     generar en cualquier caso, solo deja de ser "recomendada" fuera de
--     administrativo).
--   - «Cuenta de cobro de honorarios»: NULL.
--   - «Contrato de prestación de servicios profesionales»: NULL.
-- Solo se tocan plantillas GLOBALES (id_firma e id_persona NULL) que aún
-- no tengan etiqueta: reintentar la migración no pisa etiquetas puestas
-- a mano después.
--
-- Todo IDEMPOTENTE, igual que V13/V16/V18.
-- ============================================================================

ALTER TABLE plantillas_documento ADD COLUMN IF NOT EXISTS id_tipo_caso
    INTEGER REFERENCES tipo_casos(id) ON DELETE SET NULL;

CREATE INDEX IF NOT EXISTS idx_plantillas_tipo_caso
    ON plantillas_documento (id_tipo_caso)
    WHERE id_tipo_caso IS NOT NULL;

-- Listado del editor de flujos: globales + copias de una firma.
CREATE INDEX IF NOT EXISTS idx_flujos_firma_activo
    ON flujos_rama (id_firma, activo);

-- Derecho de petición -> Administrativo (por nombre, solo globales sin
-- etiqueta). Poder, cuenta de cobro y contrato quedan en NULL a propósito:
-- no hay UPDATE para ellos porque NULL ya significa "todas las ramas".
UPDATE plantillas_documento p
SET id_tipo_caso = t.id
FROM tipo_casos t
WHERE t.nombre = 'Administrativo'
  AND p.id_firma IS NULL
  AND p.id_persona IS NULL
  AND p.id_tipo_caso IS NULL
  AND LOWER(p.nombre) LIKE '%derecho de petici%';
