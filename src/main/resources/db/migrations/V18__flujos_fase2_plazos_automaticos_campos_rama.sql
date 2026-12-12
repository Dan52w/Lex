-- ============================================================================
-- V18__flujos_fase2_plazos_automaticos_campos_rama.sql
-- Flujos por rama, FASE 2 (12-dic-2026):
--   1. Plazos automáticos: al entrar a una etapa (asignar flujo, avanzar,
--      retroceder o crear el caso) los plazos plantilla calculables se
--      crean como agendas de vencimiento sin confirmación manual, y los
--      de evento NOTIFICACION/AUDIENCIA/EJECUTORIA/HECHO se crean cuando
--      se registra la fecha disparador en el caso. Interruptor por firma
--      (firmas.crear_plazos_automaticos, defecto TRUE): en FALSE todo
--      sigue como propuestas de la fase 1.
--   2. Campos extra por rama (campos_rama sembrados + caso_campos_extra),
--      usables en plantillas como variables campo.<clave>.
--
-- Sin duplicados: la agenda creada desde un plazo lleva origen='FLUJO' e
-- id_plazo_etapa; un índice único parcial impide dos agendas ACTIVAS del
-- mismo plazo en el mismo caso. Si el abogado desactiva (borra) una
-- agenda de flujo, queda tombstone en plazos_flujo_descartados y el plazo
-- no resucita solo (confirmarlo a mano sí lo revive, quitando el
-- tombstone: es decisión explícita).
--
-- La siembra de campos sigue la investigación contra la norma del
-- 11/12-dic-2026 y NO incluye los 5 puntos no verificados (art. 397A CGP,
-- vía gubernativa Ley 2452, caducidad acoso laboral, prescripción/querella
-- penal por delito, factura electrónica como título ejecutivo): ninguno
-- es un campo, así que nada de eso se siembra aquí.
--
-- Todo IDEMPOTENTE (IF NOT EXISTS / ON CONFLICT DO NOTHING por clave
-- natural), igual que V8/V12/V13/V15/V16.
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 1. Interruptor por firma: crear plazos automáticos (defecto ON).
-- ----------------------------------------------------------------------------
ALTER TABLE firmas ADD COLUMN IF NOT EXISTS crear_plazos_automaticos
    BOOLEAN NOT NULL DEFAULT TRUE;

-- ----------------------------------------------------------------------------
-- 2. Fechas disparadoras que faltaban en el caso (V16 trajo fecha_hecho y
--    fecha_notificacion). fecha_audiencia: audiencia de referencia del
--    plazo (p. ej. lectura del fallo); fecha_ejecutoria: firmeza de la
--    providencia. Nullable: sin fecha, el plazo queda como propuesta.
-- ----------------------------------------------------------------------------
ALTER TABLE casos ADD COLUMN IF NOT EXISTS fecha_audiencia DATE;
ALTER TABLE casos ADD COLUMN IF NOT EXISTS fecha_ejecutoria DATE;

-- ----------------------------------------------------------------------------
-- 3. Origen de la agenda: MANUAL (creada por una persona) o FLUJO (creada
--    desde un plazo plantilla, automática o confirmada desde propuestas).
--    id_plazo_etapa enlaza con la plantilla; SET NULL si el editor de la
--    firma borra ese plazo (la agenda queda, ya sin plantilla).
-- ----------------------------------------------------------------------------
ALTER TABLE agendas ADD COLUMN IF NOT EXISTS origen VARCHAR(20)
    NOT NULL DEFAULT 'MANUAL';
ALTER TABLE agendas ADD COLUMN IF NOT EXISTS id_plazo_etapa INTEGER
    REFERENCES plazos_etapa(id) ON DELETE SET NULL;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conname = 'ck_agendas_origen') THEN
        ALTER TABLE agendas ADD CONSTRAINT ck_agendas_origen
            CHECK (origen IN ('MANUAL', 'FLUJO'));
    END IF;
END $$;

-- Sin duplicados duros: una sola agenda ACTIVA por (caso, plazo plantilla).
CREATE UNIQUE INDEX IF NOT EXISTS uq_agendas_caso_plazo_activa
    ON agendas (id_caso, id_plazo_etapa)
    WHERE activa = TRUE AND id_plazo_etapa IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_agendas_plazo_etapa
    ON agendas (id_plazo_etapa) WHERE id_plazo_etapa IS NOT NULL;

-- ----------------------------------------------------------------------------
-- 4. Tombstone: plazo de flujo cuya agenda el abogado desactivó. El motor
--    automático no lo recrea; confirmar la propuesta a mano lo elimina.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS plazos_flujo_descartados (
    id SERIAL PRIMARY KEY,
    id_caso INTEGER NOT NULL REFERENCES casos(id) ON DELETE CASCADE,
    id_plazo_etapa INTEGER NOT NULL
        REFERENCES plazos_etapa(id) ON DELETE CASCADE,
    descartado_por INTEGER REFERENCES personas(id) ON DELETE SET NULL,
    descartado_en TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_plazo_descartado UNIQUE (id_caso, id_plazo_etapa)
);
CREATE INDEX IF NOT EXISTS idx_plazos_descartados_caso
    ON plazos_flujo_descartados (id_caso);

-- ----------------------------------------------------------------------------
-- 5. Campos extra por rama. tipo: TEXTO | NUMERO | FECHA | SELECCION.
--    opciones: lista separada por '|' (solo SELECCION; la API la entrega
--    como arreglo). requerido_sugerido solo pinta aviso en el front,
--    nunca bloquea guardar el caso (misma filosofía que el checklist).
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS campos_rama (
    id SERIAL PRIMARY KEY,
    id_tipo_caso INTEGER NOT NULL REFERENCES tipo_casos(id) ON DELETE CASCADE,
    clave VARCHAR(80) NOT NULL,
    etiqueta VARCHAR(200) NOT NULL,
    tipo VARCHAR(20) NOT NULL,
    opciones TEXT,
    requerido_sugerido BOOLEAN NOT NULL DEFAULT FALSE,
    orden INTEGER NOT NULL DEFAULT 0,
    CONSTRAINT ck_campos_rama_tipo CHECK (
        tipo IN ('TEXTO', 'NUMERO', 'FECHA', 'SELECCION')),
    CONSTRAINT uq_campos_rama_clave UNIQUE (id_tipo_caso, clave)
);
CREATE INDEX IF NOT EXISTS idx_campos_rama_tipo
    ON campos_rama (id_tipo_caso, orden);

CREATE TABLE IF NOT EXISTS caso_campos_extra (
    id SERIAL PRIMARY KEY,
    id_caso INTEGER NOT NULL REFERENCES casos(id) ON DELETE CASCADE,
    id_campo INTEGER NOT NULL REFERENCES campos_rama(id) ON DELETE CASCADE,
    -- Valor siempre texto; el servicio valida/normaliza según el tipo
    -- (NUMERO decimal canónico, FECHA ISO yyyy-MM-dd, SELECCION una de
    -- las opciones). Vacío = sin fila (borrar el valor elimina la fila).
    valor VARCHAR(2000) NOT NULL,
    CONSTRAINT uq_caso_campo_extra UNIQUE (id_caso, id_campo)
);
CREATE INDEX IF NOT EXISTS idx_caso_campos_extra_caso
    ON caso_campos_extra (id_caso);

-- ----------------------------------------------------------------------------
-- 6. Siembra de campos por rama (resuelta por nombre de tipo, idempotente).
--    Los tipos ya los creó V16; se reinsertan por si esta migración corre
--    sobre una BD donde V16 no sembró catálogo.
-- ----------------------------------------------------------------------------
INSERT INTO tipo_casos (nombre) VALUES
    ('Civil'), ('Penal'), ('Laboral'), ('Familia'), ('Comercial'),
    ('Administrativo'), ('Tutela')
ON CONFLICT (nombre) DO NOTHING;

-- Penal (Ley 906/2004): SPOA/NUNC, delito, despachos y rol procesal
-- (defensa, víctima y acusador privado tienen checklist distinto).
INSERT INTO campos_rama (id_tipo_caso, clave, etiqueta, tipo, opciones,
        requerido_sugerido, orden)
SELECT t.id, v.clave, v.etiqueta, v.tipo, v.opciones, v.requerido, v.orden
FROM tipo_casos t
JOIN (VALUES
    ('radicado_spoa', 'Radicado SPOA / noticia criminal (NUNC)', 'TEXTO', NULL, TRUE, 1),
    ('delito', 'Delito imputado', 'TEXTO', NULL, TRUE, 2),
    ('despacho_fiscalia', 'Fiscalía (seccional y despacho)', 'TEXTO', NULL, FALSE, 3),
    ('juzgado_control_garantias', 'Juzgado de control de garantías', 'TEXTO', NULL, FALSE, 4),
    ('juzgado_conocimiento', 'Juzgado de conocimiento', 'TEXTO', NULL, FALSE, 5),
    ('rol_procesal', 'Rol del cliente en el proceso', 'SELECCION',
        'Indiciado / imputado / acusado|Víctima|Acusador privado', TRUE, 6),
    ('medida_aseguramiento', 'Medida de aseguramiento', 'SELECCION',
        'Sin medida|No privativa de la libertad|Detención domiciliaria|Detención intramural', FALSE, 7),
    ('centro_reclusion', 'Centro de reclusión (si aplica)', 'TEXTO', NULL, FALSE, 8),
    ('fecha_imputacion', 'Fecha de formulación de imputación', 'FECHA', NULL, FALSE, 9)
) AS v(clave, etiqueta, tipo, opciones, requerido, orden) ON TRUE
WHERE t.nombre = 'Penal'
ON CONFLICT (id_tipo_caso, clave) DO NOTHING;

-- Civil (CGP): cuantía, título ejecutivo, juzgado y contraparte.
INSERT INTO campos_rama (id_tipo_caso, clave, etiqueta, tipo, opciones,
        requerido_sugerido, orden)
SELECT t.id, v.clave, v.etiqueta, v.tipo, v.opciones, v.requerido, v.orden
FROM tipo_casos t
JOIN (VALUES
    ('cuantia', 'Cuantía de las pretensiones (COP)', 'NUMERO', NULL, TRUE, 1),
    ('titulo_ejecutivo', 'Título ejecutivo (si aplica)', 'TEXTO', NULL, FALSE, 2),
    ('juzgado', 'Juzgado de conocimiento', 'TEXTO', NULL, FALSE, 3),
    ('parte_contraria', 'Parte contraria', 'TEXTO', NULL, FALSE, 4),
    ('apoderado_contraria', 'Apoderado de la contraparte', 'TEXTO', NULL, FALSE, 5),
    ('matricula_inmobiliaria', 'Matrícula inmobiliaria (si aplica)', 'TEXTO', NULL, FALSE, 6)
) AS v(clave, etiqueta, tipo, opciones, requerido, orden) ON TRUE
WHERE t.nombre = 'Civil'
ON CONFLICT (id_tipo_caso, clave) DO NOTHING;

-- Laboral (Ley 2452/2025 y régimen anterior): empleador, salario y
-- terminación (la fecha que dispara la prescripción de 3 años).
INSERT INTO campos_rama (id_tipo_caso, clave, etiqueta, tipo, opciones,
        requerido_sugerido, orden)
SELECT t.id, v.clave, v.etiqueta, v.tipo, v.opciones, v.requerido, v.orden
FROM tipo_casos t
JOIN (VALUES
    ('empleador', 'Empleador', 'TEXTO', NULL, TRUE, 1),
    ('salario', 'Salario mensual (COP)', 'NUMERO', NULL, TRUE, 2),
    ('tipo_contrato', 'Tipo de contrato', 'SELECCION',
        'Término indefinido|Término fijo|Obra o labor|Prestación de servicios|Aprendizaje', FALSE, 3),
    ('fecha_terminacion', 'Fecha de terminación / despido', 'FECHA', NULL, FALSE, 4),
    ('fondo_pensiones', 'Fondo de pensiones', 'TEXTO', NULL, FALSE, 5),
    ('eps', 'EPS', 'TEXTO', NULL, FALSE, 6),
    ('fuero_invocado', 'Fuero o estabilidad reforzada invocada', 'TEXTO', NULL, FALSE, 7)
) AS v(clave, etiqueta, tipo, opciones, requerido, orden) ON TRUE
WHERE t.nombre = 'Laboral'
ON CONFLICT (id_tipo_caso, clave) DO NOTHING;

-- Familia (CGP, Ley 1098/2006): menores con reserva reforzada — solo se
-- guarda si hay menores y cuántos, nunca datos identificables del menor.
INSERT INTO campos_rama (id_tipo_caso, clave, etiqueta, tipo, opciones,
        requerido_sugerido, orden)
SELECT t.id, v.clave, v.etiqueta, v.tipo, v.opciones, v.requerido, v.orden
FROM tipo_casos t
JOIN (VALUES
    ('hay_menores', '¿Hay menores involucrados?', 'SELECCION', 'Sí|No', TRUE, 1),
    ('numero_menores', 'Número de menores involucrados', 'NUMERO', NULL, FALSE, 2),
    ('parentesco', 'Parentesco entre las partes', 'TEXTO', NULL, FALSE, 3),
    ('comisaria_icbf', 'Comisaría / ICBF / defensoría (si aplica)', 'TEXTO', NULL, FALSE, 4),
    ('regimen_patrimonial', 'Régimen patrimonial', 'SELECCION',
        'Sociedad conyugal|Sociedad patrimonial|Separación de bienes|No aplica', FALSE, 5),
    ('causal', 'Causal invocada (divorcio / cesación)', 'TEXTO', NULL, FALSE, 6)
) AS v(clave, etiqueta, tipo, opciones, requerido, orden) ON TRUE
WHERE t.nombre = 'Familia'
ON CONFLICT (id_tipo_caso, clave) DO NOTHING;

-- Administrativo (CPACA): entidad, acto acusado y medio de control
-- (la caducidad depende del medio: art. 164).
INSERT INTO campos_rama (id_tipo_caso, clave, etiqueta, tipo, opciones,
        requerido_sugerido, orden)
SELECT t.id, v.clave, v.etiqueta, v.tipo, v.opciones, v.requerido, v.orden
FROM tipo_casos t
JOIN (VALUES
    ('entidad_demandada', 'Entidad demandada', 'TEXTO', NULL, TRUE, 1),
    ('acto_acusado', 'Acto administrativo acusado (número y fecha)', 'TEXTO', NULL, TRUE, 2),
    ('medio_control', 'Medio de control', 'SELECCION',
        'Nulidad simple|Nulidad y restablecimiento del derecho|Reparación directa|Controversias contractuales|Electoral|Repetición|Pérdida de investidura', TRUE, 3),
    ('fecha_notificacion_acto', 'Fecha de notificación del acto', 'FECHA', NULL, FALSE, 4),
    ('cuantia', 'Cuantía de las pretensiones (COP)', 'NUMERO', NULL, FALSE, 5)
) AS v(clave, etiqueta, tipo, opciones, requerido, orden) ON TRUE
WHERE t.nombre = 'Administrativo'
ON CONFLICT (id_tipo_caso, clave) DO NOTHING;

-- Comercial / societario (Ley 1258/2008, Ley 1116/2006): sociedad, NIT
-- propio y de la contraparte, registro mercantil.
INSERT INTO campos_rama (id_tipo_caso, clave, etiqueta, tipo, opciones,
        requerido_sugerido, orden)
SELECT t.id, v.clave, v.etiqueta, v.tipo, v.opciones, v.requerido, v.orden
FROM tipo_casos t
JOIN (VALUES
    ('sociedad', 'Sociedad / razón social', 'TEXTO', NULL, FALSE, 1),
    ('nit_sociedad', 'NIT de la sociedad', 'TEXTO', NULL, FALSE, 2),
    ('nit_contraparte', 'NIT de la contraparte', 'TEXTO', NULL, TRUE, 3),
    ('tipo_societario', 'Tipo societario', 'SELECCION',
        'SAS|Limitada|Anónima|Empresa unipersonal|Otra', FALSE, 4),
    ('camara_comercio', 'Cámara de comercio', 'TEXTO', NULL, FALSE, 5),
    ('matricula_mercantil', 'Matrícula mercantil', 'TEXTO', NULL, FALSE, 6),
    ('representante_legal', 'Representante legal', 'TEXTO', NULL, FALSE, 7)
) AS v(clave, etiqueta, tipo, opciones, requerido, orden) ON TRUE
WHERE t.nombre = 'Comercial'
ON CONFLICT (id_tipo_caso, clave) DO NOTHING;

-- Tutela (Decreto 2591/1991): derecho invocado, accionado y medida
-- provisional.
INSERT INTO campos_rama (id_tipo_caso, clave, etiqueta, tipo, opciones,
        requerido_sugerido, orden)
SELECT t.id, v.clave, v.etiqueta, v.tipo, v.opciones, v.requerido, v.orden
FROM tipo_casos t
JOIN (VALUES
    ('derecho_invocado', 'Derecho fundamental invocado', 'TEXTO', NULL, TRUE, 1),
    ('accionado', 'Entidad o persona accionada', 'TEXTO', NULL, TRUE, 2),
    ('medida_provisional', 'Medida provisional (art. 7)', 'SELECCION',
        'No solicitada|Solicitada|Decretada|Negada', FALSE, 3),
    ('perjuicio_irremediable', 'Perjuicio irremediable alegado', 'TEXTO', NULL, FALSE, 4)
) AS v(clave, etiqueta, tipo, opciones, requerido, orden) ON TRUE
WHERE t.nombre = 'Tutela'
ON CONFLICT (id_tipo_caso, clave) DO NOTHING;
