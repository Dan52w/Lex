-- ============================================================================
-- V16__flujos_por_rama.sql
-- Flujos procesales por rama del derecho (fase 1 adaptada, 11/12-dic-2026):
-- etapas en grafo (salidas anticipadas y conversiones), checklist por etapa
-- y plazos típicos con tipo de término y evento disparador, sembrados según
-- la investigación contra la norma (Ley 906/1826/2477, CGP, Ley 2452/2025,
-- CPACA, Ley 1116, Ley 2445/2025, Decreto 2591/1991).
--
-- HECHO CLAVE: el catálogo tipo_casos/subtipo_casos nace en la semilla
-- DESPUÉS de Flyway (por eso V7/V11 baremos entraron vacíos en BD nueva).
-- Por eso esta migración crea idempotentemente los tipos/subtipos que
-- necesita y resuelve TODOS los ids por nombre/clave: funciona igual en la
-- demo ya sembrada (ids distintos) y en una instalación nueva sin semilla.
--
-- Casos existentes: quedan SIN caso_flujo (no se inventa etapa); el flujo
-- se asigna a mano con POST /api/casos/{id}/flujo/asignar. Los casos nuevos
-- entran a la primera etapa de su flujo al crearse.
--
-- NO se siembra lo no verificado en la investigación: art. 397A CGP
-- (Ley 2541/2025), vía gubernativa en Ley 2452, caducidad de acoso laboral
-- frente al art. 300, prescripción/querella penal por delito como valor
-- único (queda plazo MANUAL sin cantidad) y factura electrónica como
-- título ejecutivo.
--
-- Todo IDEMPOTENTE (IF NOT EXISTS / ON CONFLICT DO NOTHING por clave
-- natural), igual que V8/V12/V13/V15: reintentar tras un fallo a mitad no
-- duplica. Ojo: DO NOTHING no actualiza textos ya sembrados; corregir un
-- flujo sembrado exige una migración nueva o el editor de la firma.
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 1. Columnas nuevas en casos: fechas que disparan caducidad/prescripción.
-- ----------------------------------------------------------------------------
ALTER TABLE casos ADD COLUMN IF NOT EXISTS fecha_hecho DATE;
ALTER TABLE casos ADD COLUMN IF NOT EXISTS fecha_notificacion DATE;

-- ----------------------------------------------------------------------------
-- 2. Catálogos que el flujo necesita (por nombre, idempotente).
--    'Tutela' es tipo nuevo; los subtipos existentes de la semilla
--    (Responsabilidad Civil, Contratos, Lesiones Personales, Despido
--    Injustificado, Reclamación Salarial, Divorcio, Custodia, Cobro de
--    Cartera, Acción de Tutela) NO se tocan ni se borran: caen al flujo
--    general de su rama o al suyo propio según la resolución por
--    tipo+subtipo (Acción de Tutela bajo Administrativo tiene su copia del
--    flujo de tutela ordinaria).
-- ----------------------------------------------------------------------------

INSERT INTO tipo_casos (nombre) VALUES
    ('Civil'), ('Penal'), ('Laboral'), ('Familia'), ('Comercial'), ('Administrativo'), ('Tutela')
ON CONFLICT (nombre) DO NOTHING;

INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Verbal' FROM tipo_casos WHERE nombre = 'Civil'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;
INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Verbal Sumario' FROM tipo_casos WHERE nombre = 'Civil'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;
INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Ejecutivo' FROM tipo_casos WHERE nombre = 'Civil'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;
INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Monitorio' FROM tipo_casos WHERE nombre = 'Civil'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;
INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Penal Ordinario' FROM tipo_casos WHERE nombre = 'Penal'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;
INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Penal Abreviado' FROM tipo_casos WHERE nombre = 'Penal'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;
INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Acusador Privado' FROM tipo_casos WHERE nombre = 'Penal'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;
INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Laboral Ordinario' FROM tipo_casos WHERE nombre = 'Laboral'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;
INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Fuero Sindical' FROM tipo_casos WHERE nombre = 'Laboral'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;
INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Familia Judicial' FROM tipo_casos WHERE nombre = 'Familia'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;
INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Familia Notarial' FROM tipo_casos WHERE nombre = 'Familia'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;
INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Medida de Protección' FROM tipo_casos WHERE nombre = 'Familia'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;
INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Adopción' FROM tipo_casos WHERE nombre = 'Familia'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;
INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Societario' FROM tipo_casos WHERE nombre = 'Comercial'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;
INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Insolvencia Ley 1116 Reorganización' FROM tipo_casos WHERE nombre = 'Comercial'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;
INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Insolvencia Ley 1116 Liquidación' FROM tipo_casos WHERE nombre = 'Comercial'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;
INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Insolvencia Persona Natural' FROM tipo_casos WHERE nombre = 'Comercial'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;
INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Nulidad Simple' FROM tipo_casos WHERE nombre = 'Administrativo'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;
INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Nulidad y Restablecimiento' FROM tipo_casos WHERE nombre = 'Administrativo'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;
INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Reparación Directa' FROM tipo_casos WHERE nombre = 'Administrativo'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;
INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Controversias Contractuales' FROM tipo_casos WHERE nombre = 'Administrativo'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;
INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Electoral' FROM tipo_casos WHERE nombre = 'Administrativo'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;
INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Repetición' FROM tipo_casos WHERE nombre = 'Administrativo'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;
INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Pérdida de Investidura' FROM tipo_casos WHERE nombre = 'Administrativo'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;
INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Tutela Ordinaria' FROM tipo_casos WHERE nombre = 'Tutela'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;
INSERT INTO subtipo_casos (id_tipo_caso, nombre)
SELECT id, 'Tutela Contra Providencia' FROM tipo_casos WHERE nombre = 'Tutela'
ON CONFLICT (id_tipo_caso, nombre) DO NOTHING;

-- Tipo de agenda para los vencimientos que crea el flujo (caducidad al
-- crear el caso y propuestas confirmadas). Las alertas de vencimiento
-- (V12) corren sobre agendas activas, sea cual sea el tipo.
INSERT INTO tipo_agendas (nombre) VALUES ('Vencimiento')
ON CONFLICT (nombre) DO NOTHING;

-- ----------------------------------------------------------------------------
-- 3. Modelo de flujos.
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS flujos_rama (
    id SERIAL PRIMARY KEY,
    -- Clave natural estable de la siembra (única): la idempotencia y las
    -- referencias entre tablas sembradas van por clave, nunca por id.
    clave VARCHAR(80) NOT NULL UNIQUE,
    nombre VARCHAR(200) NOT NULL,
    id_tipo_caso INTEGER NOT NULL REFERENCES tipo_casos(id),
    -- NULL = flujo general de la rama (aplica a subtipos sin flujo propio).
    id_subtipo_caso INTEGER REFERENCES subtipo_casos(id),
    version_normativa VARCHAR(200),
    -- Vigencia por fecha de radicación/inicio del caso (laboral pre/post
    -- Ley 2452/2025). NULL = sin límite por ese lado.
    vigencia_desde DATE,
    vigencia_hasta DATE,
    -- NULL = flujo global sembrado; con firma = copia ajustada de la firma
    -- (editor futuro, mismo patrón que plantillas).
    id_firma INTEGER REFERENCES firmas(id),
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT ck_flujos_vigencia CHECK (
        vigencia_desde IS NULL OR vigencia_hasta IS NULL
        OR vigencia_desde <= vigencia_hasta)
);
CREATE INDEX IF NOT EXISTS idx_flujos_tipo_subtipo
    ON flujos_rama (id_tipo_caso, id_subtipo_caso, activo);
CREATE INDEX IF NOT EXISTS idx_flujos_firma
    ON flujos_rama (id_firma) WHERE id_firma IS NOT NULL;

CREATE TABLE IF NOT EXISTS etapas_flujo (
    id SERIAL PRIMARY KEY,
    id_flujo INTEGER NOT NULL REFERENCES flujos_rama(id) ON DELETE CASCADE,
    clave VARCHAR(80) NOT NULL,
    nombre VARCHAR(200) NOT NULL,
    orden INTEGER NOT NULL,
    es_terminal BOOLEAN NOT NULL DEFAULT FALSE,
    es_salida_anticipada BOOLEAN NOT NULL DEFAULT FALSE,
    descripcion TEXT,
    CONSTRAINT uq_etapas_flujo_clave UNIQUE (id_flujo, clave)
);
CREATE INDEX IF NOT EXISTS idx_etapas_flujo_orden
    ON etapas_flujo (id_flujo, orden);

CREATE TABLE IF NOT EXISTS transiciones_etapa (
    id SERIAL PRIMARY KEY,
    id_etapa_origen INTEGER NOT NULL REFERENCES etapas_flujo(id) ON DELETE CASCADE,
    id_etapa_destino INTEGER NOT NULL REFERENCES etapas_flujo(id) ON DELETE CASCADE,
    -- SIGUIENTE | SALIDA_ANTICIPADA | CONVERSION (p. ej. monitorio que se
    -- convierte en verbal sumario al haber oposición).
    tipo VARCHAR(30) NOT NULL,
    CONSTRAINT ck_transiciones_tipo CHECK (
        tipo IN ('SIGUIENTE', 'SALIDA_ANTICIPADA', 'CONVERSION')),
    CONSTRAINT ck_transiciones_no_reflexiva CHECK (id_etapa_origen <> id_etapa_destino),
    CONSTRAINT uq_transiciones_par UNIQUE (id_etapa_origen, id_etapa_destino)
);
CREATE INDEX IF NOT EXISTS idx_transiciones_origen
    ON transiciones_etapa (id_etapa_origen);

CREATE TABLE IF NOT EXISTS checklist_etapa (
    id SERIAL PRIMARY KEY,
    id_etapa INTEGER NOT NULL REFERENCES etapas_flujo(id) ON DELETE CASCADE,
    texto VARCHAR(500) NOT NULL,
    -- ACTUACION | DOCUMENTO. sugerido = solo pinta aviso; nunca bloquea.
    tipo VARCHAR(20) NOT NULL,
    sugerido BOOLEAN NOT NULL DEFAULT TRUE,
    orden INTEGER NOT NULL,
    CONSTRAINT ck_checklist_tipo CHECK (tipo IN ('ACTUACION', 'DOCUMENTO')),
    CONSTRAINT uq_checklist_etapa_texto UNIQUE (id_etapa, texto)
);
CREATE INDEX IF NOT EXISTS idx_checklist_etapa
    ON checklist_etapa (id_etapa, orden);

CREATE TABLE IF NOT EXISTS plazos_etapa (
    id SERIAL PRIMARY KEY,
    id_etapa INTEGER NOT NULL REFERENCES etapas_flujo(id) ON DELETE CASCADE,
    nombre VARCHAR(200) NOT NULL,
    -- NULL = plazo manual sin cantidad fija (p. ej. prescripción penal por
    -- delito): se propone sin fecha sugerida y el abogado la fija.
    cantidad INTEGER,
    -- HABIL | HABIL_SIN_VACANCIA | CALENDARIO | MESES | ANOS | HORAS
    tipo_termino VARCHAR(30) NOT NULL,
    -- ENTRADA_ETAPA | NOTIFICACION | AUDIENCIA | EJECUTORIA | HECHO | MANUAL
    evento VARCHAR(30) NOT NULL,
    -- Caducidad/prescripción: al crear el caso, si el evento es HECHO o
    -- NOTIFICACION y la fecha viene en el DTO, se agenda el vencimiento.
    es_caducidad BOOLEAN NOT NULL DEFAULT FALSE,
    descripcion TEXT,
    CONSTRAINT ck_plazos_tipo_termino CHECK (tipo_termino IN
        ('HABIL', 'HABIL_SIN_VACANCIA', 'CALENDARIO', 'MESES', 'ANOS', 'HORAS')),
    CONSTRAINT ck_plazos_evento CHECK (evento IN
        ('ENTRADA_ETAPA', 'NOTIFICACION', 'AUDIENCIA', 'EJECUTORIA', 'HECHO', 'MANUAL')),
    CONSTRAINT ck_plazos_cantidad CHECK (cantidad IS NULL OR cantidad > 0),
    CONSTRAINT uq_plazos_etapa_nombre UNIQUE (id_etapa, nombre)
);
CREATE INDEX IF NOT EXISTS idx_plazos_etapa
    ON plazos_etapa (id_etapa);

CREATE TABLE IF NOT EXISTS caso_flujo (
    id SERIAL PRIMARY KEY,
    id_caso INTEGER NOT NULL UNIQUE REFERENCES casos(id) ON DELETE CASCADE,
    id_flujo INTEGER NOT NULL REFERENCES flujos_rama(id),
    id_etapa_actual INTEGER NOT NULL REFERENCES etapas_flujo(id),
    entro_en TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    -- Quién asignó el flujo / movió la etapa por última vez.
    asignado_por INTEGER REFERENCES personas(id) ON DELETE SET NULL
);
CREATE INDEX IF NOT EXISTS idx_caso_flujo_etapa
    ON caso_flujo (id_etapa_actual);

CREATE TABLE IF NOT EXISTS caso_checklist (
    id SERIAL PRIMARY KEY,
    id_caso INTEGER NOT NULL REFERENCES casos(id) ON DELETE CASCADE,
    id_item INTEGER NOT NULL REFERENCES checklist_etapa(id) ON DELETE CASCADE,
    hecho BOOLEAN NOT NULL DEFAULT FALSE,
    hecho_por INTEGER REFERENCES personas(id) ON DELETE SET NULL,
    hecho_en TIMESTAMP WITH TIME ZONE,
    nota VARCHAR(500),
    CONSTRAINT uq_caso_checklist UNIQUE (id_caso, id_item)
);
CREATE INDEX IF NOT EXISTS idx_caso_checklist_caso
    ON caso_checklist (id_caso);

-- ----------------------------------------------------------------------------
-- 4. Siembra global de flujos (id_firma NULL), etapas, transiciones,
--    checklist y plazos. Todo resuelto por clave/nombre.
-- ----------------------------------------------------------------------------

-- Penal — Proceso ordinario [penal-ordinario]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'penal-ordinario', 'Penal — Proceso ordinario', t.id, NULL,
       'Ley 906/2004, Ley 2477/2025', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Penal'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('indagacion', 'Noticia criminal e indagación', 1, FALSE, FALSE, 'Denuncia/querella y recolección de EMP/EF por Fiscalía y Policía Judicial (arts. 200 ss., 254). Salidas: archivo motivado (art. 79), oportunidad y reparación integral desde esta etapa (Ley 2477/2025).'),
    ('imputacion', 'Audiencias preliminares e imputación', 2, FALSE, FALSE, 'Legalización de captura, formulación de imputación (arts. 286-288) y medida de aseguramiento (arts. 306-310) ante juez de control de garantías. Allanamiento: rebaja hasta 1/2 (art. 351).'),
    ('investigacion', 'Investigación (imputación → acusación)', 3, FALSE, FALSE, 'La Fiscalía investiga y debe acusar o precluir; la defensa prepara su caso. Libertad por vencimiento: art. 317 nums. 4 y 5.'),
    ('acusacion', 'Acusación', 4, FALSE, FALSE, 'Escrito de acusación (art. 337) y audiencia de formulación (arts. 338-347): descubrimiento, nulidades y competencia.'),
    ('preparatoria', 'Audiencia preparatoria', 5, FALSE, FALSE, 'Descubrimiento de la defensa, enunciación, estipulaciones y decreto/exclusión de pruebas (art. 356). Lo no pedido aquí precluye. Allanamiento: rebaja hasta 1/3 (art. 352).'),
    ('juicio', 'Juicio oral', 6, FALSE, FALSE, 'Alegación inicial, práctica probatoria, alegatos de conclusión y sentido del fallo (arts. 366-445). Aceptación de cargos en la alegación inicial: rebaja 1/6.'),
    ('sentencia', 'Individualización de pena y sentencia', 7, FALSE, FALSE, 'Audiencia del art. 447 (antecedentes, condiciones, subrogados) y lectura del fallo.'),
    ('apelacion', 'Apelación', 8, FALSE, FALSE, 'Segunda instancia ante el tribunal. Autos: se interponen y sustentan en audiencia (art. 178).'),
    ('casacion', 'Casación', 9, FALSE, FALSE, 'Causales taxativas (arts. 180-185) ante la Corte Suprema de Justicia.'),
    ('ejecucion', 'Ejecución de la pena', 10, TRUE, FALSE, 'Juez de ejecución de penas y medidas de seguridad (arts. 459 ss.): cómputo, redención, libertad condicional. Incidente de reparación integral de víctimas (arts. 102-108) tras condena en firme.'),
    ('oportunidad', 'Principio de oportunidad', 11, TRUE, TRUE, 'Salida anticipada: la Fiscalía suspende, interrumpe o renuncia a la persecución por causales del art. 324, con control de legalidad (art. 327). Procede desde la indagación hasta antes del juzgamiento (Ley 2477/2025). Compromisos máx. 1 año prorrogable.'),
    ('reparacion-integral', 'Reparación integral', 12, TRUE, TRUE, 'Salida anticipada: extingue la acción penal en los delitos listados (art. 78A, Ley 2477/2025). No repetible si hubo beneficio en los 5 años previos.'),
    ('preacuerdo', 'Preacuerdo / allanamiento', 13, TRUE, TRUE, 'Salida anticipada: negociación fiscal-imputado con defensor y audiencia de verificación ante el juez de conocimiento (arts. 348-354); si se aprueba, sentencia condenatoria anticipada.'),
    ('preclusion-archivo', 'Preclusión / archivo', 14, TRUE, TRUE, 'Salida anticipada: preclusión (arts. 331-335) o archivo motivado de la indagación (art. 79).')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'penal-ordinario'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('indagacion', 'imputacion', 'SIGUIENTE'),
    ('imputacion', 'investigacion', 'SIGUIENTE'),
    ('investigacion', 'acusacion', 'SIGUIENTE'),
    ('acusacion', 'preparatoria', 'SIGUIENTE'),
    ('preparatoria', 'juicio', 'SIGUIENTE'),
    ('juicio', 'sentencia', 'SIGUIENTE'),
    ('sentencia', 'apelacion', 'SIGUIENTE'),
    ('apelacion', 'casacion', 'SIGUIENTE'),
    ('casacion', 'ejecucion', 'SIGUIENTE'),
    ('indagacion', 'oportunidad', 'SALIDA_ANTICIPADA'),
    ('indagacion', 'reparacion-integral', 'SALIDA_ANTICIPADA'),
    ('indagacion', 'preclusion-archivo', 'SALIDA_ANTICIPADA'),
    ('imputacion', 'oportunidad', 'SALIDA_ANTICIPADA'),
    ('imputacion', 'reparacion-integral', 'SALIDA_ANTICIPADA'),
    ('imputacion', 'preacuerdo', 'SALIDA_ANTICIPADA'),
    ('imputacion', 'preclusion-archivo', 'SALIDA_ANTICIPADA'),
    ('investigacion', 'oportunidad', 'SALIDA_ANTICIPADA'),
    ('investigacion', 'reparacion-integral', 'SALIDA_ANTICIPADA'),
    ('investigacion', 'preacuerdo', 'SALIDA_ANTICIPADA'),
    ('investigacion', 'preclusion-archivo', 'SALIDA_ANTICIPADA'),
    ('acusacion', 'oportunidad', 'SALIDA_ANTICIPADA'),
    ('acusacion', 'reparacion-integral', 'SALIDA_ANTICIPADA'),
    ('acusacion', 'preacuerdo', 'SALIDA_ANTICIPADA'),
    ('acusacion', 'preclusion-archivo', 'SALIDA_ANTICIPADA'),
    ('preparatoria', 'oportunidad', 'SALIDA_ANTICIPADA'),
    ('preparatoria', 'reparacion-integral', 'SALIDA_ANTICIPADA'),
    ('preparatoria', 'preacuerdo', 'SALIDA_ANTICIPADA')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'penal-ordinario'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('indagacion', 'Entrevista y versión del cliente; definir rol procesal (indiciado, víctima, acusador privado)', 'ACTUACION', TRUE, 1),
    ('indagacion', 'Poder y documentos de identidad del cliente', 'DOCUMENTO', TRUE, 2),
    ('indagacion', 'Copia de la carpeta / noticia criminal (SPOA/NUNC) si ya existe', 'DOCUMENTO', TRUE, 3),
    ('indagacion', 'Recolección y preservación de elementos materiales probatorios', 'ACTUACION', TRUE, 4),
    ('imputacion', 'Preparar audiencia de formulación de imputación', 'ACTUACION', TRUE, 1),
    ('imputacion', 'Solicitar u oponerse a la medida de aseguramiento', 'ACTUACION', TRUE, 2),
    ('imputacion', 'Acta de la audiencia preliminar', 'DOCUMENTO', TRUE, 3),
    ('imputacion', 'Explorar preacuerdo y allanamiento con el cliente', 'ACTUACION', TRUE, 4),
    ('investigacion', 'Seguimiento a la investigación de la Fiscalía', 'ACTUACION', TRUE, 1),
    ('investigacion', 'Descubrimiento probatorio solicitado y recibido', 'DOCUMENTO', TRUE, 2),
    ('investigacion', 'Evaluar salidas: preclusión, oportunidad, preacuerdo, reparación integral', 'ACTUACION', TRUE, 3),
    ('acusacion', 'Escrito de acusación y anexos', 'DOCUMENTO', TRUE, 1),
    ('acusacion', 'Audiencia de formulación de acusación', 'ACTUACION', TRUE, 2),
    ('acusacion', 'Verificar descubrimiento probatorio completo de la Fiscalía', 'ACTUACION', TRUE, 3),
    ('preparatoria', 'Solicitudes probatorias y de exclusión', 'ACTUACION', TRUE, 1),
    ('preparatoria', 'Estipulaciones probatorias', 'DOCUMENTO', TRUE, 2),
    ('preparatoria', 'Audiencia preparatoria', 'ACTUACION', TRUE, 3),
    ('juicio', 'Teoría del caso y guiones de interrogatorio', 'DOCUMENTO', TRUE, 1),
    ('juicio', 'Interrogatorios y contrainterrogatorios', 'ACTUACION', TRUE, 2),
    ('juicio', 'Alegatos de conclusión', 'ACTUACION', TRUE, 3),
    ('sentencia', 'Audiencia de individualización de pena (art. 447)', 'ACTUACION', TRUE, 1),
    ('sentencia', 'Sentencia escrita', 'DOCUMENTO', TRUE, 2),
    ('sentencia', 'Interponer apelación EN la lectura del fallo si se va a apelar', 'ACTUACION', TRUE, 3),
    ('apelacion', 'Sustentación escrita de la apelación', 'DOCUMENTO', TRUE, 1),
    ('apelacion', 'Seguimiento a la decisión del tribunal', 'ACTUACION', TRUE, 2),
    ('casacion', 'Demanda de casación', 'DOCUMENTO', TRUE, 1),
    ('casacion', 'Seguimiento a la admisión y decisión', 'ACTUACION', TRUE, 2),
    ('ejecucion', 'Cómputo de pena y redenciones', 'ACTUACION', TRUE, 1),
    ('ejecucion', 'Solicitar subrogados / libertad condicional si aplica', 'ACTUACION', TRUE, 2),
    ('ejecucion', 'Incidente de reparación integral (víctimas) si aplica', 'ACTUACION', TRUE, 3),
    ('oportunidad', 'Solicitud / acuerdo de principio de oportunidad', 'DOCUMENTO', TRUE, 1),
    ('oportunidad', 'Audiencia de control de legalidad', 'ACTUACION', TRUE, 2),
    ('reparacion-integral', 'Acuerdo y prueba de la reparación integral', 'DOCUMENTO', TRUE, 1),
    ('reparacion-integral', 'Verificar que el delito está en la lista del art. 78A', 'ACTUACION', TRUE, 2),
    ('preacuerdo', 'Preacuerdo firmado con la Fiscalía', 'DOCUMENTO', TRUE, 1),
    ('preacuerdo', 'Audiencia de verificación del preacuerdo', 'ACTUACION', TRUE, 2),
    ('preclusion-archivo', 'Solicitud de preclusión o constancia de archivo', 'DOCUMENTO', TRUE, 1),
    ('preclusion-archivo', 'Audiencia de preclusión si aplica', 'ACTUACION', TRUE, 2)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'penal-ordinario'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('indagacion', 'Prescripción de la acción penal', NULL, 'ANOS', 'MANUAL', TRUE, 'Depende del delito y la pena (Código Penal arts. 83 ss.): NO hay valor único; el abogado fija la fecha según el delito imputado. Se interrumpe con la imputación (art. 292).'),
    ('indagacion', 'Duración máxima de la indagación', 2, 'ANOS', 'MANUAL', FALSE, 'Art. 175 Ley 906: 2 años desde la noticia criminis; 3 si concurso o 3 o más imputados; 5 en circuito especializado; 8 meses (+6) en delitos priorizados contra menores. Fecha disparadora: noticia criminis (manual).'),
    ('imputacion', 'Legalización de captura', 36, 'HORAS', 'MANUAL', FALSE, 'Art. 302 Ley 906: la captura se legaliza dentro de las 36 horas siguientes. Horas corridas; fecha disparadora: la captura (manual).'),
    ('investigacion', 'Acusar o precluir (Fiscalía)', 90, 'HABIL_SIN_VACANCIA', 'ENTRADA_ETAPA', FALSE, 'Ley 906/2004. Término en días hábiles sin descontar vacancia (control de garantías y penal con privados de libertad corren en vacancia, art. 157); alerta conservadora. Art. 175: 90 días desde la imputación; 120 si concurso, 3 o más imputados o circuito especializado. Vencido, la Fiscalía pierde competencia (art. 294).'),
    ('investigacion', 'Libertad por vencimiento sin acusación', 60, 'HABIL_SIN_VACANCIA', 'ENTRADA_ETAPA', FALSE, 'Ley 906/2004. Término en días hábiles sin descontar vacancia (control de garantías y penal con privados de libertad corren en vacancia, art. 157); alerta conservadora. Art. 317-4: libertad si a los 60 días (90 en los casos del art. 175) de la imputación no hay acusación y el imputado está privado de la libertad.'),
    ('acusacion', 'Audiencia preparatoria', 45, 'HABIL_SIN_VACANCIA', 'ENTRADA_ETAPA', FALSE, 'Ley 906/2004. Término en días hábiles sin descontar vacancia (control de garantías y penal con privados de libertad corren en vacancia, art. 157); alerta conservadora. Art. 175: la preparatoria se realiza dentro de los 45 días siguientes a la acusación.'),
    ('preparatoria', 'Inicio del juicio oral', 45, 'HABIL_SIN_VACANCIA', 'ENTRADA_ETAPA', FALSE, 'Ley 906/2004. Término en días hábiles sin descontar vacancia (control de garantías y penal con privados de libertad corren en vacancia, art. 157); alerta conservadora. Art. 175: el juicio inicia dentro de los 45 días siguientes a la preparatoria.'),
    ('preparatoria', 'Libertad por vencimiento sin juicio', 120, 'HABIL_SIN_VACANCIA', 'MANUAL', FALSE, 'Ley 906/2004. Término en días hábiles sin descontar vacancia (control de garantías y penal con privados de libertad corren en vacancia, art. 157); alerta conservadora. Art. 317-5: libertad si a los 120 días de la acusación no ha iniciado el juicio (privado de la libertad). Fecha disparadora: acusación (manual).'),
    ('sentencia', 'Sustentación de la apelación', 5, 'HABIL_SIN_VACANCIA', 'AUDIENCIA', FALSE, 'Ley 906/2004. Término en días hábiles sin descontar vacancia (control de garantías y penal con privados de libertad corren en vacancia, art. 157); alerta conservadora. Art. 179: la apelación se interpone en la audiencia de lectura y se sustenta oral allí o por escrito en 5 días; traslado a no recurrentes 5 días. Sin sustentación: desierto (art. 179A).'),
    ('apelacion', 'Interposición de casación', 5, 'HABIL_SIN_VACANCIA', 'NOTIFICACION', FALSE, 'Ley 906/2004. Término en días hábiles sin descontar vacancia (control de garantías y penal con privados de libertad corren en vacancia, art. 157); alerta conservadora. Art. 183: casación se interpone en 5 días desde la última notificación de la sentencia de segunda instancia (no confundir con los 15 de la Ley 600).'),
    ('apelacion', 'Demanda de casación', 30, 'HABIL_SIN_VACANCIA', 'MANUAL', FALSE, 'Ley 906/2004. Término en días hábiles sin descontar vacancia (control de garantías y penal con privados de libertad corren en vacancia, art. 157); alerta conservadora. Art. 183: demanda de casación en 30 días comunes. Fecha disparadora: traslado para demandar (manual).')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'penal-ordinario'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Penal — Procedimiento abreviado [penal-abreviado]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'penal-abreviado', 'Penal — Procedimiento abreviado', t.id, (SELECT s.id FROM subtipo_casos s JOIN tipo_casos t ON t.id = s.id_tipo_caso WHERE t.nombre = 'Penal' AND s.nombre = 'Penal Abreviado'),
       'Ley 1826/2017 (arts. 534-548 Ley 906)', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Penal'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('traslado-acusacion', 'Traslado del escrito de acusación', 1, FALSE, FALSE, 'Delitos querellables y lista del art. 534. NO hay imputación: el traslado del escrito de acusación interrumpe la prescripción.'),
    ('preparacion', 'Preparación de la defensa', 2, FALSE, FALSE, 'Plazo de preparación tras el traslado (art. 541).'),
    ('concentrada', 'Audiencia concentrada', 3, FALSE, FALSE, 'Acusación + preparatoria en una audiencia (art. 542).'),
    ('juicio', 'Juicio oral', 4, FALSE, FALSE, 'Práctica probatoria y alegatos; sentencia escrita trasladada a las partes.'),
    ('sentencia', 'Sentencia escrita y apelación', 5, FALSE, FALSE, 'Sentencia escrita trasladada; apelación con las reglas del art. 179.'),
    ('ejecucion', 'Ejecución / cierre', 6, TRUE, FALSE, 'Ejecución de la pena o archivo según el fallo en firme.'),
    ('reparacion-integral', 'Reparación integral', 7, TRUE, TRUE, 'Salida anticipada (art. 78A, Ley 2477/2025) si el delito está en la lista.'),
    ('preclusion-archivo', 'Preclusión / archivo', 8, TRUE, TRUE, 'Salida anticipada: preclusión (arts. 331-335) o archivo (art. 79).')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'penal-abreviado'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('traslado-acusacion', 'preparacion', 'SIGUIENTE'),
    ('preparacion', 'concentrada', 'SIGUIENTE'),
    ('concentrada', 'juicio', 'SIGUIENTE'),
    ('juicio', 'sentencia', 'SIGUIENTE'),
    ('sentencia', 'ejecucion', 'SIGUIENTE'),
    ('traslado-acusacion', 'reparacion-integral', 'SALIDA_ANTICIPADA'),
    ('traslado-acusacion', 'preclusion-archivo', 'SALIDA_ANTICIPADA'),
    ('preparacion', 'reparacion-integral', 'SALIDA_ANTICIPADA'),
    ('concentrada', 'reparacion-integral', 'SALIDA_ANTICIPADA')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'penal-abreviado'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('traslado-acusacion', 'Escrito de acusación trasladado', 'DOCUMENTO', TRUE, 1),
    ('traslado-acusacion', 'Definir estrategia de defensa o de víctima', 'ACTUACION', TRUE, 2),
    ('preparacion', 'Recolección de pruebas de la defensa', 'ACTUACION', TRUE, 1),
    ('preparacion', 'Descubrimiento probatorio', 'DOCUMENTO', TRUE, 2),
    ('concentrada', 'Audiencia concentrada', 'ACTUACION', TRUE, 1),
    ('concentrada', 'Solicitudes probatorias y exclusiones', 'ACTUACION', TRUE, 2),
    ('juicio', 'Teoría del caso', 'DOCUMENTO', TRUE, 1),
    ('juicio', 'Juicio oral y alegatos', 'ACTUACION', TRUE, 2),
    ('sentencia', 'Sentencia escrita', 'DOCUMENTO', TRUE, 1),
    ('sentencia', 'Interponer y sustentar apelación si aplica', 'ACTUACION', TRUE, 2),
    ('ejecucion', 'Seguimiento a la ejecutoria y cumplimiento', 'ACTUACION', TRUE, 1),
    ('reparacion-integral', 'Acuerdo y prueba de la reparación', 'DOCUMENTO', TRUE, 1),
    ('preclusion-archivo', 'Constancia de preclusión o archivo', 'DOCUMENTO', TRUE, 1)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'penal-abreviado'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('traslado-acusacion', 'Prescripción de la acción penal', NULL, 'ANOS', 'MANUAL', TRUE, 'Depende del delito y la pena (Código Penal arts. 83 ss.): sin valor único; el traslado de la acusación la interrumpe.'),
    ('traslado-acusacion', 'Radicación ante el juez', 5, 'HABIL_SIN_VACANCIA', 'ENTRADA_ETAPA', FALSE, 'Ley 906/2004. Término en días hábiles sin descontar vacancia (control de garantías y penal con privados de libertad corren en vacancia, art. 157); alerta conservadora. Art. 540: el escrito se radica ante el juez dentro de los 5 días siguientes al traslado.'),
    ('preparacion', 'Preparación de la defensa', 60, 'HABIL_SIN_VACANCIA', 'ENTRADA_ETAPA', FALSE, 'Ley 906/2004. Término en días hábiles sin descontar vacancia (control de garantías y penal con privados de libertad corren en vacancia, art. 157); alerta conservadora. Art. 541: 60 días de preparación de la defensa.'),
    ('concentrada', 'Audiencia concentrada', 10, 'HABIL_SIN_VACANCIA', 'MANUAL', FALSE, 'Ley 906/2004. Término en días hábiles sin descontar vacancia (control de garantías y penal con privados de libertad corren en vacancia, art. 157); alerta conservadora. Art. 542: la audiencia concentrada se realiza dentro de los 10 días siguientes. Fecha disparadora según auto que la fija (manual).'),
    ('concentrada', 'Juicio oral', 30, 'HABIL_SIN_VACANCIA', 'ENTRADA_ETAPA', FALSE, 'Ley 906/2004. Término en días hábiles sin descontar vacancia (control de garantías y penal con privados de libertad corren en vacancia, art. 157); alerta conservadora. Juicio oral dentro de los 30 días siguientes a la audiencia concentrada.'),
    ('sentencia', 'Sustentación de la apelación', 5, 'HABIL_SIN_VACANCIA', 'NOTIFICACION', FALSE, 'Ley 906/2004. Término en días hábiles sin descontar vacancia (control de garantías y penal con privados de libertad corren en vacancia, art. 157); alerta conservadora. Art. 179: sustentación por escrito en 5 días desde la notificación/lectura; sin sustentación, desierto.')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'penal-abreviado'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Penal — Acusador privado [penal-acusador-privado]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'penal-acusador-privado', 'Penal — Acusador privado', t.id, (SELECT s.id FROM subtipo_casos s JOIN tipo_casos t ON t.id = s.id_tipo_caso WHERE t.nombre = 'Penal' AND s.nombre = 'Acusador Privado'),
       'Ley 1826/2017 (arts. 549-560 Ley 906)', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Penal'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('solicitud-conversion', 'Solicitud de conversión a acusación privada', 1, FALSE, FALSE, 'La víctima autorizada convierte la acción pública en privada y acusa con su abogado (arts. 549-560).'),
    ('traslado-acusacion', 'Escrito y traslado de acusación', 2, FALSE, FALSE, 'El acusador privado presenta y traslada el escrito de acusación (trámite del abreviado).'),
    ('concentrada', 'Audiencia concentrada', 3, FALSE, FALSE, 'Acusación + preparatoria (art. 542).'),
    ('juicio', 'Juicio oral', 4, FALSE, FALSE, 'Práctica probatoria y alegatos del acusador privado.'),
    ('sentencia', 'Sentencia y apelación', 5, FALSE, FALSE, 'Sentencia escrita; apelación art. 179.'),
    ('ejecucion', 'Ejecución / cierre', 6, TRUE, FALSE, 'Cumplimiento del fallo en firme e incidente de reparación si aplica.'),
    ('reparacion-integral', 'Reparación integral', 7, TRUE, TRUE, 'Salida anticipada (art. 78A, Ley 2477/2025).')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'penal-acusador-privado'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('solicitud-conversion', 'traslado-acusacion', 'SIGUIENTE'),
    ('traslado-acusacion', 'concentrada', 'SIGUIENTE'),
    ('concentrada', 'juicio', 'SIGUIENTE'),
    ('juicio', 'sentencia', 'SIGUIENTE'),
    ('sentencia', 'ejecucion', 'SIGUIENTE'),
    ('traslado-acusacion', 'reparacion-integral', 'SALIDA_ANTICIPADA'),
    ('concentrada', 'reparacion-integral', 'SALIDA_ANTICIPADA')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'penal-acusador-privado'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('solicitud-conversion', 'Solicitud de conversión ante la Fiscalía/juez', 'DOCUMENTO', TRUE, 1),
    ('solicitud-conversion', 'Poder del acusador privado', 'DOCUMENTO', TRUE, 2),
    ('traslado-acusacion', 'Escrito de acusación del acusador privado', 'DOCUMENTO', TRUE, 1),
    ('traslado-acusacion', 'Traslado al acusado', 'ACTUACION', TRUE, 2),
    ('concentrada', 'Audiencia concentrada', 'ACTUACION', TRUE, 1),
    ('juicio', 'Juicio oral y alegatos de conclusión', 'ACTUACION', TRUE, 1),
    ('sentencia', 'Sentencia escrita', 'DOCUMENTO', TRUE, 1),
    ('sentencia', 'Apelar si aplica', 'ACTUACION', TRUE, 2),
    ('ejecucion', 'Seguimiento a la ejecutoria', 'ACTUACION', TRUE, 1),
    ('reparacion-integral', 'Acuerdo y prueba de la reparación', 'DOCUMENTO', TRUE, 1)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'penal-acusador-privado'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('solicitud-conversion', 'Prescripción de la acción penal', NULL, 'ANOS', 'MANUAL', TRUE, 'Depende del delito y la pena (Código Penal arts. 83 ss.): sin valor único; fijar según el delito.'),
    ('traslado-acusacion', 'Preparación de la defensa', 60, 'HABIL_SIN_VACANCIA', 'ENTRADA_ETAPA', FALSE, 'Ley 906/2004. Término en días hábiles sin descontar vacancia (control de garantías y penal con privados de libertad corren en vacancia, art. 157); alerta conservadora. Art. 541 (vía abreviado): 60 días de preparación de la defensa tras el traslado.'),
    ('concentrada', 'Juicio oral', 30, 'HABIL_SIN_VACANCIA', 'ENTRADA_ETAPA', FALSE, 'Ley 906/2004. Término en días hábiles sin descontar vacancia (control de garantías y penal con privados de libertad corren en vacancia, art. 157); alerta conservadora. Juicio oral dentro de los 30 días siguientes a la concentrada.'),
    ('sentencia', 'Sustentación de la apelación', 5, 'HABIL_SIN_VACANCIA', 'NOTIFICACION', FALSE, 'Ley 906/2004. Término en días hábiles sin descontar vacancia (control de garantías y penal con privados de libertad corren en vacancia, art. 157); alerta conservadora. Art. 179: sustentación en 5 días; sin ella, desierto.')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'penal-acusador-privado'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Civil — Proceso verbal [civil-verbal]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'civil-verbal', 'Civil — Proceso verbal', t.id, NULL,
       'CGP Ley 1564/2012, Ley 2213/2022, Ley 2220/2022', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Civil'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('conciliacion', 'Conciliación prejudicial', 1, FALSE, FALSE, 'Requisito de procedibilidad en declarativos conciliables (Ley 2220 arts. 67-68; excepciones: divisorio, expropiación, monitorio, restitución, indeterminados, títulos valores, o si se piden cautelares). La solicitud suspende prescripción/caducidad una vez (art. 56).'),
    ('demanda', 'Demanda', 2, FALSE, FALSE, 'Demanda con anexos, juramento estimatorio (art. 206), dictamen si aplica (art. 226) y cautelares (arts. 588-605; caución 20% en declarativos, art. 590).'),
    ('admision-traslado', 'Admisión y traslado', 3, FALSE, FALSE, 'Auto admisorio y notificación personal (electrónica: se entiende surtida 2 días hábiles después del envío, Ley 2213 arts. 6-8).'),
    ('contestacion', 'Contestación y excepciones', 4, FALSE, FALSE, 'Excepciones previas en escrito separado (arts. 100-101), reconvención (art. 371), llamamiento en garantía.'),
    ('audiencia-inicial', 'Audiencia inicial (art. 372)', 5, FALSE, FALSE, 'Conciliación, excepciones previas, saneamiento, fijación del litigio y decreto de pruebas. Puede concentrarse con la de instrucción (art. 372 par.).'),
    ('instruccion', 'Instrucción y juzgamiento (art. 373)', 6, FALSE, FALSE, 'Práctica de pruebas, alegatos (20 min) y sentencia oral.'),
    ('sentencia', 'Sentencia', 7, FALSE, FALSE, 'Sentencia de primera instancia; precisar reparos de apelación a tiempo.'),
    ('apelacion', 'Apelación', 8, FALSE, FALSE, 'Segunda instancia; casación civil arts. 333-349 si aplica (interés económico y causales taxativas).'),
    ('ejecucion', 'Ejecución de la sentencia', 9, TRUE, FALSE, 'Mandamiento de pago, cautelares, liquidación del crédito y remate si aplica (arts. 422 ss., 444-455).'),
    ('terminacion-anticipada', 'Terminación anticipada', 10, TRUE, TRUE, 'Salida: conciliación, transacción, desistimiento o sentencia anticipada.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'civil-verbal'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('conciliacion', 'demanda', 'SIGUIENTE'),
    ('demanda', 'admision-traslado', 'SIGUIENTE'),
    ('admision-traslado', 'contestacion', 'SIGUIENTE'),
    ('contestacion', 'audiencia-inicial', 'SIGUIENTE'),
    ('audiencia-inicial', 'instruccion', 'SIGUIENTE'),
    ('instruccion', 'sentencia', 'SIGUIENTE'),
    ('sentencia', 'apelacion', 'SIGUIENTE'),
    ('apelacion', 'ejecucion', 'SIGUIENTE'),
    ('conciliacion', 'terminacion-anticipada', 'SALIDA_ANTICIPADA'),
    ('demanda', 'terminacion-anticipada', 'SALIDA_ANTICIPADA'),
    ('audiencia-inicial', 'terminacion-anticipada', 'SALIDA_ANTICIPADA'),
    ('contestacion', 'terminacion-anticipada', 'SALIDA_ANTICIPADA')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'civil-verbal'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('conciliacion', 'Poder y documentos del cliente', 'DOCUMENTO', TRUE, 1),
    ('conciliacion', 'Constancia o acta de conciliación', 'DOCUMENTO', TRUE, 2),
    ('conciliacion', 'Verificar si la conciliación es requisito en este asunto', 'ACTUACION', TRUE, 3),
    ('demanda', 'Demanda con anexos', 'DOCUMENTO', TRUE, 1),
    ('demanda', 'Certificado de tradición / documentos del bien si aplica', 'DOCUMENTO', TRUE, 2),
    ('demanda', 'Medidas cautelares solicitadas si aplica', 'ACTUACION', TRUE, 3),
    ('admision-traslado', 'Auto admisorio', 'DOCUMENTO', TRUE, 1),
    ('admision-traslado', 'Notificación al demandado (personal / aviso / emplazamiento)', 'ACTUACION', TRUE, 2),
    ('contestacion', 'Contestación de la demanda', 'DOCUMENTO', TRUE, 1),
    ('contestacion', 'Excepciones previas (escrito separado) y de mérito', 'DOCUMENTO', TRUE, 2),
    ('audiencia-inicial', 'Audiencia inicial art. 372', 'ACTUACION', TRUE, 1),
    ('audiencia-inicial', 'Acta de la audiencia', 'DOCUMENTO', TRUE, 2),
    ('instruccion', 'Práctica de pruebas', 'ACTUACION', TRUE, 1),
    ('instruccion', 'Alegatos de conclusión', 'ACTUACION', TRUE, 2),
    ('sentencia', 'Sentencia', 'DOCUMENTO', TRUE, 1),
    ('sentencia', 'Precisar reparos de apelación en audiencia o en 3 días', 'ACTUACION', TRUE, 2),
    ('apelacion', 'Sustentación de la apelación', 'DOCUMENTO', TRUE, 1),
    ('apelacion', 'Seguimiento a la decisión del tribunal', 'ACTUACION', TRUE, 2),
    ('ejecucion', 'Mandamiento de pago', 'DOCUMENTO', TRUE, 1),
    ('ejecucion', 'Liquidación del crédito', 'ACTUACION', TRUE, 2),
    ('terminacion-anticipada', 'Acta / acuerdo de terminación', 'DOCUMENTO', TRUE, 1)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'civil-verbal'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('conciliacion', 'Audiencia de conciliación', 3, 'MESES', 'ENTRADA_ETAPA', FALSE, 'Ley 2220 art. 60: la audiencia de conciliación se realiza dentro de los 3 meses siguientes a la solicitud (+3 de prórroga).'),
    ('conciliacion', 'Prescripción de la acción', NULL, 'ANOS', 'MANUAL', TRUE, 'Depende de la pretensión (Código Civil/CGP): sin valor único; la solicitud de conciliación la suspende una vez (Ley 2220 art. 56). Fijar manualmente.'),
    ('admision-traslado', 'Traslado al demandado (verbal)', 20, 'HABIL', 'NOTIFICACION', FALSE, 'CGP art. 369: traslado de 20 días en el proceso verbal. Notificación electrónica: la fecha de notificación registrada ya incluye los 2 días hábiles de la Ley 2213.'),
    ('admision-traslado', 'Sentencia de primera instancia', 1, 'ANOS', 'NOTIFICACION', FALSE, 'CGP art. 121: sentencia en 1 año desde la notificación del admisorio al demandado, prorrogable 6 meses; vencido, pérdida de competencia.'),
    ('contestacion', 'Traslado de excepciones de mérito', 5, 'HABIL', 'NOTIFICACION', FALSE, 'CGP art. 370: traslado de 5 días de las excepciones de mérito al demandante.'),
    ('sentencia', 'Reparos de apelación', 3, 'HABIL', 'AUDIENCIA', FALSE, 'CGP art. 322-3: reparos concretos en la audiencia o dentro de los 3 días siguientes; sin reparos, la apelación queda desierta.'),
    ('sentencia', 'Sustentación ante el superior', 5, 'HABIL', 'MANUAL', FALSE, 'Ley 2213 art. 12: sustentación ante el superior en 5 días desde la admisión de la apelación; traslado a no recurrentes 5 días. Fecha disparadora: auto admisorio de la apelación (manual).')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'civil-verbal'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Civil — Verbal sumario [civil-verbal-sumario]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'civil-verbal-sumario', 'Civil — Verbal sumario', t.id, (SELECT s.id FROM subtipo_casos s JOIN tipo_casos t ON t.id = s.id_tipo_caso WHERE t.nombre = 'Civil' AND s.nombre = 'Verbal Sumario'),
       'CGP arts. 390-392', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Civil'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('conciliacion', 'Conciliación prejudicial', 1, FALSE, FALSE, 'Requisito de procedibilidad si el asunto es conciliable (Ley 2220 arts. 67-68).'),
    ('demanda', 'Demanda', 2, FALSE, FALSE, 'Única instancia (art. 390): asuntos de mínima cuantía y los listados en el art. 390.'),
    ('admision-traslado', 'Admisión y traslado', 3, FALSE, FALSE, 'Excepciones previas por reposición contra el admisorio (art. 391).'),
    ('audiencia-unica', 'Audiencia única (art. 392)', 4, FALSE, FALSE, 'Una sola audiencia: conciliación, pruebas, alegatos y sentencia; o sentencia escrita anticipada si basta la prueba documental.'),
    ('sentencia', 'Sentencia (única instancia)', 5, FALSE, FALSE, 'Sin apelación ordinaria por ser única instancia; verificar recursos procedentes según el asunto.'),
    ('ejecucion', 'Ejecución / cierre', 6, TRUE, FALSE, 'Ejecución de lo ordenado en la sentencia.'),
    ('terminacion-anticipada', 'Terminación anticipada', 7, TRUE, TRUE, 'Salida: conciliación, transacción o desistimiento.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'civil-verbal-sumario'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('conciliacion', 'demanda', 'SIGUIENTE'),
    ('demanda', 'admision-traslado', 'SIGUIENTE'),
    ('admision-traslado', 'audiencia-unica', 'SIGUIENTE'),
    ('audiencia-unica', 'sentencia', 'SIGUIENTE'),
    ('sentencia', 'ejecucion', 'SIGUIENTE'),
    ('conciliacion', 'terminacion-anticipada', 'SALIDA_ANTICIPADA'),
    ('audiencia-unica', 'terminacion-anticipada', 'SALIDA_ANTICIPADA')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'civil-verbal-sumario'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('conciliacion', 'Constancia o acta de conciliación', 'DOCUMENTO', TRUE, 1),
    ('conciliacion', 'Poder y documentos del cliente', 'DOCUMENTO', TRUE, 2),
    ('demanda', 'Demanda con anexos', 'DOCUMENTO', TRUE, 1),
    ('admision-traslado', 'Auto admisorio', 'DOCUMENTO', TRUE, 1),
    ('admision-traslado', 'Notificación al demandado', 'ACTUACION', TRUE, 2),
    ('audiencia-unica', 'Audiencia única art. 392', 'ACTUACION', TRUE, 1),
    ('audiencia-unica', 'Pruebas documentales completas', 'DOCUMENTO', TRUE, 2),
    ('sentencia', 'Sentencia', 'DOCUMENTO', TRUE, 1),
    ('ejecucion', 'Seguimiento al cumplimiento', 'ACTUACION', TRUE, 1),
    ('terminacion-anticipada', 'Acta / acuerdo de terminación', 'DOCUMENTO', TRUE, 1)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'civil-verbal-sumario'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('conciliacion', 'Prescripción de la acción', NULL, 'ANOS', 'MANUAL', TRUE, 'Depende de la pretensión: sin valor único; la conciliación la suspende una vez (Ley 2220 art. 56).'),
    ('admision-traslado', 'Traslado al demandado (sumario)', 10, 'HABIL', 'NOTIFICACION', FALSE, 'CGP art. 391: traslado de 10 días en el verbal sumario.'),
    ('admision-traslado', 'Traslado de excepciones de mérito', 3, 'HABIL', 'NOTIFICACION', FALSE, 'CGP art. 391: traslado de 3 días de las excepciones de mérito.'),
    ('admision-traslado', 'Sentencia de primera instancia', 1, 'ANOS', 'NOTIFICACION', FALSE, 'CGP art. 121: 1 año desde la notificación del admisorio, prorrogable 6 meses.')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'civil-verbal-sumario'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Civil — Proceso ejecutivo [civil-ejecutivo]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'civil-ejecutivo', 'Civil — Proceso ejecutivo', t.id, (SELECT s.id FROM subtipo_casos s JOIN tipo_casos t ON t.id = s.id_tipo_caso WHERE t.nombre = 'Civil' AND s.nombre = 'Ejecutivo'),
       'CGP arts. 422-455', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Civil'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('demanda-mandamiento', 'Demanda ejecutiva', 1, FALSE, FALSE, 'Título ejecutivo claro, expreso y exigible (art. 422); cautelares con la demanda.'),
    ('mandamiento-traslado', 'Mandamiento de pago y traslado', 2, FALSE, FALSE, 'Notificación del mandamiento al ejecutado.'),
    ('excepciones-audiencia', 'Excepciones y audiencia', 3, FALSE, FALSE, 'Si excepciona: traslado al ejecutante y audiencia (arts. 372-373 en lo pertinente). Si no: seguir adelante la ejecución (art. 440).'),
    ('sentencia', 'Sentencia / seguir adelante', 4, FALSE, FALSE, 'Sentencia o auto que ordena seguir adelante la ejecución (art. 440).'),
    ('liquidacion-remate', 'Liquidación, avalúo y remate', 5, FALSE, FALSE, 'Liquidación del crédito, avalúo y remate de bienes (arts. 444-455).'),
    ('pago-cierre', 'Pago y cierre', 6, TRUE, FALSE, 'Pago total, entrega de dineros y levantamiento de cautelares.'),
    ('pago-voluntario', 'Pago / acuerdo anticipado', 7, TRUE, TRUE, 'Salida: pago voluntario o acuerdo de pago antes de la sentencia.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'civil-ejecutivo'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('demanda-mandamiento', 'mandamiento-traslado', 'SIGUIENTE'),
    ('mandamiento-traslado', 'excepciones-audiencia', 'SIGUIENTE'),
    ('excepciones-audiencia', 'sentencia', 'SIGUIENTE'),
    ('sentencia', 'liquidacion-remate', 'SIGUIENTE'),
    ('liquidacion-remate', 'pago-cierre', 'SIGUIENTE'),
    ('mandamiento-traslado', 'pago-voluntario', 'SALIDA_ANTICIPADA'),
    ('excepciones-audiencia', 'pago-voluntario', 'SALIDA_ANTICIPADA')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'civil-ejecutivo'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('demanda-mandamiento', 'Título ejecutivo original', 'DOCUMENTO', TRUE, 1),
    ('demanda-mandamiento', 'Demanda ejecutiva con anexos', 'DOCUMENTO', TRUE, 2),
    ('demanda-mandamiento', 'Medidas cautelares (embargo/secuestro)', 'ACTUACION', TRUE, 3),
    ('mandamiento-traslado', 'Mandamiento de pago', 'DOCUMENTO', TRUE, 1),
    ('mandamiento-traslado', 'Notificación al ejecutado', 'ACTUACION', TRUE, 2),
    ('excepciones-audiencia', 'Escrito de excepciones / respuesta', 'DOCUMENTO', TRUE, 1),
    ('excepciones-audiencia', 'Audiencia de excepciones si aplica', 'ACTUACION', TRUE, 2),
    ('sentencia', 'Sentencia o auto de seguir adelante', 'DOCUMENTO', TRUE, 1),
    ('liquidacion-remate', 'Liquidación del crédito', 'DOCUMENTO', TRUE, 1),
    ('liquidacion-remate', 'Avalúo y diligencia de remate si aplica', 'ACTUACION', TRUE, 2),
    ('pago-cierre', 'Verificar pago total y levantar cautelares', 'ACTUACION', TRUE, 1),
    ('pago-voluntario', 'Acuerdo de pago o constancia de pago', 'DOCUMENTO', TRUE, 1)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'civil-ejecutivo'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('demanda-mandamiento', 'Prescripción de la acción cambiaria directa', 3, 'ANOS', 'HECHO', TRUE, 'Código de Comercio art. 789: la acción cambiaria directa prescribe en 3 años desde el vencimiento del título (fecha del hecho = vencimiento). Regreso: 1 año. Verificar el tipo de título.'),
    ('mandamiento-traslado', 'Plazo para pagar', 5, 'HABIL', 'NOTIFICACION', FALSE, 'CGP art. 431: 5 días para pagar desde la notificación del mandamiento.'),
    ('mandamiento-traslado', 'Excepciones de mérito', 10, 'HABIL', 'NOTIFICACION', FALSE, 'CGP art. 442-1: 10 días para proponer excepciones de mérito.'),
    ('mandamiento-traslado', 'Reposición por defectos del título', 3, 'HABIL', 'NOTIFICACION', FALSE, 'CGP arts. 430 y 442-3: 3 días de reposición por defectos formales del título o excepciones previas.'),
    ('excepciones-audiencia', 'Traslado de excepciones al ejecutante', 10, 'HABIL', 'NOTIFICACION', FALSE, 'CGP art. 443: traslado de 10 días de las excepciones al ejecutante.')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'civil-ejecutivo'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Civil — Proceso monitorio [civil-monitorio]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'civil-monitorio', 'Civil — Proceso monitorio', t.id, (SELECT s.id FROM subtipo_casos s JOIN tipo_casos t ON t.id = s.id_tipo_caso WHERE t.nombre = 'Civil' AND s.nombre = 'Monitorio'),
       'CGP arts. 419-421', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Civil'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('demanda', 'Demanda monitoria', 1, FALSE, FALSE, 'Solo mínima cuantía, deuda dineraria contractual determinada y exigible (arts. 419-421). Sin conciliación previa (excepción Ley 2220 art. 67).'),
    ('requerimiento', 'Requerimiento de pago', 2, FALSE, FALSE, 'Notificación PERSONAL obligatoria del requerimiento; sin emplazamiento ni reconvención.'),
    ('sentencia-titulo', 'Sentencia que constituye título', 3, FALSE, FALSE, 'Sin oposición: sentencia que constituye título ejecutivo y se ejecuta en el mismo expediente.'),
    ('ejecucion', 'Ejecución / cierre', 4, TRUE, FALSE, 'Ejecución del título constituido hasta el pago.'),
    ('conversion-sumario', 'Conversión a verbal sumario', 5, TRUE, TRUE, 'Conversión: con oposición del deudor el monitorio se convierte en verbal sumario (art. 421). Continúa en ese flujo: ajustar el subtipo del caso y asignar el flujo verbal sumario.'),
    ('pago-voluntario', 'Pago voluntario', 6, TRUE, TRUE, 'Salida: el deudor paga dentro del término del requerimiento.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'civil-monitorio'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('demanda', 'requerimiento', 'SIGUIENTE'),
    ('requerimiento', 'sentencia-titulo', 'SIGUIENTE'),
    ('sentencia-titulo', 'ejecucion', 'SIGUIENTE'),
    ('requerimiento', 'conversion-sumario', 'CONVERSION'),
    ('requerimiento', 'pago-voluntario', 'SALIDA_ANTICIPADA')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'civil-monitorio'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('demanda', 'Demanda monitoria con documentos de la deuda', 'DOCUMENTO', TRUE, 1),
    ('demanda', 'Verificar mínima cuantía y origen contractual', 'ACTUACION', TRUE, 2),
    ('requerimiento', 'Auto de requerimiento', 'DOCUMENTO', TRUE, 1),
    ('requerimiento', 'Notificación personal al deudor', 'ACTUACION', TRUE, 2),
    ('sentencia-titulo', 'Sentencia constitutiva de título', 'DOCUMENTO', TRUE, 1),
    ('ejecucion', 'Seguimiento a la ejecución y pago', 'ACTUACION', TRUE, 1),
    ('conversion-sumario', 'Escrito de oposición del deudor', 'DOCUMENTO', TRUE, 1),
    ('conversion-sumario', 'Cambiar subtipo a Verbal Sumario y asignar su flujo', 'ACTUACION', TRUE, 2),
    ('pago-voluntario', 'Constancia de pago', 'DOCUMENTO', TRUE, 1)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'civil-monitorio'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('demanda', 'Prescripción de la obligación', NULL, 'ANOS', 'MANUAL', TRUE, 'Depende de la obligación contractual: sin valor único; fijar manualmente desde la exigibilidad.'),
    ('requerimiento', 'Pagar u oponerse', 10, 'HABIL', 'NOTIFICACION', FALSE, 'CGP art. 421: 10 días para pagar u oponerse con razones y pruebas desde la notificación personal.')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'civil-monitorio'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Laboral — Ley 2452 de 2025 [laboral-2452]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'laboral-2452', 'Laboral — Ley 2452 de 2025', t.id, NULL,
       'Ley 2452/2025', DATE '2026-04-06', NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Laboral'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('reclamacion', 'Reclamación y conciliación', 1, FALSE, FALSE, 'Conciliación NO es requisito de procedibilidad (art. 19 Ley 2452; Ley 2220 art. 67 par. 1). El reclamo escrito recibido por el empleador interrumpe la prescripción una sola vez (CST art. 489).'),
    ('demanda', 'Demanda', 2, FALSE, FALSE, 'Demanda laboral (art. 61 Ley 2452) con anexos y cuantía en SMLMV (municipal ≤40, circuito >40, art. 13; sin única instancia).'),
    ('admision', 'Admisión / inadmisión', 3, FALSE, FALSE, 'Admisión o inadmisión con plazo para subsanar (art. 66).'),
    ('traslado', 'Traslado y contestación', 4, FALSE, FALSE, 'Traslado común surtido con envío electrónico; la notificación se entiende 2 días hábiles después (art. 209). Contestación defectuosa: 5 días para corregir o se tiene por no contestada.'),
    ('audiencia-inicial', 'Audiencia inicial (art. 258)', 5, FALSE, FALSE, 'Conciliación, excepciones previas, saneamiento, fijación del litigio y decreto de pruebas. Inasistencia: presunciones en contra y multa al apoderado.'),
    ('tramite-juzgamiento', 'Trámite y juzgamiento (art. 259)', 6, FALSE, FALSE, 'Pruebas, alegatos y sentencia oral.'),
    ('sentencia-anticipada', 'Sentencia anticipada (art. 260)', 7, FALSE, TRUE, 'Vía anticipada: puro derecho, solo documental, allanamiento, cosa juzgada/conciliación/transacción/legitimación/caducidad, o petición de parte.'),
    ('apelacion', 'Apelación', 8, FALSE, FALSE, 'Apelación oral en la audiencia de sentencia y sustentación escrita; sin sustentación, desierta (art. 230). Segunda instancia art. 261.'),
    ('consulta-casacion', 'Consulta / casación', 9, FALSE, FALSE, 'Consulta cuando la sentencia es adversa al trabajador/pensionado/afiliado y no apeló (art. 231). Casación: interés ≥150 SMLMV (arts. 239-249).'),
    ('ejecucion', 'Ejecución', 10, TRUE, FALSE, 'Mandamiento, liquidación y pago de la condena.'),
    ('terminacion-anticipada', 'Terminación anticipada', 11, TRUE, TRUE, 'Salida: conciliación, transacción o desistimiento.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'laboral-2452'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('reclamacion', 'demanda', 'SIGUIENTE'),
    ('demanda', 'admision', 'SIGUIENTE'),
    ('admision', 'traslado', 'SIGUIENTE'),
    ('traslado', 'audiencia-inicial', 'SIGUIENTE'),
    ('audiencia-inicial', 'tramite-juzgamiento', 'SIGUIENTE'),
    ('tramite-juzgamiento', 'apelacion', 'SIGUIENTE'),
    ('apelacion', 'consulta-casacion', 'SIGUIENTE'),
    ('consulta-casacion', 'ejecucion', 'SIGUIENTE'),
    ('reclamacion', 'terminacion-anticipada', 'SALIDA_ANTICIPADA'),
    ('audiencia-inicial', 'terminacion-anticipada', 'SALIDA_ANTICIPADA'),
    ('audiencia-inicial', 'sentencia-anticipada', 'SALIDA_ANTICIPADA'),
    ('sentencia-anticipada', 'apelacion', 'SIGUIENTE'),
    ('traslado', 'sentencia-anticipada', 'SALIDA_ANTICIPADA')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'laboral-2452'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('reclamacion', 'Liquidación de prestaciones y derechos reclamados', 'DOCUMENTO', TRUE, 1),
    ('reclamacion', 'Reclamación escrita con acuse de recibo si se presentó', 'DOCUMENTO', TRUE, 2),
    ('reclamacion', 'Contrato, desprendibles e historia laboral', 'DOCUMENTO', TRUE, 3),
    ('demanda', 'Demanda con anexos', 'DOCUMENTO', TRUE, 1),
    ('demanda', 'Poder', 'DOCUMENTO', TRUE, 2),
    ('admision', 'Auto admisorio o inadmisorio', 'DOCUMENTO', TRUE, 1),
    ('traslado', 'Contestación de la demanda', 'DOCUMENTO', TRUE, 1),
    ('traslado', 'Verificar notificación electrónica y su fecha', 'ACTUACION', TRUE, 2),
    ('audiencia-inicial', 'Audiencia inicial art. 258', 'ACTUACION', TRUE, 1),
    ('audiencia-inicial', 'Acta de la audiencia', 'DOCUMENTO', TRUE, 2),
    ('tramite-juzgamiento', 'Práctica de pruebas', 'ACTUACION', TRUE, 1),
    ('tramite-juzgamiento', 'Alegatos de conclusión', 'ACTUACION', TRUE, 2),
    ('sentencia-anticipada', 'Sentencia anticipada', 'DOCUMENTO', TRUE, 1),
    ('apelacion', 'Interponer apelación oral en audiencia', 'ACTUACION', TRUE, 1),
    ('apelacion', 'Sustentación escrita de la apelación', 'DOCUMENTO', TRUE, 2),
    ('consulta-casacion', 'Verificar consulta y procedencia de casación (≥150 SMLMV)', 'ACTUACION', TRUE, 1),
    ('ejecucion', 'Mandamiento ejecutivo laboral', 'DOCUMENTO', TRUE, 1),
    ('ejecucion', 'Liquidación y seguimiento al pago', 'ACTUACION', TRUE, 2),
    ('terminacion-anticipada', 'Acta / acuerdo de terminación', 'DOCUMENTO', TRUE, 1)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'laboral-2452'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('reclamacion', 'Prescripción de derechos laborales', 3, 'ANOS', 'HECHO', TRUE, 'CST art. 488: 3 años desde la exigibilidad de cada prestación (fecha del hecho = exigibilidad/terminación según el derecho). Reclamo escrito la interrumpe una vez (art. 489); la demanda, si el admisorio se notifica en 1 año (CGP art. 94).'),
    ('admision', 'Subsanar la demanda', 5, 'HABIL', 'NOTIFICACION', FALSE, 'Ley 2452 art. 66: 5 días para subsanar la demanda inadmitida.'),
    ('traslado', 'Traslado al demandado', 10, 'HABIL', 'NOTIFICACION', FALSE, 'Ley 2452 art. 255: traslado común de 10 días. La fecha de notificación registrada ya incluye los 2 días hábiles del art. 209.'),
    ('audiencia-inicial', 'Audiencia de trámite y juzgamiento', 3, 'MESES', 'ENTRADA_ETAPA', FALSE, 'Ley 2452 art. 259: la audiencia de trámite y juzgamiento se realiza dentro de los 3 meses siguientes a la inicial.'),
    ('apelacion', 'Sustentación escrita de la apelación', 5, 'HABIL', 'AUDIENCIA', FALSE, 'Ley 2452 art. 230: sustentación escrita en 5 días desde la audiencia de sentencia; si la notificación fue fuera de audiencia, interponer y sustentar en 3 días.'),
    ('apelacion', 'Alegatos en segunda instancia', 5, 'HABIL', 'MANUAL', FALSE, 'Ley 2452 art. 261: traslado de 5 días para alegar en segunda instancia si no hay pruebas. Fecha disparadora: auto que corre traslado (manual).')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'laboral-2452'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Laboral — Régimen anterior (CPTSS) [laboral-anterior]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'laboral-anterior', 'Laboral — Régimen anterior (CPTSS)', t.id, NULL,
       'Decreto-Ley 2158/1948 (CPTSS), procesos anteriores al 6-abr-2026', NULL, DATE '2026-04-05', NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Laboral'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('reclamacion', 'Reclamación / conciliación', 1, FALSE, FALSE, 'Reclamación escrita que interrumpe la prescripción una vez (CST art. 489); conciliación si aplica.'),
    ('demanda', 'Demanda', 2, FALSE, FALSE, 'Demanda ante juez laboral (única instancia en los asuntos del régimen anterior).'),
    ('admision-traslado', 'Admisión y traslado', 3, FALSE, FALSE, 'Traslado ordinario del régimen anterior.'),
    ('audiencia-77', 'Audiencia art. 77 CPTSS', 4, FALSE, FALSE, 'Conciliación, decisión de excepciones previas, saneamiento y fijación del litigio (solo régimen anterior).'),
    ('audiencia-80', 'Audiencia art. 80 CPTSS', 5, FALSE, FALSE, 'Trámite y juzgamiento: pruebas, alegatos y sentencia (solo régimen anterior).'),
    ('apelacion', 'Apelación', 6, FALSE, FALSE, 'Apelación según el régimen anterior; consulta si aplica.'),
    ('casacion', 'Casación / consulta', 7, FALSE, FALSE, 'Casación laboral del régimen anterior (interés según norma vigente al radicar).'),
    ('ejecucion', 'Ejecución', 8, TRUE, FALSE, 'Mandamiento, liquidación y pago.'),
    ('terminacion-anticipada', 'Terminación anticipada', 9, TRUE, TRUE, 'Salida: conciliación, transacción o desistimiento.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'laboral-anterior'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('reclamacion', 'demanda', 'SIGUIENTE'),
    ('demanda', 'admision-traslado', 'SIGUIENTE'),
    ('admision-traslado', 'audiencia-77', 'SIGUIENTE'),
    ('audiencia-77', 'audiencia-80', 'SIGUIENTE'),
    ('audiencia-80', 'apelacion', 'SIGUIENTE'),
    ('apelacion', 'casacion', 'SIGUIENTE'),
    ('casacion', 'ejecucion', 'SIGUIENTE'),
    ('reclamacion', 'terminacion-anticipada', 'SALIDA_ANTICIPADA'),
    ('audiencia-77', 'terminacion-anticipada', 'SALIDA_ANTICIPADA')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'laboral-anterior'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('reclamacion', 'Liquidación de prestaciones', 'DOCUMENTO', TRUE, 1),
    ('reclamacion', 'Reclamación escrita con acuse si se presentó', 'DOCUMENTO', TRUE, 2),
    ('demanda', 'Demanda con anexos', 'DOCUMENTO', TRUE, 1),
    ('demanda', 'Poder', 'DOCUMENTO', TRUE, 2),
    ('admision-traslado', 'Auto admisorio', 'DOCUMENTO', TRUE, 1),
    ('admision-traslado', 'Notificación al demandado', 'ACTUACION', TRUE, 2),
    ('audiencia-77', 'Audiencia art. 77', 'ACTUACION', TRUE, 1),
    ('audiencia-77', 'Acta de la audiencia', 'DOCUMENTO', TRUE, 2),
    ('audiencia-80', 'Pruebas y alegatos', 'ACTUACION', TRUE, 1),
    ('audiencia-80', 'Sentencia', 'DOCUMENTO', TRUE, 2),
    ('apelacion', 'Sustentación de la apelación', 'DOCUMENTO', TRUE, 1),
    ('casacion', 'Verificar procedencia de casación y consulta', 'ACTUACION', TRUE, 1),
    ('ejecucion', 'Seguimiento al pago de la condena', 'ACTUACION', TRUE, 1),
    ('terminacion-anticipada', 'Acta / acuerdo de terminación', 'DOCUMENTO', TRUE, 1)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'laboral-anterior'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('reclamacion', 'Prescripción de derechos laborales', 3, 'ANOS', 'HECHO', TRUE, 'CST art. 488: 3 años desde la exigibilidad de cada prestación (fecha del hecho = exigibilidad/terminación).'),
    ('admision-traslado', 'Traslado al demandado (ordinario)', 10, 'HABIL', 'NOTIFICACION', FALSE, 'CPTSS: traslado de 10 días en el proceso ordinario laboral del régimen anterior.')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'laboral-anterior'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Laboral — Fuero sindical / estabilidad reforzada [laboral-fuero-sindical]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'laboral-fuero-sindical', 'Laboral — Fuero sindical / estabilidad reforzada', t.id, (SELECT s.id FROM subtipo_casos s JOIN tipo_casos t ON t.id = s.id_tipo_caso WHERE t.nombre = 'Laboral' AND s.nombre = 'Fuero Sindical'),
       'Ley 2452/2025 arts. 292-300', DATE '2026-04-06', NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Laboral'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('demanda', 'Demanda especial de fuero', 1, FALSE, FALSE, 'Proceso especial preferente (arts. 292-299). La estabilidad reforzada (maternidad, discapacidad, prepensión, acoso, circunstancial) va por esta vía (art. 300); los perjuicios, por el ordinario. No conciliar sin anuencia sindical (art. 294).'),
    ('admision-traslado', 'Admisión y traslado', 2, FALSE, FALSE, 'Traslado corto del proceso especial.'),
    ('audiencia-concentrada', 'Audiencia concentrada', 3, FALSE, FALSE, 'Audiencia concentrada del proceso especial preferente.'),
    ('sentencia', 'Sentencia', 4, FALSE, FALSE, 'Decisión sobre reintegro / autorización de despido según el caso.'),
    ('apelacion', 'Apelación', 5, FALSE, FALSE, 'Apelación en efecto suspensivo; el tribunal resuelve en plazo corto.'),
    ('ejecucion', 'Reintegro / ejecución', 6, TRUE, FALSE, 'Reintegro y pago de salarios dejados de percibir, o cierre según el fallo.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'laboral-fuero-sindical'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('demanda', 'admision-traslado', 'SIGUIENTE'),
    ('admision-traslado', 'audiencia-concentrada', 'SIGUIENTE'),
    ('audiencia-concentrada', 'sentencia', 'SIGUIENTE'),
    ('sentencia', 'apelacion', 'SIGUIENTE'),
    ('apelacion', 'ejecucion', 'SIGUIENTE')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'laboral-fuero-sindical'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('demanda', 'Demanda con prueba del fuero / estabilidad invocada', 'DOCUMENTO', TRUE, 1),
    ('demanda', 'Comunicación al sindicato si aplica', 'DOCUMENTO', TRUE, 2),
    ('admision-traslado', 'Auto admisorio', 'DOCUMENTO', TRUE, 1),
    ('admision-traslado', 'Notificación al demandado', 'ACTUACION', TRUE, 2),
    ('audiencia-concentrada', 'Audiencia concentrada', 'ACTUACION', TRUE, 1),
    ('audiencia-concentrada', 'Pruebas del fuero y del despido', 'DOCUMENTO', TRUE, 2),
    ('sentencia', 'Sentencia', 'DOCUMENTO', TRUE, 1),
    ('apelacion', 'Sustentación de la apelación', 'DOCUMENTO', TRUE, 1),
    ('ejecucion', 'Verificar reintegro y pagos ordenados', 'ACTUACION', TRUE, 1)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'laboral-fuero-sindical'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('demanda', 'Prescripción de la acción de fuero', 1, 'ANOS', 'HECHO', TRUE, 'Ley 2452 arts. 292-299: prescripción de 1 año para las acciones del fuero sindical desde el hecho (despido/traslado). Para reintegro por estabilidad reforzada (art. 300) la prescripción es de 2 años desde la terminación: verificar cuál pretensión se ejerce.'),
    ('admision-traslado', 'Traslado al demandado (fuero)', 5, 'HABIL', 'NOTIFICACION', FALSE, 'Ley 2452 arts. 292-299: traslado de 5 días en el proceso especial de fuero sindical.'),
    ('apelacion', 'Decisión del tribunal', 5, 'HABIL', 'ENTRADA_ETAPA', FALSE, 'Ley 2452 arts. 292-299: el tribunal resuelve la apelación del fuero en 5 días.')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'laboral-fuero-sindical'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Familia — Proceso judicial [familia-judicial]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'familia-judicial', 'Familia — Proceso judicial', t.id, NULL,
       'CGP, Código Civil, Ley 2220/2022, Ley 2442/2024', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Familia'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('conciliacion', 'Conciliación previa', 1, FALSE, FALSE, 'Requisito en custodia/visitas, alimentos, unión marital y sociedad patrimonial, separación de bienes/cuerpos, patria potestad y dirección del hogar (Ley 2220 art. 69). Alimentos ya fijados: revisión ante el mismo juez y expediente (CGP art. 390 par. 2).'),
    ('demanda', 'Demanda', 2, FALSE, FALSE, 'Verbal (20 días): divorcio contencioso y cesación de efectos civiles (art. 388), nulidad de matrimonio (387), filiación (386), unión marital. Verbal sumario (10 días, art. 390): alimentos, patria potestad, dirección del hogar, salida de menores. Divorcio unilateral causal 10 (Ley 2442/2024): demanda con propuesta de divorcio.'),
    ('admision-traslado', 'Admisión y traslado', 3, FALSE, FALSE, 'Traslado según el trámite; alimentos provisionales desde la admisión si aplica. Filiación: ADN de oficio en el admisorio (art. 386).'),
    ('audiencias', 'Audiencias', 4, FALSE, FALSE, 'Audiencia inicial (372) e instrucción (373) en verbal; audiencia única (392) en sumario. Intervención del defensor de familia / ICBF con menores.'),
    ('sentencia', 'Sentencia', 5, FALSE, FALSE, 'Custodia, alimentos, visitas, disolución y liquidación de sociedad conyugal si aplica (liquidatorio arts. 523 ss. tras la sentencia).'),
    ('apelacion', 'Apelación', 6, FALSE, FALSE, 'Segunda instancia ante el tribunal de familia (única instancia en verbal sumario).'),
    ('ejecucion-revision', 'Ejecución / revisión', 7, TRUE, FALSE, 'Cuotas alimentarias, ejecutivo de alimentos (arts. 422, 431, 442), incidentes de aumento/disminución, liquidación de sociedad conyugal.'),
    ('terminacion-anticipada', 'Acuerdo / terminación anticipada', 8, TRUE, TRUE, 'Salida: conciliación o acuerdo aprobado por el juez.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'familia-judicial'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('conciliacion', 'demanda', 'SIGUIENTE'),
    ('demanda', 'admision-traslado', 'SIGUIENTE'),
    ('admision-traslado', 'audiencias', 'SIGUIENTE'),
    ('audiencias', 'sentencia', 'SIGUIENTE'),
    ('sentencia', 'apelacion', 'SIGUIENTE'),
    ('apelacion', 'ejecucion-revision', 'SIGUIENTE'),
    ('conciliacion', 'terminacion-anticipada', 'SALIDA_ANTICIPADA'),
    ('audiencias', 'terminacion-anticipada', 'SALIDA_ANTICIPADA')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'familia-judicial'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('conciliacion', 'Registros civiles (nacimiento/matrimonio)', 'DOCUMENTO', TRUE, 1),
    ('conciliacion', 'Acta o constancia de conciliación', 'DOCUMENTO', TRUE, 2),
    ('conciliacion', 'Verificar si la conciliación es requisito en este asunto', 'ACTUACION', TRUE, 3),
    ('demanda', 'Demanda con anexos', 'DOCUMENTO', TRUE, 1),
    ('demanda', 'Propuesta de divorcio si es causal 10 (Ley 2442/2024)', 'DOCUMENTO', TRUE, 2),
    ('demanda', 'Medidas provisionales: alimentos, visitas, custodia', 'ACTUACION', TRUE, 3),
    ('admision-traslado', 'Auto admisorio', 'DOCUMENTO', TRUE, 1),
    ('admision-traslado', 'Notificación al demandado', 'ACTUACION', TRUE, 2),
    ('audiencias', 'Audiencias del proceso', 'ACTUACION', TRUE, 1),
    ('audiencias', 'Concepto del defensor de familia / visita social si aplica', 'DOCUMENTO', TRUE, 2),
    ('audiencias', 'Pruebas y alegatos', 'ACTUACION', TRUE, 3),
    ('sentencia', 'Sentencia', 'DOCUMENTO', TRUE, 1),
    ('sentencia', 'Precisar reparos de apelación en 3 días si se apela', 'ACTUACION', TRUE, 2),
    ('apelacion', 'Sustentación de la apelación', 'DOCUMENTO', TRUE, 1),
    ('ejecucion-revision', 'Seguimiento a cuotas y visitas', 'ACTUACION', TRUE, 1),
    ('ejecucion-revision', 'Ejecutivo de alimentos si hay incumplimiento', 'ACTUACION', TRUE, 2),
    ('terminacion-anticipada', 'Acta de conciliación / acuerdo aprobado', 'DOCUMENTO', TRUE, 1)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'familia-judicial'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('conciliacion', 'Prescripción / caducidad de la pretensión', NULL, 'ANOS', 'MANUAL', TRUE, 'Depende de la pretensión (p. ej. reparaciones del divorcio: 2 años, art. 156 C. Civil): sin valor único; fijar manualmente.'),
    ('admision-traslado', 'Traslado verbal (divorcio, filiación, unión marital)', 20, 'HABIL', 'NOTIFICACION', FALSE, 'CGP arts. 369, 386-388: traslado de 20 días en el verbal de familia.'),
    ('admision-traslado', 'Traslado verbal sumario (alimentos, custodia)', 10, 'HABIL', 'NOTIFICACION', FALSE, 'CGP art. 391: traslado de 10 días en el verbal sumario (art. 390).'),
    ('admision-traslado', 'Traslado del dictamen de ADN (filiación)', 3, 'HABIL', 'NOTIFICACION', FALSE, 'CGP art. 386: traslado de 3 días del dictamen de ADN para aclaración o nuevo dictamen; la renuencia presume la paternidad.'),
    ('sentencia', 'Reparos de apelación', 3, 'HABIL', 'AUDIENCIA', FALSE, 'CGP art. 322-3: reparos en audiencia o en 3 días; sustentación ante el superior en 5 días (Ley 2213 art. 12).')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'familia-judicial'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Familia — Divorcio / cesación notarial [familia-notarial]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'familia-notarial', 'Familia — Divorcio / cesación notarial', t.id, (SELECT s.id FROM subtipo_casos s JOIN tipo_casos t ON t.id = s.id_tipo_caso WHERE t.nombre = 'Familia' AND s.nombre = 'Familia Notarial'),
       'Ley 962/2005 art. 34, Decreto 4436/2005', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Familia'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('solicitud', 'Solicitud ante notaría', 1, FALSE, FALSE, 'Solo mutuo acuerdo, con abogado; escritura pública de divorcio o cesación de efectos civiles.'),
    ('concepto-defensor', 'Concepto del defensor de familia', 2, FALSE, FALSE, 'Con hijos menores, el defensor de familia conceptúa sobre custodia, visitas y alimentos.'),
    ('escritura-registro', 'Escritura pública y registro', 3, FALSE, FALSE, 'Otorgamiento de la escritura y registro en el registro civil de matrimonio y nacimiento.'),
    ('cierre', 'Cierre', 4, TRUE, FALSE, 'Trámite terminado; liquidación de sociedad conyugal si quedó pendiente va por vía judicial o notarial separada.'),
    ('desistimiento', 'Desistimiento', 5, TRUE, TRUE, 'Salida: las partes desisten o vence el plazo sin otorgar la escritura.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'familia-notarial'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('solicitud', 'concepto-defensor', 'SIGUIENTE'),
    ('concepto-defensor', 'escritura-registro', 'SIGUIENTE'),
    ('escritura-registro', 'cierre', 'SIGUIENTE'),
    ('solicitud', 'desistimiento', 'SALIDA_ANTICIPADA'),
    ('concepto-defensor', 'desistimiento', 'SALIDA_ANTICIPADA')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'familia-notarial'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('solicitud', 'Solicitud con acuerdo de las partes', 'DOCUMENTO', TRUE, 1),
    ('solicitud', 'Registros civiles y poder del abogado', 'DOCUMENTO', TRUE, 2),
    ('concepto-defensor', 'Remitir expediente al defensor de familia', 'ACTUACION', TRUE, 1),
    ('concepto-defensor', 'Concepto del defensor', 'DOCUMENTO', TRUE, 2),
    ('escritura-registro', 'Escritura pública de divorcio/cesación', 'DOCUMENTO', TRUE, 1),
    ('escritura-registro', 'Registro en notaría / registraduría', 'ACTUACION', TRUE, 2),
    ('cierre', 'Entregar copias al cliente y cerrar', 'ACTUACION', TRUE, 1),
    ('desistimiento', 'Constancia de desistimiento', 'DOCUMENTO', TRUE, 1)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'familia-notarial'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('concepto-defensor', 'Concepto del defensor de familia', 15, 'HABIL', 'ENTRADA_ETAPA', FALSE, 'Decreto 4436/2005: con menores, el defensor de familia conceptúa en 15 días.'),
    ('concepto-defensor', 'Otorgamiento de la escritura', 2, 'MESES', 'ENTRADA_ETAPA', FALSE, 'Decreto 4436/2005: si en 2 meses no se otorga la escritura, se entiende desistido el trámite.')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'familia-notarial'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Familia — Medida de protección [familia-medida-proteccion]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'familia-medida-proteccion', 'Familia — Medida de protección', t.id, (SELECT s.id FROM subtipo_casos s JOIN tipo_casos t ON t.id = s.id_tipo_caso WHERE t.nombre = 'Familia' AND s.nombre = 'Medida de Protección'),
       'Ley 294/1996, Ley 1257/2008, Ley 2126/2021', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Familia'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('solicitud', 'Solicitud ante comisaría de familia', 1, FALSE, FALSE, 'Medida de protección por violencia intrafamiliar (Ley 294 art. 4, mod. Ley 1257 art. 16; Ley 2126/2021). Paralela a la denuncia penal si aplica.'),
    ('provisionales', 'Medidas provisionales', 2, FALSE, FALSE, 'Medidas provisionales urgentes de la comisaría (desalojo, prohibición de acercamiento, alimentos provisionales).'),
    ('audiencia-fallo', 'Audiencia y fallo', 3, FALSE, FALSE, 'Audiencia con las partes y fallo de la comisaría; incumplimiento: arresto y multa.'),
    ('apelacion', 'Apelación ante juez de familia', 4, FALSE, FALSE, 'Apelación del fallo de la comisaría ante el juez de familia.'),
    ('seguimiento', 'Seguimiento y cierre', 5, TRUE, FALSE, 'Verificación de cumplimiento y cierre; denuncia penal paralela si hay delito.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'familia-medida-proteccion'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('solicitud', 'provisionales', 'SIGUIENTE'),
    ('provisionales', 'audiencia-fallo', 'SIGUIENTE'),
    ('audiencia-fallo', 'apelacion', 'SIGUIENTE'),
    ('apelacion', 'seguimiento', 'SIGUIENTE')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'familia-medida-proteccion'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('solicitud', 'Solicitud de medida de protección', 'DOCUMENTO', TRUE, 1),
    ('solicitud', 'Pruebas de los hechos (fotos, historia clínica, testigos)', 'DOCUMENTO', TRUE, 2),
    ('provisionales', 'Auto de medidas provisionales', 'DOCUMENTO', TRUE, 1),
    ('provisionales', 'Verificar cumplimiento inmediato', 'ACTUACION', TRUE, 2),
    ('audiencia-fallo', 'Audiencia en comisaría', 'ACTUACION', TRUE, 1),
    ('audiencia-fallo', 'Fallo de medida de protección', 'DOCUMENTO', TRUE, 2),
    ('apelacion', 'Escrito de apelación si aplica', 'DOCUMENTO', TRUE, 1),
    ('seguimiento', 'Seguimiento al cumplimiento de la medida', 'ACTUACION', TRUE, 1)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'familia-medida-proteccion'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('solicitud', 'Solicitud de la medida', 30, 'CALENDARIO', 'HECHO', TRUE, 'Ley 294/1996: la solicitud se presenta dentro de los 30 días siguientes a los hechos (fecha del hecho). Cómputo conservador en días calendario.'),
    ('provisionales', 'Medidas provisionales', 4, 'HORAS', 'ENTRADA_ETAPA', FALSE, 'Ley 294/1996: medidas provisionales dentro de las 4 horas hábiles siguientes a la solicitud. Horas desde la radicación; verificar el horario de la comisaría.')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'familia-medida-proteccion'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Familia — Adopción [familia-adopcion]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'familia-adopcion', 'Familia — Adopción', t.id, (SELECT s.id FROM subtipo_casos s JOIN tipo_casos t ON t.id = s.id_tipo_caso WHERE t.nombre = 'Familia' AND s.nombre = 'Adopción'),
       'Ley 1098/2006 arts. 61-78 y 124', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Familia'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('etapa-administrativa', 'Etapa administrativa (ICBF / IAPA)', 1, FALSE, FALSE, 'Declaratoria de adoptabilidad o consentimiento (art. 66), estudio e idoneidad de los adoptantes. Reserva estricta.'),
    ('demanda-juez', 'Demanda ante juez de familia', 2, FALSE, FALSE, 'Demanda con los documentos del art. 124 de la Ley 1098.'),
    ('sentencia', 'Sentencia de adopción', 3, FALSE, FALSE, 'Sentencia irrevocable que crea el vínculo de filiación adoptiva.'),
    ('registro-seguimiento', 'Registro y seguimiento', 4, TRUE, FALSE, 'Inscripción en el registro civil y seguimiento post-adopción del ICBF.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'familia-adopcion'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('etapa-administrativa', 'demanda-juez', 'SIGUIENTE'),
    ('demanda-juez', 'sentencia', 'SIGUIENTE'),
    ('sentencia', 'registro-seguimiento', 'SIGUIENTE')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'familia-adopcion'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('etapa-administrativa', 'Declaratoria de adoptabilidad o consentimiento', 'DOCUMENTO', TRUE, 1),
    ('etapa-administrativa', 'Certificación de idoneidad (vigencia máx. 6 meses)', 'DOCUMENTO', TRUE, 2),
    ('demanda-juez', 'Demanda de adopción con anexos art. 124', 'DOCUMENTO', TRUE, 1),
    ('demanda-juez', 'Verificar vigencia de la certificación de idoneidad', 'ACTUACION', TRUE, 2),
    ('sentencia', 'Sentencia de adopción', 'DOCUMENTO', TRUE, 1),
    ('registro-seguimiento', 'Registro civil del adoptado', 'ACTUACION', TRUE, 1),
    ('registro-seguimiento', 'Seguimiento post-adopción', 'ACTUACION', TRUE, 2)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'familia-adopcion'
ON CONFLICT (id_etapa, texto) DO NOTHING;

-- Administrativo — CPACA (general) [administrativo-general]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'administrativo-general', 'Administrativo — CPACA (general)', t.id, NULL,
       'CPACA Ley 1437/2011, Ley 2080/2021, Ley 2220/2022', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Administrativo'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'Vía administrativa', 1, FALSE, FALSE, 'Recursos contra el acto (reposición/apelación, arts. 74-82) y silencio administrativo (arts. 83-85). Agotar los recursos obligatorios es requisito (art. 161-2).'),
    ('conciliacion', 'Conciliación prejudicial', 2, FALSE, FALSE, 'Requisito en nulidad y restablecimiento, reparación directa y contractuales (Ley 2220 art. 92; CPACA art. 161); facultativa en laboral/pensional, repetición y ejecutivos (art. 93). Sin ella: rechazo de plano. La solicitud suspende la caducidad.'),
    ('demanda', 'Demanda', 3, FALSE, FALSE, 'Demanda (arts. 160-166) dentro del término de caducidad del medio de control (art. 164).'),
    ('admision-traslado', 'Admisión y traslado', 4, FALSE, FALSE, 'Admisión/inadmisión y traslado a la entidad y al Ministerio Público. Notificación electrónica: se entiende 2 días hábiles tras el envío (art. 199 mod. Ley 2080).'),
    ('audiencia-inicial', 'Audiencia inicial (art. 180)', 5, FALSE, FALSE, 'Saneamiento, excepciones previas, conciliación, cautelares, fijación del litigio y decreto de pruebas. Sentencia anticipada posible (art. 182A).'),
    ('pruebas', 'Audiencia de pruebas (art. 181)', 6, FALSE, FALSE, 'Práctica de las pruebas decretadas (hasta 15 días, prorrogable).'),
    ('alegatos-sentencia', 'Alegatos y sentencia (art. 182)', 7, FALSE, FALSE, 'Alegar y fallar; o sentencia oral en audiencia.'),
    ('apelacion', 'Apelación', 8, FALSE, FALSE, 'Apelación ante tribunal / Consejo de Estado; autos en 3 días (art. 244).'),
    ('cumplimiento', 'Cumplimiento y pago', 9, TRUE, FALSE, 'Condenas dinerarias: pago en máx. 10 meses desde la ejecutoria previa solicitud (art. 192); si el beneficiario no pide en 3 meses cesan los intereses hasta pedir (art. 195-4). Ejecutivo vencido el plazo (art. 297).'),
    ('terminacion-anticipada', 'Terminación anticipada', 10, TRUE, TRUE, 'Salida: conciliación judicial aprobada, transacción o desistimiento.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'administrativo-general'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'conciliacion', 'SIGUIENTE'),
    ('conciliacion', 'demanda', 'SIGUIENTE'),
    ('demanda', 'admision-traslado', 'SIGUIENTE'),
    ('admision-traslado', 'audiencia-inicial', 'SIGUIENTE'),
    ('audiencia-inicial', 'pruebas', 'SIGUIENTE'),
    ('pruebas', 'alegatos-sentencia', 'SIGUIENTE'),
    ('alegatos-sentencia', 'apelacion', 'SIGUIENTE'),
    ('apelacion', 'cumplimiento', 'SIGUIENTE'),
    ('conciliacion', 'terminacion-anticipada', 'SALIDA_ANTICIPADA'),
    ('audiencia-inicial', 'terminacion-anticipada', 'SALIDA_ANTICIPADA')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'administrativo-general'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'Acto administrativo demandado y su notificación', 'DOCUMENTO', TRUE, 1),
    ('via-administrativa', 'Recursos en sede administrativa y respuestas', 'DOCUMENTO', TRUE, 2),
    ('conciliacion', 'Solicitud de conciliación ante Procuraduría', 'DOCUMENTO', TRUE, 1),
    ('conciliacion', 'Constancia / acta de conciliación', 'DOCUMENTO', TRUE, 2),
    ('demanda', 'Demanda con anexos', 'DOCUMENTO', TRUE, 1),
    ('demanda', 'Expediente administrativo solicitado', 'DOCUMENTO', TRUE, 2),
    ('admision-traslado', 'Auto admisorio', 'DOCUMENTO', TRUE, 1),
    ('admision-traslado', 'Notificación a la entidad demandada', 'ACTUACION', TRUE, 2),
    ('audiencia-inicial', 'Audiencia inicial art. 180', 'ACTUACION', TRUE, 1),
    ('audiencia-inicial', 'Acta de la audiencia', 'DOCUMENTO', TRUE, 2),
    ('pruebas', 'Audiencia de pruebas art. 181', 'ACTUACION', TRUE, 1),
    ('alegatos-sentencia', 'Alegatos de conclusión', 'DOCUMENTO', TRUE, 1),
    ('alegatos-sentencia', 'Sentencia', 'DOCUMENTO', TRUE, 2),
    ('apelacion', 'Apelación interpuesta y sustentada', 'DOCUMENTO', TRUE, 1),
    ('cumplimiento', 'Solicitud de pago a la entidad', 'DOCUMENTO', TRUE, 1),
    ('cumplimiento', 'Seguimiento al pago / ejecutivo si vence el plazo', 'ACTUACION', TRUE, 2),
    ('terminacion-anticipada', 'Acuerdo / acta de terminación', 'DOCUMENTO', TRUE, 1)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'administrativo-general'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'Caducidad según medio de control', NULL, 'MESES', 'MANUAL', TRUE, 'CPACA art. 164: la caducidad depende del medio de control (4 meses, 2 años, 30 días, 5 años o cualquier tiempo). Elegir el subtipo del medio de control para calcularla; aquí queda manual.'),
    ('admision-traslado', 'Subsanar la demanda', 10, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 170: 10 días para subsanar la demanda inadmitida.'),
    ('admision-traslado', 'Traslado a la entidad y al Ministerio Público', 30, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 172: traslado de 30 días (ya no 25 comunes). La fecha de notificación registrada incluye los 2 días hábiles del art. 199.'),
    ('audiencia-inicial', 'Alegatos en sentencia anticipada', 10, 'HABIL', 'MANUAL', FALSE, 'CPACA art. 182A: alegatos escritos en 10 días cuando hay sentencia anticipada. Fecha disparadora: auto que la anuncia (manual).'),
    ('alegatos-sentencia', 'Alegatos de conclusión', 10, 'HABIL', 'ENTRADA_ETAPA', FALSE, 'CPACA art. 182: alegar en 10 días y fallar en 20 (o sentencia oral).'),
    ('apelacion', 'Apelar y sustentar la sentencia', 10, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 247: interponer Y sustentar la apelación en 10 días desde la notificación de la sentencia.'),
    ('apelacion', 'Apelación de autos', 3, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 244: apelación de autos en 3 días.'),
    ('cumplimiento', 'Pedir el pago de la condena', 3, 'MESES', 'EJECUTORIA', FALSE, 'CPACA arts. 192 y 195-4: pedir el pago dentro de los 3 meses desde la ejecutoria o cesan los intereses hasta pedirlo.'),
    ('cumplimiento', 'Pago de la condena dineraria', 10, 'MESES', 'EJECUTORIA', FALSE, 'CPACA art. 192: la entidad paga en máx. 10 meses desde la ejecutoria, previa solicitud.')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'administrativo-general'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Administrativo — Nulidad simple [admin-nulidad-simple]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'admin-nulidad-simple', 'Administrativo — Nulidad simple', t.id, (SELECT s.id FROM subtipo_casos s JOIN tipo_casos t ON t.id = s.id_tipo_caso WHERE t.nombre = 'Administrativo' AND s.nombre = 'Nulidad Simple'),
       'CPACA Ley 1437/2011, Ley 2080/2021, Ley 2220/2022', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Administrativo'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'Vía administrativa', 1, FALSE, FALSE, 'Recursos contra el acto (reposición/apelación, arts. 74-82) y silencio administrativo (arts. 83-85). Agotar los recursos obligatorios es requisito (art. 161-2).'),
    ('conciliacion', 'Conciliación prejudicial', 2, FALSE, FALSE, 'Requisito en nulidad y restablecimiento, reparación directa y contractuales (Ley 2220 art. 92; CPACA art. 161); facultativa en laboral/pensional, repetición y ejecutivos (art. 93). Sin ella: rechazo de plano. La solicitud suspende la caducidad.'),
    ('demanda', 'Demanda', 3, FALSE, FALSE, 'Demanda (arts. 160-166) dentro del término de caducidad del medio de control (art. 164).'),
    ('admision-traslado', 'Admisión y traslado', 4, FALSE, FALSE, 'Admisión/inadmisión y traslado a la entidad y al Ministerio Público. Notificación electrónica: se entiende 2 días hábiles tras el envío (art. 199 mod. Ley 2080).'),
    ('audiencia-inicial', 'Audiencia inicial (art. 180)', 5, FALSE, FALSE, 'Saneamiento, excepciones previas, conciliación, cautelares, fijación del litigio y decreto de pruebas. Sentencia anticipada posible (art. 182A).'),
    ('pruebas', 'Audiencia de pruebas (art. 181)', 6, FALSE, FALSE, 'Práctica de las pruebas decretadas (hasta 15 días, prorrogable).'),
    ('alegatos-sentencia', 'Alegatos y sentencia (art. 182)', 7, FALSE, FALSE, 'Alegar y fallar; o sentencia oral en audiencia.'),
    ('apelacion', 'Apelación', 8, FALSE, FALSE, 'Apelación ante tribunal / Consejo de Estado; autos en 3 días (art. 244).'),
    ('cumplimiento', 'Cumplimiento y pago', 9, TRUE, FALSE, 'Condenas dinerarias: pago en máx. 10 meses desde la ejecutoria previa solicitud (art. 192); si el beneficiario no pide en 3 meses cesan los intereses hasta pedir (art. 195-4). Ejecutivo vencido el plazo (art. 297).'),
    ('terminacion-anticipada', 'Terminación anticipada', 10, TRUE, TRUE, 'Salida: conciliación judicial aprobada, transacción o desistimiento.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'admin-nulidad-simple'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'conciliacion', 'SIGUIENTE'),
    ('conciliacion', 'demanda', 'SIGUIENTE'),
    ('demanda', 'admision-traslado', 'SIGUIENTE'),
    ('admision-traslado', 'audiencia-inicial', 'SIGUIENTE'),
    ('audiencia-inicial', 'pruebas', 'SIGUIENTE'),
    ('pruebas', 'alegatos-sentencia', 'SIGUIENTE'),
    ('alegatos-sentencia', 'apelacion', 'SIGUIENTE'),
    ('apelacion', 'cumplimiento', 'SIGUIENTE'),
    ('conciliacion', 'terminacion-anticipada', 'SALIDA_ANTICIPADA'),
    ('audiencia-inicial', 'terminacion-anticipada', 'SALIDA_ANTICIPADA')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'admin-nulidad-simple'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'Acto administrativo demandado y su notificación', 'DOCUMENTO', TRUE, 1),
    ('via-administrativa', 'Recursos en sede administrativa y respuestas', 'DOCUMENTO', TRUE, 2),
    ('conciliacion', 'Solicitud de conciliación ante Procuraduría', 'DOCUMENTO', TRUE, 1),
    ('conciliacion', 'Constancia / acta de conciliación', 'DOCUMENTO', TRUE, 2),
    ('demanda', 'Demanda con anexos', 'DOCUMENTO', TRUE, 1),
    ('demanda', 'Expediente administrativo solicitado', 'DOCUMENTO', TRUE, 2),
    ('admision-traslado', 'Auto admisorio', 'DOCUMENTO', TRUE, 1),
    ('admision-traslado', 'Notificación a la entidad demandada', 'ACTUACION', TRUE, 2),
    ('audiencia-inicial', 'Audiencia inicial art. 180', 'ACTUACION', TRUE, 1),
    ('audiencia-inicial', 'Acta de la audiencia', 'DOCUMENTO', TRUE, 2),
    ('pruebas', 'Audiencia de pruebas art. 181', 'ACTUACION', TRUE, 1),
    ('alegatos-sentencia', 'Alegatos de conclusión', 'DOCUMENTO', TRUE, 1),
    ('alegatos-sentencia', 'Sentencia', 'DOCUMENTO', TRUE, 2),
    ('apelacion', 'Apelación interpuesta y sustentada', 'DOCUMENTO', TRUE, 1),
    ('cumplimiento', 'Solicitud de pago a la entidad', 'DOCUMENTO', TRUE, 1),
    ('cumplimiento', 'Seguimiento al pago / ejecutivo si vence el plazo', 'ACTUACION', TRUE, 2),
    ('terminacion-anticipada', 'Acuerdo / acta de terminación', 'DOCUMENTO', TRUE, 1)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'admin-nulidad-simple'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'Caducidad: cualquier tiempo', NULL, 'ANOS', 'MANUAL', FALSE, 'CPACA art. 164: la nulidad simple (art. 137) puede demandarse en cualquier tiempo (también bienes imprescriptibles y prestaciones periódicas). Sin vencimiento que agendar.'),
    ('admision-traslado', 'Subsanar la demanda', 10, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 170: 10 días para subsanar la demanda inadmitida.'),
    ('admision-traslado', 'Traslado a la entidad y al Ministerio Público', 30, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 172: traslado de 30 días (ya no 25 comunes). La fecha de notificación registrada incluye los 2 días hábiles del art. 199.'),
    ('audiencia-inicial', 'Alegatos en sentencia anticipada', 10, 'HABIL', 'MANUAL', FALSE, 'CPACA art. 182A: alegatos escritos en 10 días cuando hay sentencia anticipada. Fecha disparadora: auto que la anuncia (manual).'),
    ('alegatos-sentencia', 'Alegatos de conclusión', 10, 'HABIL', 'ENTRADA_ETAPA', FALSE, 'CPACA art. 182: alegar en 10 días y fallar en 20 (o sentencia oral).'),
    ('apelacion', 'Apelar y sustentar la sentencia', 10, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 247: interponer Y sustentar la apelación en 10 días desde la notificación de la sentencia.'),
    ('apelacion', 'Apelación de autos', 3, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 244: apelación de autos en 3 días.'),
    ('cumplimiento', 'Pedir el pago de la condena', 3, 'MESES', 'EJECUTORIA', FALSE, 'CPACA arts. 192 y 195-4: pedir el pago dentro de los 3 meses desde la ejecutoria o cesan los intereses hasta pedirlo.'),
    ('cumplimiento', 'Pago de la condena dineraria', 10, 'MESES', 'EJECUTORIA', FALSE, 'CPACA art. 192: la entidad paga en máx. 10 meses desde la ejecutoria, previa solicitud.')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'admin-nulidad-simple'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Administrativo — Nulidad y restablecimiento [admin-nulidad-restablecimiento]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'admin-nulidad-restablecimiento', 'Administrativo — Nulidad y restablecimiento', t.id, (SELECT s.id FROM subtipo_casos s JOIN tipo_casos t ON t.id = s.id_tipo_caso WHERE t.nombre = 'Administrativo' AND s.nombre = 'Nulidad y Restablecimiento'),
       'CPACA Ley 1437/2011, Ley 2080/2021, Ley 2220/2022', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Administrativo'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'Vía administrativa', 1, FALSE, FALSE, 'Recursos contra el acto (reposición/apelación, arts. 74-82) y silencio administrativo (arts. 83-85). Agotar los recursos obligatorios es requisito (art. 161-2).'),
    ('conciliacion', 'Conciliación prejudicial', 2, FALSE, FALSE, 'Requisito en nulidad y restablecimiento, reparación directa y contractuales (Ley 2220 art. 92; CPACA art. 161); facultativa en laboral/pensional, repetición y ejecutivos (art. 93). Sin ella: rechazo de plano. La solicitud suspende la caducidad.'),
    ('demanda', 'Demanda', 3, FALSE, FALSE, 'Demanda (arts. 160-166) dentro del término de caducidad del medio de control (art. 164).'),
    ('admision-traslado', 'Admisión y traslado', 4, FALSE, FALSE, 'Admisión/inadmisión y traslado a la entidad y al Ministerio Público. Notificación electrónica: se entiende 2 días hábiles tras el envío (art. 199 mod. Ley 2080).'),
    ('audiencia-inicial', 'Audiencia inicial (art. 180)', 5, FALSE, FALSE, 'Saneamiento, excepciones previas, conciliación, cautelares, fijación del litigio y decreto de pruebas. Sentencia anticipada posible (art. 182A).'),
    ('pruebas', 'Audiencia de pruebas (art. 181)', 6, FALSE, FALSE, 'Práctica de las pruebas decretadas (hasta 15 días, prorrogable).'),
    ('alegatos-sentencia', 'Alegatos y sentencia (art. 182)', 7, FALSE, FALSE, 'Alegar y fallar; o sentencia oral en audiencia.'),
    ('apelacion', 'Apelación', 8, FALSE, FALSE, 'Apelación ante tribunal / Consejo de Estado; autos en 3 días (art. 244).'),
    ('cumplimiento', 'Cumplimiento y pago', 9, TRUE, FALSE, 'Condenas dinerarias: pago en máx. 10 meses desde la ejecutoria previa solicitud (art. 192); si el beneficiario no pide en 3 meses cesan los intereses hasta pedir (art. 195-4). Ejecutivo vencido el plazo (art. 297).'),
    ('terminacion-anticipada', 'Terminación anticipada', 10, TRUE, TRUE, 'Salida: conciliación judicial aprobada, transacción o desistimiento.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'admin-nulidad-restablecimiento'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'conciliacion', 'SIGUIENTE'),
    ('conciliacion', 'demanda', 'SIGUIENTE'),
    ('demanda', 'admision-traslado', 'SIGUIENTE'),
    ('admision-traslado', 'audiencia-inicial', 'SIGUIENTE'),
    ('audiencia-inicial', 'pruebas', 'SIGUIENTE'),
    ('pruebas', 'alegatos-sentencia', 'SIGUIENTE'),
    ('alegatos-sentencia', 'apelacion', 'SIGUIENTE'),
    ('apelacion', 'cumplimiento', 'SIGUIENTE'),
    ('conciliacion', 'terminacion-anticipada', 'SALIDA_ANTICIPADA'),
    ('audiencia-inicial', 'terminacion-anticipada', 'SALIDA_ANTICIPADA')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'admin-nulidad-restablecimiento'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'Acto administrativo demandado y su notificación', 'DOCUMENTO', TRUE, 1),
    ('via-administrativa', 'Recursos en sede administrativa y respuestas', 'DOCUMENTO', TRUE, 2),
    ('conciliacion', 'Solicitud de conciliación ante Procuraduría', 'DOCUMENTO', TRUE, 1),
    ('conciliacion', 'Constancia / acta de conciliación', 'DOCUMENTO', TRUE, 2),
    ('demanda', 'Demanda con anexos', 'DOCUMENTO', TRUE, 1),
    ('demanda', 'Expediente administrativo solicitado', 'DOCUMENTO', TRUE, 2),
    ('admision-traslado', 'Auto admisorio', 'DOCUMENTO', TRUE, 1),
    ('admision-traslado', 'Notificación a la entidad demandada', 'ACTUACION', TRUE, 2),
    ('audiencia-inicial', 'Audiencia inicial art. 180', 'ACTUACION', TRUE, 1),
    ('audiencia-inicial', 'Acta de la audiencia', 'DOCUMENTO', TRUE, 2),
    ('pruebas', 'Audiencia de pruebas art. 181', 'ACTUACION', TRUE, 1),
    ('alegatos-sentencia', 'Alegatos de conclusión', 'DOCUMENTO', TRUE, 1),
    ('alegatos-sentencia', 'Sentencia', 'DOCUMENTO', TRUE, 2),
    ('apelacion', 'Apelación interpuesta y sustentada', 'DOCUMENTO', TRUE, 1),
    ('cumplimiento', 'Solicitud de pago a la entidad', 'DOCUMENTO', TRUE, 1),
    ('cumplimiento', 'Seguimiento al pago / ejecutivo si vence el plazo', 'ACTUACION', TRUE, 2),
    ('terminacion-anticipada', 'Acuerdo / acta de terminación', 'DOCUMENTO', TRUE, 1)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'admin-nulidad-restablecimiento'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'Caducidad nulidad y restablecimiento', 4, 'MESES', 'NOTIFICACION', TRUE, 'CPACA art. 164: 4 meses desde el día siguiente a la comunicación, notificación, ejecución o publicación del acto (fecha de notificación del caso). Actos precontractuales: también 4 meses. La conciliación prejudicial suspende el término.'),
    ('admision-traslado', 'Subsanar la demanda', 10, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 170: 10 días para subsanar la demanda inadmitida.'),
    ('admision-traslado', 'Traslado a la entidad y al Ministerio Público', 30, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 172: traslado de 30 días (ya no 25 comunes). La fecha de notificación registrada incluye los 2 días hábiles del art. 199.'),
    ('audiencia-inicial', 'Alegatos en sentencia anticipada', 10, 'HABIL', 'MANUAL', FALSE, 'CPACA art. 182A: alegatos escritos en 10 días cuando hay sentencia anticipada. Fecha disparadora: auto que la anuncia (manual).'),
    ('alegatos-sentencia', 'Alegatos de conclusión', 10, 'HABIL', 'ENTRADA_ETAPA', FALSE, 'CPACA art. 182: alegar en 10 días y fallar en 20 (o sentencia oral).'),
    ('apelacion', 'Apelar y sustentar la sentencia', 10, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 247: interponer Y sustentar la apelación en 10 días desde la notificación de la sentencia.'),
    ('apelacion', 'Apelación de autos', 3, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 244: apelación de autos en 3 días.'),
    ('cumplimiento', 'Pedir el pago de la condena', 3, 'MESES', 'EJECUTORIA', FALSE, 'CPACA arts. 192 y 195-4: pedir el pago dentro de los 3 meses desde la ejecutoria o cesan los intereses hasta pedirlo.'),
    ('cumplimiento', 'Pago de la condena dineraria', 10, 'MESES', 'EJECUTORIA', FALSE, 'CPACA art. 192: la entidad paga en máx. 10 meses desde la ejecutoria, previa solicitud.')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'admin-nulidad-restablecimiento'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Administrativo — Reparación directa [admin-reparacion-directa]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'admin-reparacion-directa', 'Administrativo — Reparación directa', t.id, (SELECT s.id FROM subtipo_casos s JOIN tipo_casos t ON t.id = s.id_tipo_caso WHERE t.nombre = 'Administrativo' AND s.nombre = 'Reparación Directa'),
       'CPACA Ley 1437/2011, Ley 2080/2021, Ley 2220/2022', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Administrativo'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'Vía administrativa', 1, FALSE, FALSE, 'Recursos contra el acto (reposición/apelación, arts. 74-82) y silencio administrativo (arts. 83-85). Agotar los recursos obligatorios es requisito (art. 161-2).'),
    ('conciliacion', 'Conciliación prejudicial', 2, FALSE, FALSE, 'Requisito en nulidad y restablecimiento, reparación directa y contractuales (Ley 2220 art. 92; CPACA art. 161); facultativa en laboral/pensional, repetición y ejecutivos (art. 93). Sin ella: rechazo de plano. La solicitud suspende la caducidad.'),
    ('demanda', 'Demanda', 3, FALSE, FALSE, 'Demanda (arts. 160-166) dentro del término de caducidad del medio de control (art. 164).'),
    ('admision-traslado', 'Admisión y traslado', 4, FALSE, FALSE, 'Admisión/inadmisión y traslado a la entidad y al Ministerio Público. Notificación electrónica: se entiende 2 días hábiles tras el envío (art. 199 mod. Ley 2080).'),
    ('audiencia-inicial', 'Audiencia inicial (art. 180)', 5, FALSE, FALSE, 'Saneamiento, excepciones previas, conciliación, cautelares, fijación del litigio y decreto de pruebas. Sentencia anticipada posible (art. 182A).'),
    ('pruebas', 'Audiencia de pruebas (art. 181)', 6, FALSE, FALSE, 'Práctica de las pruebas decretadas (hasta 15 días, prorrogable).'),
    ('alegatos-sentencia', 'Alegatos y sentencia (art. 182)', 7, FALSE, FALSE, 'Alegar y fallar; o sentencia oral en audiencia.'),
    ('apelacion', 'Apelación', 8, FALSE, FALSE, 'Apelación ante tribunal / Consejo de Estado; autos en 3 días (art. 244).'),
    ('cumplimiento', 'Cumplimiento y pago', 9, TRUE, FALSE, 'Condenas dinerarias: pago en máx. 10 meses desde la ejecutoria previa solicitud (art. 192); si el beneficiario no pide en 3 meses cesan los intereses hasta pedir (art. 195-4). Ejecutivo vencido el plazo (art. 297).'),
    ('terminacion-anticipada', 'Terminación anticipada', 10, TRUE, TRUE, 'Salida: conciliación judicial aprobada, transacción o desistimiento.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'admin-reparacion-directa'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'conciliacion', 'SIGUIENTE'),
    ('conciliacion', 'demanda', 'SIGUIENTE'),
    ('demanda', 'admision-traslado', 'SIGUIENTE'),
    ('admision-traslado', 'audiencia-inicial', 'SIGUIENTE'),
    ('audiencia-inicial', 'pruebas', 'SIGUIENTE'),
    ('pruebas', 'alegatos-sentencia', 'SIGUIENTE'),
    ('alegatos-sentencia', 'apelacion', 'SIGUIENTE'),
    ('apelacion', 'cumplimiento', 'SIGUIENTE'),
    ('conciliacion', 'terminacion-anticipada', 'SALIDA_ANTICIPADA'),
    ('audiencia-inicial', 'terminacion-anticipada', 'SALIDA_ANTICIPADA')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'admin-reparacion-directa'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'Acto administrativo demandado y su notificación', 'DOCUMENTO', TRUE, 1),
    ('via-administrativa', 'Recursos en sede administrativa y respuestas', 'DOCUMENTO', TRUE, 2),
    ('conciliacion', 'Solicitud de conciliación ante Procuraduría', 'DOCUMENTO', TRUE, 1),
    ('conciliacion', 'Constancia / acta de conciliación', 'DOCUMENTO', TRUE, 2),
    ('demanda', 'Demanda con anexos', 'DOCUMENTO', TRUE, 1),
    ('demanda', 'Expediente administrativo solicitado', 'DOCUMENTO', TRUE, 2),
    ('admision-traslado', 'Auto admisorio', 'DOCUMENTO', TRUE, 1),
    ('admision-traslado', 'Notificación a la entidad demandada', 'ACTUACION', TRUE, 2),
    ('audiencia-inicial', 'Audiencia inicial art. 180', 'ACTUACION', TRUE, 1),
    ('audiencia-inicial', 'Acta de la audiencia', 'DOCUMENTO', TRUE, 2),
    ('pruebas', 'Audiencia de pruebas art. 181', 'ACTUACION', TRUE, 1),
    ('alegatos-sentencia', 'Alegatos de conclusión', 'DOCUMENTO', TRUE, 1),
    ('alegatos-sentencia', 'Sentencia', 'DOCUMENTO', TRUE, 2),
    ('apelacion', 'Apelación interpuesta y sustentada', 'DOCUMENTO', TRUE, 1),
    ('cumplimiento', 'Solicitud de pago a la entidad', 'DOCUMENTO', TRUE, 1),
    ('cumplimiento', 'Seguimiento al pago / ejecutivo si vence el plazo', 'ACTUACION', TRUE, 2),
    ('terminacion-anticipada', 'Acuerdo / acta de terminación', 'DOCUMENTO', TRUE, 1)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'admin-reparacion-directa'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'Caducidad reparación directa', 2, 'ANOS', 'HECHO', TRUE, 'CPACA art. 164: 2 años desde el día siguiente al hecho u omisión causante del daño o a su conocimiento (fecha del hecho). La conciliación prejudicial suspende el término.'),
    ('admision-traslado', 'Subsanar la demanda', 10, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 170: 10 días para subsanar la demanda inadmitida.'),
    ('admision-traslado', 'Traslado a la entidad y al Ministerio Público', 30, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 172: traslado de 30 días (ya no 25 comunes). La fecha de notificación registrada incluye los 2 días hábiles del art. 199.'),
    ('audiencia-inicial', 'Alegatos en sentencia anticipada', 10, 'HABIL', 'MANUAL', FALSE, 'CPACA art. 182A: alegatos escritos en 10 días cuando hay sentencia anticipada. Fecha disparadora: auto que la anuncia (manual).'),
    ('alegatos-sentencia', 'Alegatos de conclusión', 10, 'HABIL', 'ENTRADA_ETAPA', FALSE, 'CPACA art. 182: alegar en 10 días y fallar en 20 (o sentencia oral).'),
    ('apelacion', 'Apelar y sustentar la sentencia', 10, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 247: interponer Y sustentar la apelación en 10 días desde la notificación de la sentencia.'),
    ('apelacion', 'Apelación de autos', 3, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 244: apelación de autos en 3 días.'),
    ('cumplimiento', 'Pedir el pago de la condena', 3, 'MESES', 'EJECUTORIA', FALSE, 'CPACA arts. 192 y 195-4: pedir el pago dentro de los 3 meses desde la ejecutoria o cesan los intereses hasta pedirlo.'),
    ('cumplimiento', 'Pago de la condena dineraria', 10, 'MESES', 'EJECUTORIA', FALSE, 'CPACA art. 192: la entidad paga en máx. 10 meses desde la ejecutoria, previa solicitud.')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'admin-reparacion-directa'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Administrativo — Controversias contractuales [admin-contractual]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'admin-contractual', 'Administrativo — Controversias contractuales', t.id, (SELECT s.id FROM subtipo_casos s JOIN tipo_casos t ON t.id = s.id_tipo_caso WHERE t.nombre = 'Administrativo' AND s.nombre = 'Controversias Contractuales'),
       'CPACA Ley 1437/2011, Ley 2080/2021, Ley 2220/2022', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Administrativo'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'Vía administrativa', 1, FALSE, FALSE, 'Recursos contra el acto (reposición/apelación, arts. 74-82) y silencio administrativo (arts. 83-85). Agotar los recursos obligatorios es requisito (art. 161-2).'),
    ('conciliacion', 'Conciliación prejudicial', 2, FALSE, FALSE, 'Requisito en nulidad y restablecimiento, reparación directa y contractuales (Ley 2220 art. 92; CPACA art. 161); facultativa en laboral/pensional, repetición y ejecutivos (art. 93). Sin ella: rechazo de plano. La solicitud suspende la caducidad.'),
    ('demanda', 'Demanda', 3, FALSE, FALSE, 'Demanda (arts. 160-166) dentro del término de caducidad del medio de control (art. 164).'),
    ('admision-traslado', 'Admisión y traslado', 4, FALSE, FALSE, 'Admisión/inadmisión y traslado a la entidad y al Ministerio Público. Notificación electrónica: se entiende 2 días hábiles tras el envío (art. 199 mod. Ley 2080).'),
    ('audiencia-inicial', 'Audiencia inicial (art. 180)', 5, FALSE, FALSE, 'Saneamiento, excepciones previas, conciliación, cautelares, fijación del litigio y decreto de pruebas. Sentencia anticipada posible (art. 182A).'),
    ('pruebas', 'Audiencia de pruebas (art. 181)', 6, FALSE, FALSE, 'Práctica de las pruebas decretadas (hasta 15 días, prorrogable).'),
    ('alegatos-sentencia', 'Alegatos y sentencia (art. 182)', 7, FALSE, FALSE, 'Alegar y fallar; o sentencia oral en audiencia.'),
    ('apelacion', 'Apelación', 8, FALSE, FALSE, 'Apelación ante tribunal / Consejo de Estado; autos en 3 días (art. 244).'),
    ('cumplimiento', 'Cumplimiento y pago', 9, TRUE, FALSE, 'Condenas dinerarias: pago en máx. 10 meses desde la ejecutoria previa solicitud (art. 192); si el beneficiario no pide en 3 meses cesan los intereses hasta pedir (art. 195-4). Ejecutivo vencido el plazo (art. 297).'),
    ('terminacion-anticipada', 'Terminación anticipada', 10, TRUE, TRUE, 'Salida: conciliación judicial aprobada, transacción o desistimiento.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'admin-contractual'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'conciliacion', 'SIGUIENTE'),
    ('conciliacion', 'demanda', 'SIGUIENTE'),
    ('demanda', 'admision-traslado', 'SIGUIENTE'),
    ('admision-traslado', 'audiencia-inicial', 'SIGUIENTE'),
    ('audiencia-inicial', 'pruebas', 'SIGUIENTE'),
    ('pruebas', 'alegatos-sentencia', 'SIGUIENTE'),
    ('alegatos-sentencia', 'apelacion', 'SIGUIENTE'),
    ('apelacion', 'cumplimiento', 'SIGUIENTE'),
    ('conciliacion', 'terminacion-anticipada', 'SALIDA_ANTICIPADA'),
    ('audiencia-inicial', 'terminacion-anticipada', 'SALIDA_ANTICIPADA')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'admin-contractual'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'Acto administrativo demandado y su notificación', 'DOCUMENTO', TRUE, 1),
    ('via-administrativa', 'Recursos en sede administrativa y respuestas', 'DOCUMENTO', TRUE, 2),
    ('conciliacion', 'Solicitud de conciliación ante Procuraduría', 'DOCUMENTO', TRUE, 1),
    ('conciliacion', 'Constancia / acta de conciliación', 'DOCUMENTO', TRUE, 2),
    ('demanda', 'Demanda con anexos', 'DOCUMENTO', TRUE, 1),
    ('demanda', 'Expediente administrativo solicitado', 'DOCUMENTO', TRUE, 2),
    ('admision-traslado', 'Auto admisorio', 'DOCUMENTO', TRUE, 1),
    ('admision-traslado', 'Notificación a la entidad demandada', 'ACTUACION', TRUE, 2),
    ('audiencia-inicial', 'Audiencia inicial art. 180', 'ACTUACION', TRUE, 1),
    ('audiencia-inicial', 'Acta de la audiencia', 'DOCUMENTO', TRUE, 2),
    ('pruebas', 'Audiencia de pruebas art. 181', 'ACTUACION', TRUE, 1),
    ('alegatos-sentencia', 'Alegatos de conclusión', 'DOCUMENTO', TRUE, 1),
    ('alegatos-sentencia', 'Sentencia', 'DOCUMENTO', TRUE, 2),
    ('apelacion', 'Apelación interpuesta y sustentada', 'DOCUMENTO', TRUE, 1),
    ('cumplimiento', 'Solicitud de pago a la entidad', 'DOCUMENTO', TRUE, 1),
    ('cumplimiento', 'Seguimiento al pago / ejecutivo si vence el plazo', 'ACTUACION', TRUE, 2),
    ('terminacion-anticipada', 'Acuerdo / acta de terminación', 'DOCUMENTO', TRUE, 1)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'admin-contractual'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'Caducidad controversias contractuales', 2, 'ANOS', 'HECHO', TRUE, 'CPACA art. 164: 2 años desde los motivos de hecho o de derecho (fecha del hecho = motivo/liquidación según el caso; verificar). Nulidad del contrato: 2 años desde su perfeccionamiento (absoluta, mientras esté vigente).'),
    ('admision-traslado', 'Subsanar la demanda', 10, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 170: 10 días para subsanar la demanda inadmitida.'),
    ('admision-traslado', 'Traslado a la entidad y al Ministerio Público', 30, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 172: traslado de 30 días (ya no 25 comunes). La fecha de notificación registrada incluye los 2 días hábiles del art. 199.'),
    ('audiencia-inicial', 'Alegatos en sentencia anticipada', 10, 'HABIL', 'MANUAL', FALSE, 'CPACA art. 182A: alegatos escritos en 10 días cuando hay sentencia anticipada. Fecha disparadora: auto que la anuncia (manual).'),
    ('alegatos-sentencia', 'Alegatos de conclusión', 10, 'HABIL', 'ENTRADA_ETAPA', FALSE, 'CPACA art. 182: alegar en 10 días y fallar en 20 (o sentencia oral).'),
    ('apelacion', 'Apelar y sustentar la sentencia', 10, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 247: interponer Y sustentar la apelación en 10 días desde la notificación de la sentencia.'),
    ('apelacion', 'Apelación de autos', 3, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 244: apelación de autos en 3 días.'),
    ('cumplimiento', 'Pedir el pago de la condena', 3, 'MESES', 'EJECUTORIA', FALSE, 'CPACA arts. 192 y 195-4: pedir el pago dentro de los 3 meses desde la ejecutoria o cesan los intereses hasta pedirlo.'),
    ('cumplimiento', 'Pago de la condena dineraria', 10, 'MESES', 'EJECUTORIA', FALSE, 'CPACA art. 192: la entidad paga en máx. 10 meses desde la ejecutoria, previa solicitud.')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'admin-contractual'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Administrativo — Electoral [admin-electoral]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'admin-electoral', 'Administrativo — Electoral', t.id, (SELECT s.id FROM subtipo_casos s JOIN tipo_casos t ON t.id = s.id_tipo_caso WHERE t.nombre = 'Administrativo' AND s.nombre = 'Electoral'),
       'CPACA Ley 1437/2011, Ley 2080/2021, Ley 2220/2022', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Administrativo'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'Vía administrativa', 1, FALSE, FALSE, 'Recursos contra el acto (reposición/apelación, arts. 74-82) y silencio administrativo (arts. 83-85). Agotar los recursos obligatorios es requisito (art. 161-2).'),
    ('conciliacion', 'Conciliación prejudicial', 2, FALSE, FALSE, 'Requisito en nulidad y restablecimiento, reparación directa y contractuales (Ley 2220 art. 92; CPACA art. 161); facultativa en laboral/pensional, repetición y ejecutivos (art. 93). Sin ella: rechazo de plano. La solicitud suspende la caducidad.'),
    ('demanda', 'Demanda', 3, FALSE, FALSE, 'Demanda (arts. 160-166) dentro del término de caducidad del medio de control (art. 164).'),
    ('admision-traslado', 'Admisión y traslado', 4, FALSE, FALSE, 'Admisión/inadmisión y traslado a la entidad y al Ministerio Público. Notificación electrónica: se entiende 2 días hábiles tras el envío (art. 199 mod. Ley 2080).'),
    ('audiencia-inicial', 'Audiencia inicial (art. 180)', 5, FALSE, FALSE, 'Saneamiento, excepciones previas, conciliación, cautelares, fijación del litigio y decreto de pruebas. Sentencia anticipada posible (art. 182A).'),
    ('pruebas', 'Audiencia de pruebas (art. 181)', 6, FALSE, FALSE, 'Práctica de las pruebas decretadas (hasta 15 días, prorrogable).'),
    ('alegatos-sentencia', 'Alegatos y sentencia (art. 182)', 7, FALSE, FALSE, 'Alegar y fallar; o sentencia oral en audiencia.'),
    ('apelacion', 'Apelación', 8, FALSE, FALSE, 'Apelación ante tribunal / Consejo de Estado; autos en 3 días (art. 244).'),
    ('cumplimiento', 'Cumplimiento y pago', 9, TRUE, FALSE, 'Condenas dinerarias: pago en máx. 10 meses desde la ejecutoria previa solicitud (art. 192); si el beneficiario no pide en 3 meses cesan los intereses hasta pedir (art. 195-4). Ejecutivo vencido el plazo (art. 297).'),
    ('terminacion-anticipada', 'Terminación anticipada', 10, TRUE, TRUE, 'Salida: conciliación judicial aprobada, transacción o desistimiento.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'admin-electoral'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'conciliacion', 'SIGUIENTE'),
    ('conciliacion', 'demanda', 'SIGUIENTE'),
    ('demanda', 'admision-traslado', 'SIGUIENTE'),
    ('admision-traslado', 'audiencia-inicial', 'SIGUIENTE'),
    ('audiencia-inicial', 'pruebas', 'SIGUIENTE'),
    ('pruebas', 'alegatos-sentencia', 'SIGUIENTE'),
    ('alegatos-sentencia', 'apelacion', 'SIGUIENTE'),
    ('apelacion', 'cumplimiento', 'SIGUIENTE'),
    ('conciliacion', 'terminacion-anticipada', 'SALIDA_ANTICIPADA'),
    ('audiencia-inicial', 'terminacion-anticipada', 'SALIDA_ANTICIPADA')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'admin-electoral'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'Acto administrativo demandado y su notificación', 'DOCUMENTO', TRUE, 1),
    ('via-administrativa', 'Recursos en sede administrativa y respuestas', 'DOCUMENTO', TRUE, 2),
    ('conciliacion', 'Solicitud de conciliación ante Procuraduría', 'DOCUMENTO', TRUE, 1),
    ('conciliacion', 'Constancia / acta de conciliación', 'DOCUMENTO', TRUE, 2),
    ('demanda', 'Demanda con anexos', 'DOCUMENTO', TRUE, 1),
    ('demanda', 'Expediente administrativo solicitado', 'DOCUMENTO', TRUE, 2),
    ('admision-traslado', 'Auto admisorio', 'DOCUMENTO', TRUE, 1),
    ('admision-traslado', 'Notificación a la entidad demandada', 'ACTUACION', TRUE, 2),
    ('audiencia-inicial', 'Audiencia inicial art. 180', 'ACTUACION', TRUE, 1),
    ('audiencia-inicial', 'Acta de la audiencia', 'DOCUMENTO', TRUE, 2),
    ('pruebas', 'Audiencia de pruebas art. 181', 'ACTUACION', TRUE, 1),
    ('alegatos-sentencia', 'Alegatos de conclusión', 'DOCUMENTO', TRUE, 1),
    ('alegatos-sentencia', 'Sentencia', 'DOCUMENTO', TRUE, 2),
    ('apelacion', 'Apelación interpuesta y sustentada', 'DOCUMENTO', TRUE, 1),
    ('cumplimiento', 'Solicitud de pago a la entidad', 'DOCUMENTO', TRUE, 1),
    ('cumplimiento', 'Seguimiento al pago / ejecutivo si vence el plazo', 'ACTUACION', TRUE, 2),
    ('terminacion-anticipada', 'Acuerdo / acta de terminación', 'DOCUMENTO', TRUE, 1)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'admin-electoral'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'Caducidad electoral', 30, 'HABIL', 'HECHO', TRUE, 'CPACA art. 164: 30 días desde el día siguiente a la declaración, publicación o confirmación de la elección (fecha del hecho = declaración). Término corto: verificar cómputo en el caso concreto.'),
    ('admision-traslado', 'Subsanar la demanda', 10, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 170: 10 días para subsanar la demanda inadmitida.'),
    ('admision-traslado', 'Traslado a la entidad y al Ministerio Público', 30, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 172: traslado de 30 días (ya no 25 comunes). La fecha de notificación registrada incluye los 2 días hábiles del art. 199.'),
    ('audiencia-inicial', 'Alegatos en sentencia anticipada', 10, 'HABIL', 'MANUAL', FALSE, 'CPACA art. 182A: alegatos escritos en 10 días cuando hay sentencia anticipada. Fecha disparadora: auto que la anuncia (manual).'),
    ('alegatos-sentencia', 'Alegatos de conclusión', 10, 'HABIL', 'ENTRADA_ETAPA', FALSE, 'CPACA art. 182: alegar en 10 días y fallar en 20 (o sentencia oral).'),
    ('apelacion', 'Apelar y sustentar la sentencia', 10, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 247: interponer Y sustentar la apelación en 10 días desde la notificación de la sentencia.'),
    ('apelacion', 'Apelación de autos', 3, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 244: apelación de autos en 3 días.'),
    ('cumplimiento', 'Pedir el pago de la condena', 3, 'MESES', 'EJECUTORIA', FALSE, 'CPACA arts. 192 y 195-4: pedir el pago dentro de los 3 meses desde la ejecutoria o cesan los intereses hasta pedirlo.'),
    ('cumplimiento', 'Pago de la condena dineraria', 10, 'MESES', 'EJECUTORIA', FALSE, 'CPACA art. 192: la entidad paga en máx. 10 meses desde la ejecutoria, previa solicitud.')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'admin-electoral'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Administrativo — Repetición [admin-repeticion]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'admin-repeticion', 'Administrativo — Repetición', t.id, (SELECT s.id FROM subtipo_casos s JOIN tipo_casos t ON t.id = s.id_tipo_caso WHERE t.nombre = 'Administrativo' AND s.nombre = 'Repetición'),
       'CPACA Ley 1437/2011, Ley 2080/2021, Ley 2220/2022', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Administrativo'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'Vía administrativa', 1, FALSE, FALSE, 'Recursos contra el acto (reposición/apelación, arts. 74-82) y silencio administrativo (arts. 83-85). Agotar los recursos obligatorios es requisito (art. 161-2).'),
    ('conciliacion', 'Conciliación prejudicial', 2, FALSE, FALSE, 'Requisito en nulidad y restablecimiento, reparación directa y contractuales (Ley 2220 art. 92; CPACA art. 161); facultativa en laboral/pensional, repetición y ejecutivos (art. 93). Sin ella: rechazo de plano. La solicitud suspende la caducidad.'),
    ('demanda', 'Demanda', 3, FALSE, FALSE, 'Demanda (arts. 160-166) dentro del término de caducidad del medio de control (art. 164).'),
    ('admision-traslado', 'Admisión y traslado', 4, FALSE, FALSE, 'Admisión/inadmisión y traslado a la entidad y al Ministerio Público. Notificación electrónica: se entiende 2 días hábiles tras el envío (art. 199 mod. Ley 2080).'),
    ('audiencia-inicial', 'Audiencia inicial (art. 180)', 5, FALSE, FALSE, 'Saneamiento, excepciones previas, conciliación, cautelares, fijación del litigio y decreto de pruebas. Sentencia anticipada posible (art. 182A).'),
    ('pruebas', 'Audiencia de pruebas (art. 181)', 6, FALSE, FALSE, 'Práctica de las pruebas decretadas (hasta 15 días, prorrogable).'),
    ('alegatos-sentencia', 'Alegatos y sentencia (art. 182)', 7, FALSE, FALSE, 'Alegar y fallar; o sentencia oral en audiencia.'),
    ('apelacion', 'Apelación', 8, FALSE, FALSE, 'Apelación ante tribunal / Consejo de Estado; autos en 3 días (art. 244).'),
    ('cumplimiento', 'Cumplimiento y pago', 9, TRUE, FALSE, 'Condenas dinerarias: pago en máx. 10 meses desde la ejecutoria previa solicitud (art. 192); si el beneficiario no pide en 3 meses cesan los intereses hasta pedir (art. 195-4). Ejecutivo vencido el plazo (art. 297).'),
    ('terminacion-anticipada', 'Terminación anticipada', 10, TRUE, TRUE, 'Salida: conciliación judicial aprobada, transacción o desistimiento.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'admin-repeticion'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'conciliacion', 'SIGUIENTE'),
    ('conciliacion', 'demanda', 'SIGUIENTE'),
    ('demanda', 'admision-traslado', 'SIGUIENTE'),
    ('admision-traslado', 'audiencia-inicial', 'SIGUIENTE'),
    ('audiencia-inicial', 'pruebas', 'SIGUIENTE'),
    ('pruebas', 'alegatos-sentencia', 'SIGUIENTE'),
    ('alegatos-sentencia', 'apelacion', 'SIGUIENTE'),
    ('apelacion', 'cumplimiento', 'SIGUIENTE'),
    ('conciliacion', 'terminacion-anticipada', 'SALIDA_ANTICIPADA'),
    ('audiencia-inicial', 'terminacion-anticipada', 'SALIDA_ANTICIPADA')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'admin-repeticion'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'Acto administrativo demandado y su notificación', 'DOCUMENTO', TRUE, 1),
    ('via-administrativa', 'Recursos en sede administrativa y respuestas', 'DOCUMENTO', TRUE, 2),
    ('conciliacion', 'Solicitud de conciliación ante Procuraduría', 'DOCUMENTO', TRUE, 1),
    ('conciliacion', 'Constancia / acta de conciliación', 'DOCUMENTO', TRUE, 2),
    ('demanda', 'Demanda con anexos', 'DOCUMENTO', TRUE, 1),
    ('demanda', 'Expediente administrativo solicitado', 'DOCUMENTO', TRUE, 2),
    ('admision-traslado', 'Auto admisorio', 'DOCUMENTO', TRUE, 1),
    ('admision-traslado', 'Notificación a la entidad demandada', 'ACTUACION', TRUE, 2),
    ('audiencia-inicial', 'Audiencia inicial art. 180', 'ACTUACION', TRUE, 1),
    ('audiencia-inicial', 'Acta de la audiencia', 'DOCUMENTO', TRUE, 2),
    ('pruebas', 'Audiencia de pruebas art. 181', 'ACTUACION', TRUE, 1),
    ('alegatos-sentencia', 'Alegatos de conclusión', 'DOCUMENTO', TRUE, 1),
    ('alegatos-sentencia', 'Sentencia', 'DOCUMENTO', TRUE, 2),
    ('apelacion', 'Apelación interpuesta y sustentada', 'DOCUMENTO', TRUE, 1),
    ('cumplimiento', 'Solicitud de pago a la entidad', 'DOCUMENTO', TRUE, 1),
    ('cumplimiento', 'Seguimiento al pago / ejecutivo si vence el plazo', 'ACTUACION', TRUE, 2),
    ('terminacion-anticipada', 'Acuerdo / acta de terminación', 'DOCUMENTO', TRUE, 1)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'admin-repeticion'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'Caducidad repetición', 5, 'ANOS', 'HECHO', TRUE, 'CPACA art. 164 (Ley 2195/2022): 5 años desde el pago de la condena o el vencimiento del plazo legal de pago (fecha del hecho = pago).'),
    ('admision-traslado', 'Subsanar la demanda', 10, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 170: 10 días para subsanar la demanda inadmitida.'),
    ('admision-traslado', 'Traslado a la entidad y al Ministerio Público', 30, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 172: traslado de 30 días (ya no 25 comunes). La fecha de notificación registrada incluye los 2 días hábiles del art. 199.'),
    ('audiencia-inicial', 'Alegatos en sentencia anticipada', 10, 'HABIL', 'MANUAL', FALSE, 'CPACA art. 182A: alegatos escritos en 10 días cuando hay sentencia anticipada. Fecha disparadora: auto que la anuncia (manual).'),
    ('alegatos-sentencia', 'Alegatos de conclusión', 10, 'HABIL', 'ENTRADA_ETAPA', FALSE, 'CPACA art. 182: alegar en 10 días y fallar en 20 (o sentencia oral).'),
    ('apelacion', 'Apelar y sustentar la sentencia', 10, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 247: interponer Y sustentar la apelación en 10 días desde la notificación de la sentencia.'),
    ('apelacion', 'Apelación de autos', 3, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 244: apelación de autos en 3 días.'),
    ('cumplimiento', 'Pedir el pago de la condena', 3, 'MESES', 'EJECUTORIA', FALSE, 'CPACA arts. 192 y 195-4: pedir el pago dentro de los 3 meses desde la ejecutoria o cesan los intereses hasta pedirlo.'),
    ('cumplimiento', 'Pago de la condena dineraria', 10, 'MESES', 'EJECUTORIA', FALSE, 'CPACA art. 192: la entidad paga en máx. 10 meses desde la ejecutoria, previa solicitud.')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'admin-repeticion'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Administrativo — Pérdida de investidura [admin-perdida-investidura]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'admin-perdida-investidura', 'Administrativo — Pérdida de investidura', t.id, (SELECT s.id FROM subtipo_casos s JOIN tipo_casos t ON t.id = s.id_tipo_caso WHERE t.nombre = 'Administrativo' AND s.nombre = 'Pérdida de Investidura'),
       'CPACA Ley 1437/2011, Ley 2080/2021, Ley 2220/2022', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Administrativo'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'Vía administrativa', 1, FALSE, FALSE, 'Recursos contra el acto (reposición/apelación, arts. 74-82) y silencio administrativo (arts. 83-85). Agotar los recursos obligatorios es requisito (art. 161-2).'),
    ('conciliacion', 'Conciliación prejudicial', 2, FALSE, FALSE, 'Requisito en nulidad y restablecimiento, reparación directa y contractuales (Ley 2220 art. 92; CPACA art. 161); facultativa en laboral/pensional, repetición y ejecutivos (art. 93). Sin ella: rechazo de plano. La solicitud suspende la caducidad.'),
    ('demanda', 'Demanda', 3, FALSE, FALSE, 'Demanda (arts. 160-166) dentro del término de caducidad del medio de control (art. 164).'),
    ('admision-traslado', 'Admisión y traslado', 4, FALSE, FALSE, 'Admisión/inadmisión y traslado a la entidad y al Ministerio Público. Notificación electrónica: se entiende 2 días hábiles tras el envío (art. 199 mod. Ley 2080).'),
    ('audiencia-inicial', 'Audiencia inicial (art. 180)', 5, FALSE, FALSE, 'Saneamiento, excepciones previas, conciliación, cautelares, fijación del litigio y decreto de pruebas. Sentencia anticipada posible (art. 182A).'),
    ('pruebas', 'Audiencia de pruebas (art. 181)', 6, FALSE, FALSE, 'Práctica de las pruebas decretadas (hasta 15 días, prorrogable).'),
    ('alegatos-sentencia', 'Alegatos y sentencia (art. 182)', 7, FALSE, FALSE, 'Alegar y fallar; o sentencia oral en audiencia.'),
    ('apelacion', 'Apelación', 8, FALSE, FALSE, 'Apelación ante tribunal / Consejo de Estado; autos en 3 días (art. 244).'),
    ('cumplimiento', 'Cumplimiento y pago', 9, TRUE, FALSE, 'Condenas dinerarias: pago en máx. 10 meses desde la ejecutoria previa solicitud (art. 192); si el beneficiario no pide en 3 meses cesan los intereses hasta pedir (art. 195-4). Ejecutivo vencido el plazo (art. 297).'),
    ('terminacion-anticipada', 'Terminación anticipada', 10, TRUE, TRUE, 'Salida: conciliación judicial aprobada, transacción o desistimiento.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'admin-perdida-investidura'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'conciliacion', 'SIGUIENTE'),
    ('conciliacion', 'demanda', 'SIGUIENTE'),
    ('demanda', 'admision-traslado', 'SIGUIENTE'),
    ('admision-traslado', 'audiencia-inicial', 'SIGUIENTE'),
    ('audiencia-inicial', 'pruebas', 'SIGUIENTE'),
    ('pruebas', 'alegatos-sentencia', 'SIGUIENTE'),
    ('alegatos-sentencia', 'apelacion', 'SIGUIENTE'),
    ('apelacion', 'cumplimiento', 'SIGUIENTE'),
    ('conciliacion', 'terminacion-anticipada', 'SALIDA_ANTICIPADA'),
    ('audiencia-inicial', 'terminacion-anticipada', 'SALIDA_ANTICIPADA')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'admin-perdida-investidura'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'Acto administrativo demandado y su notificación', 'DOCUMENTO', TRUE, 1),
    ('via-administrativa', 'Recursos en sede administrativa y respuestas', 'DOCUMENTO', TRUE, 2),
    ('conciliacion', 'Solicitud de conciliación ante Procuraduría', 'DOCUMENTO', TRUE, 1),
    ('conciliacion', 'Constancia / acta de conciliación', 'DOCUMENTO', TRUE, 2),
    ('demanda', 'Demanda con anexos', 'DOCUMENTO', TRUE, 1),
    ('demanda', 'Expediente administrativo solicitado', 'DOCUMENTO', TRUE, 2),
    ('admision-traslado', 'Auto admisorio', 'DOCUMENTO', TRUE, 1),
    ('admision-traslado', 'Notificación a la entidad demandada', 'ACTUACION', TRUE, 2),
    ('audiencia-inicial', 'Audiencia inicial art. 180', 'ACTUACION', TRUE, 1),
    ('audiencia-inicial', 'Acta de la audiencia', 'DOCUMENTO', TRUE, 2),
    ('pruebas', 'Audiencia de pruebas art. 181', 'ACTUACION', TRUE, 1),
    ('alegatos-sentencia', 'Alegatos de conclusión', 'DOCUMENTO', TRUE, 1),
    ('alegatos-sentencia', 'Sentencia', 'DOCUMENTO', TRUE, 2),
    ('apelacion', 'Apelación interpuesta y sustentada', 'DOCUMENTO', TRUE, 1),
    ('cumplimiento', 'Solicitud de pago a la entidad', 'DOCUMENTO', TRUE, 1),
    ('cumplimiento', 'Seguimiento al pago / ejecutivo si vence el plazo', 'ACTUACION', TRUE, 2),
    ('terminacion-anticipada', 'Acuerdo / acta de terminación', 'DOCUMENTO', TRUE, 1)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'admin-perdida-investidura'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('via-administrativa', 'Caducidad pérdida de investidura', 5, 'ANOS', 'HECHO', TRUE, 'Ley 1881/2018 art. 6: 5 años desde el hecho (no está en el art. 164 CPACA).'),
    ('admision-traslado', 'Subsanar la demanda', 10, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 170: 10 días para subsanar la demanda inadmitida.'),
    ('admision-traslado', 'Traslado a la entidad y al Ministerio Público', 30, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 172: traslado de 30 días (ya no 25 comunes). La fecha de notificación registrada incluye los 2 días hábiles del art. 199.'),
    ('audiencia-inicial', 'Alegatos en sentencia anticipada', 10, 'HABIL', 'MANUAL', FALSE, 'CPACA art. 182A: alegatos escritos en 10 días cuando hay sentencia anticipada. Fecha disparadora: auto que la anuncia (manual).'),
    ('alegatos-sentencia', 'Alegatos de conclusión', 10, 'HABIL', 'ENTRADA_ETAPA', FALSE, 'CPACA art. 182: alegar en 10 días y fallar en 20 (o sentencia oral).'),
    ('apelacion', 'Apelar y sustentar la sentencia', 10, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 247: interponer Y sustentar la apelación en 10 días desde la notificación de la sentencia.'),
    ('apelacion', 'Apelación de autos', 3, 'HABIL', 'NOTIFICACION', FALSE, 'CPACA art. 244: apelación de autos en 3 días.'),
    ('cumplimiento', 'Pedir el pago de la condena', 3, 'MESES', 'EJECUTORIA', FALSE, 'CPACA arts. 192 y 195-4: pedir el pago dentro de los 3 meses desde la ejecutoria o cesan los intereses hasta pedirlo.'),
    ('cumplimiento', 'Pago de la condena dineraria', 10, 'MESES', 'EJECUTORIA', FALSE, 'CPACA art. 192: la entidad paga en máx. 10 meses desde la ejecutoria, previa solicitud.')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'admin-perdida-investidura'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Comercial — Societario [comercial-societario]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'comercial-societario', 'Comercial — Societario', t.id, NULL,
       'Ley 1258/2008 (SAS), Código de Comercio', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Comercial'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('diagnostico', 'Diagnóstico / debida diligencia', 1, FALSE, FALSE, 'Estudio del tipo societario, socios, capital y objeto; revisión de documentos si la sociedad ya existe.'),
    ('constitucion-reforma', 'Constitución o reforma', 2, FALSE, FALSE, 'SAS: documento privado autenticado e inscrito (Ley 1258 art. 5); personalidad desde la inscripción (art. 2). Sin inscribir: sociedad de hecho (art. 7).'),
    ('registro', 'Registro mercantil y RUT', 3, FALSE, FALSE, 'Inscripción en cámara de comercio (verificación de conformidad, art. 6), RUT, libros y actas. Renovación anual de matrícula (antes del 31 de marzo).'),
    ('operacion', 'Operación y contratación', 4, FALSE, FALSE, 'Contratos, nombramientos, reformas y gobierno corporativo; impugnación de actos de asamblea (CGP art. 382, caducidad 2 meses).'),
    ('cierre', 'Cierre del encargo', 5, TRUE, FALSE, 'Entrega de documentos y cierre del asunto consultivo.'),
    ('disolucion', 'Disolución y liquidación voluntaria', 6, TRUE, TRUE, 'Salida: disolución y liquidación voluntaria inscrita (Código de Comercio arts. 218 ss.).')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'comercial-societario'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('diagnostico', 'constitucion-reforma', 'SIGUIENTE'),
    ('constitucion-reforma', 'registro', 'SIGUIENTE'),
    ('registro', 'operacion', 'SIGUIENTE'),
    ('operacion', 'cierre', 'SIGUIENTE'),
    ('operacion', 'disolucion', 'SALIDA_ANTICIPADA')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'comercial-societario'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('diagnostico', 'Documentos de identidad de socios', 'DOCUMENTO', TRUE, 1),
    ('diagnostico', 'Definir tipo societario y estructura de capital', 'ACTUACION', TRUE, 2),
    ('constitucion-reforma', 'Estatutos / documento de constitución', 'DOCUMENTO', TRUE, 1),
    ('constitucion-reforma', 'Reforma estatutaria si aplica', 'DOCUMENTO', TRUE, 2),
    ('registro', 'Inscripción en registro mercantil', 'ACTUACION', TRUE, 1),
    ('registro', 'Certificado de existencia y representación', 'DOCUMENTO', TRUE, 2),
    ('registro', 'RUT y libros de comercio', 'ACTUACION', TRUE, 3),
    ('operacion', 'Minutas y contratos', 'DOCUMENTO', TRUE, 1),
    ('operacion', 'Actas de asamblea / junta', 'DOCUMENTO', TRUE, 2),
    ('cierre', 'Entregar documentos y cerrar', 'ACTUACION', TRUE, 1),
    ('disolucion', 'Acta de disolución y cuenta de liquidación', 'DOCUMENTO', TRUE, 1),
    ('disolucion', 'Inscripción de la liquidación', 'ACTUACION', TRUE, 2)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'comercial-societario'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('operacion', 'Impugnación de actos de asamblea', 2, 'MESES', 'HECHO', TRUE, 'CGP art. 382: caducidad de 2 meses para impugnar actos de asamblea/junta desde la fecha del acto (fecha del hecho). Solo aplica si el caso es una impugnación.')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'comercial-societario'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Comercial — Cobro de cartera [comercial-cobro]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'comercial-cobro', 'Comercial — Cobro de cartera', t.id, (SELECT s.id FROM subtipo_casos s JOIN tipo_casos t ON t.id = s.id_tipo_caso WHERE t.nombre = 'Comercial' AND s.nombre = 'Cobro de Cartera'),
       'Código de Comercio, CGP arts. 419-455', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Comercial'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('requerimiento', 'Requerimiento de pago', 1, FALSE, FALSE, 'Cobro prejurídico, verificación del título y de su prescripción; acuerdo de pago si es viable.'),
    ('demanda', 'Demanda ejecutiva / monitoria', 2, FALSE, FALSE, 'Ejecutivo CGP si hay título; monitorio si no hay título y es mínima cuantía (arts. 419-421).'),
    ('mandamiento-traslado', 'Mandamiento / requerimiento y traslado', 3, FALSE, FALSE, 'Notificación al deudor del mandamiento o del requerimiento monitorio.'),
    ('sentencia', 'Sentencia / seguir adelante', 4, FALSE, FALSE, 'Sentencia o auto de seguir adelante la ejecución (art. 440).'),
    ('liquidacion-remate', 'Liquidación y remate', 5, FALSE, FALSE, 'Liquidación del crédito, avalúo y remate (arts. 444-455).'),
    ('pago-cierre', 'Pago y cierre', 6, TRUE, FALSE, 'Pago total y levantamiento de cautelares.'),
    ('acuerdo-pago', 'Acuerdo de pago', 7, TRUE, TRUE, 'Salida: acuerdo de pago con el deudor.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'comercial-cobro'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('requerimiento', 'demanda', 'SIGUIENTE'),
    ('demanda', 'mandamiento-traslado', 'SIGUIENTE'),
    ('mandamiento-traslado', 'sentencia', 'SIGUIENTE'),
    ('sentencia', 'liquidacion-remate', 'SIGUIENTE'),
    ('liquidacion-remate', 'pago-cierre', 'SIGUIENTE'),
    ('requerimiento', 'acuerdo-pago', 'SALIDA_ANTICIPADA'),
    ('mandamiento-traslado', 'acuerdo-pago', 'SALIDA_ANTICIPADA')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'comercial-cobro'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('requerimiento', 'Título valor / documentos de la deuda', 'DOCUMENTO', TRUE, 1),
    ('requerimiento', 'Requerimiento escrito al deudor', 'ACTUACION', TRUE, 2),
    ('demanda', 'Demanda con título o documentos de la deuda', 'DOCUMENTO', TRUE, 1),
    ('demanda', 'Medidas cautelares si aplica', 'ACTUACION', TRUE, 2),
    ('mandamiento-traslado', 'Mandamiento de pago o requerimiento', 'DOCUMENTO', TRUE, 1),
    ('mandamiento-traslado', 'Notificación al deudor', 'ACTUACION', TRUE, 2),
    ('sentencia', 'Sentencia o auto de seguir adelante', 'DOCUMENTO', TRUE, 1),
    ('liquidacion-remate', 'Liquidación del crédito', 'DOCUMENTO', TRUE, 1),
    ('liquidacion-remate', 'Remate si aplica', 'ACTUACION', TRUE, 2),
    ('pago-cierre', 'Verificar pago total y cerrar', 'ACTUACION', TRUE, 1),
    ('acuerdo-pago', 'Acuerdo de pago firmado', 'DOCUMENTO', TRUE, 1)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'comercial-cobro'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('requerimiento', 'Prescripción de la acción cambiaria directa', 3, 'ANOS', 'HECHO', TRUE, 'Código de Comercio art. 789: 3 años desde el vencimiento del título (fecha del hecho = vencimiento). Regreso: 1 año. Sin título: valorar monitorio (mínima cuantía).'),
    ('mandamiento-traslado', 'Plazo para pagar (ejecutivo)', 5, 'HABIL', 'NOTIFICACION', FALSE, 'CGP art. 431: 5 días para pagar desde la notificación del mandamiento.'),
    ('mandamiento-traslado', 'Excepciones de mérito (ejecutivo)', 10, 'HABIL', 'NOTIFICACION', FALSE, 'CGP art. 442-1: 10 días para excepciones de mérito; reposición por defectos del título en 3 días (arts. 430, 442-3).'),
    ('mandamiento-traslado', 'Pagar u oponerse (monitorio)', 10, 'HABIL', 'NOTIFICACION', FALSE, 'CGP art. 421: en monitorio, 10 días para pagar u oponerse; con oposición se convierte en verbal sumario.')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'comercial-cobro'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Insolvencia — Ley 1116 reorganización [insolvencia-1116-reorganizacion]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'insolvencia-1116-reorganizacion', 'Insolvencia — Ley 1116 reorganización', t.id, (SELECT s.id FROM subtipo_casos s JOIN tipo_casos t ON t.id = s.id_tipo_caso WHERE t.nombre = 'Comercial' AND s.nombre = 'Insolvencia Ley 1116 Reorganización'),
       'Ley 1116/2006', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Comercial'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('solicitud-admision', 'Solicitud y admisión', 1, FALSE, FALSE, 'Juez del concurso: SuperSociedades (sociedades) o juez civil (persona natural comerciante). Supuestos: cesación de pagos (>90 días, 2+ obligaciones/acreedores, art. 9) o incapacidad de pago inminente. Efectos: suspensión de ejecutivos y no pagos previos sin autorización (arts. 17, 20).'),
    ('creditos-calificacion', 'Créditos, calificación y derechos de voto', 2, FALSE, FALSE, 'Presentación de créditos y proyectos de calificación/graduación y derechos de voto.'),
    ('objeciones', 'Traslado y objeciones', 3, FALSE, FALSE, 'Traslado de los proyectos y audiencia de resolución de objeciones.'),
    ('negociacion-acuerdo', 'Negociación del acuerdo', 4, FALSE, FALSE, 'Negociación del acuerdo de reorganización en el plazo legal desde la audiencia de objeciones.'),
    ('confirmacion', 'Audiencia de confirmación', 5, FALSE, FALSE, 'Confirmación judicial del acuerdo; obligatorio para todos los acreedores (art. 40).'),
    ('ejecucion-acuerdo', 'Ejecución del acuerdo', 6, TRUE, FALSE, 'Cumplimiento del acuerdo confirmado y terminación del proceso.'),
    ('liquidacion', 'Liquidación judicial', 7, TRUE, TRUE, 'Conversión/salida: fracaso de la reorganización lleva a liquidación judicial (arts. 47-50). Cambiar subtipo y asignar el flujo de liquidación.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'insolvencia-1116-reorganizacion'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('solicitud-admision', 'creditos-calificacion', 'SIGUIENTE'),
    ('creditos-calificacion', 'objeciones', 'SIGUIENTE'),
    ('objeciones', 'negociacion-acuerdo', 'SIGUIENTE'),
    ('negociacion-acuerdo', 'confirmacion', 'SIGUIENTE'),
    ('confirmacion', 'ejecucion-acuerdo', 'SIGUIENTE'),
    ('negociacion-acuerdo', 'liquidacion', 'CONVERSION'),
    ('confirmacion', 'liquidacion', 'CONVERSION')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'insolvencia-1116-reorganizacion'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('solicitud-admision', 'Solicitud de reorganización con estados financieros', 'DOCUMENTO', TRUE, 1),
    ('solicitud-admision', 'Lista de acreedores y créditos', 'DOCUMENTO', TRUE, 2),
    ('solicitud-admision', 'Verificar supuesto de insolvencia (art. 9)', 'ACTUACION', TRUE, 3),
    ('creditos-calificacion', 'Proyecto de calificación y graduación', 'DOCUMENTO', TRUE, 1),
    ('creditos-calificacion', 'Proyecto de derechos de voto', 'DOCUMENTO', TRUE, 2),
    ('objeciones', 'Objeciones presentadas / respondidas', 'DOCUMENTO', TRUE, 1),
    ('objeciones', 'Audiencia de resolución de objeciones', 'ACTUACION', TRUE, 2),
    ('negociacion-acuerdo', 'Propuesta de acuerdo de reorganización', 'DOCUMENTO', TRUE, 1),
    ('negociacion-acuerdo', 'Negociación con acreedores por clases', 'ACTUACION', TRUE, 2),
    ('confirmacion', 'Audiencia de confirmación', 'ACTUACION', TRUE, 1),
    ('confirmacion', 'Acuerdo confirmado', 'DOCUMENTO', TRUE, 2),
    ('ejecucion-acuerdo', 'Seguimiento a pagos del acuerdo', 'ACTUACION', TRUE, 1),
    ('liquidacion', 'Auto de apertura de liquidación', 'DOCUMENTO', TRUE, 1),
    ('liquidacion', 'Cambiar subtipo a Insolvencia Ley 1116 Liquidación', 'ACTUACION', TRUE, 2)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'insolvencia-1116-reorganizacion'
ON CONFLICT (id_etapa, texto) DO NOTHING;

-- Insolvencia — Ley 1116 liquidación judicial [insolvencia-1116-liquidacion]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'insolvencia-1116-liquidacion', 'Insolvencia — Ley 1116 liquidación judicial', t.id, (SELECT s.id FROM subtipo_casos s JOIN tipo_casos t ON t.id = s.id_tipo_caso WHERE t.nombre = 'Comercial' AND s.nombre = 'Insolvencia Ley 1116 Liquidación'),
       'Ley 1116/2006 arts. 47-50', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Comercial'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('apertura', 'Apertura de la liquidación', 1, FALSE, FALSE, 'Auto de apertura (arts. 47-50), designación de liquidador y aviso a acreedores.'),
    ('presentacion-creditos', 'Presentación de créditos', 2, FALSE, FALSE, 'Los acreedores presentan sus créditos al liquidador; presentar tarde posterga el crédito.'),
    ('graduacion-inventario', 'Graduación e inventario valorado', 3, FALSE, FALSE, 'Proyecto de graduación/calificación e inventario valorado de bienes.'),
    ('objeciones', 'Objeciones', 4, FALSE, FALSE, 'Objeciones al proyecto y su resolución.'),
    ('enajenacion', 'Enajenación de activos', 5, FALSE, FALSE, 'Venta de los bienes del deudor en el plazo legal.'),
    ('adjudicacion-pago', 'Adjudicación y pago', 6, FALSE, FALSE, 'Adjudicación a acreedores y pago según graduación.'),
    ('terminacion', 'Terminación', 7, TRUE, FALSE, 'Terminación del proceso de liquidación.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'insolvencia-1116-liquidacion'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('apertura', 'presentacion-creditos', 'SIGUIENTE'),
    ('presentacion-creditos', 'graduacion-inventario', 'SIGUIENTE'),
    ('graduacion-inventario', 'objeciones', 'SIGUIENTE'),
    ('objeciones', 'enajenacion', 'SIGUIENTE'),
    ('enajenacion', 'adjudicacion-pago', 'SIGUIENTE'),
    ('adjudicacion-pago', 'terminacion', 'SIGUIENTE')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'insolvencia-1116-liquidacion'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('apertura', 'Auto de apertura', 'DOCUMENTO', TRUE, 1),
    ('apertura', 'Aviso a acreedores', 'ACTUACION', TRUE, 2),
    ('presentacion-creditos', 'Créditos presentados con soportes', 'DOCUMENTO', TRUE, 1),
    ('graduacion-inventario', 'Proyecto de graduación', 'DOCUMENTO', TRUE, 1),
    ('graduacion-inventario', 'Inventario valorado', 'DOCUMENTO', TRUE, 2),
    ('objeciones', 'Objeciones y respuestas', 'DOCUMENTO', TRUE, 1),
    ('enajenacion', 'Enajenación de activos', 'ACTUACION', TRUE, 1),
    ('adjudicacion-pago', 'Acuerdo / auto de adjudicación', 'DOCUMENTO', TRUE, 1),
    ('terminacion', 'Verificar terminación y archivo', 'ACTUACION', TRUE, 1)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'insolvencia-1116-liquidacion'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('presentacion-creditos', 'Presentar créditos al liquidador', 20, 'HABIL', 'MANUAL', FALSE, 'Ley 1116 art. 48-5: 20 días para presentar créditos al liquidador desde el aviso. Fecha disparadora: aviso de apertura (manual).')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'insolvencia-1116-liquidacion'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Insolvencia — Persona natural [insolvencia-persona-natural]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'insolvencia-persona-natural', 'Insolvencia — Persona natural', t.id, (SELECT s.id FROM subtipo_casos s JOIN tipo_casos t ON t.id = s.id_tipo_caso WHERE t.nombre = 'Comercial' AND s.nombre = 'Insolvencia Persona Natural'),
       'CGP arts. 531-576, Ley 2445/2025', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Comercial'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('negociacion', 'Negociación de deudas', 1, FALSE, FALSE, 'Ante centro de conciliación o notaría. Incluye pequeño comerciante (activos ≤1.000 SMLMV sin vivienda/vehículo de trabajo, Ley 2445/2025); cesación: 2+ obligaciones, 2+ acreedores, >90 días y mora ≥30% del pasivo (art. 538). Acuerdo con >50% de los créditos.'),
    ('acuerdo-convalidacion', 'Acuerdo / convalidación', 2, FALSE, FALSE, 'Acuerdo de pago en la negociación o convalidación de acuerdo privado (art. 562).'),
    ('liquidacion-patrimonial', 'Liquidación patrimonial', 3, FALSE, TRUE, 'Sin acuerdo: liquidación patrimonial ante juez civil (art. 563); saldos insolutos quedan como obligaciones naturales.'),
    ('cierre', 'Cierre', 4, TRUE, FALSE, 'Cumplimiento del acuerdo o terminación de la liquidación.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'insolvencia-persona-natural'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('negociacion', 'acuerdo-convalidacion', 'SIGUIENTE'),
    ('acuerdo-convalidacion', 'cierre', 'SIGUIENTE'),
    ('negociacion', 'liquidacion-patrimonial', 'CONVERSION'),
    ('liquidacion-patrimonial', 'cierre', 'SIGUIENTE')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'insolvencia-persona-natural'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('negociacion', 'Solicitud de negociación con lista de acreedores', 'DOCUMENTO', TRUE, 1),
    ('negociacion', 'Verificar cesación de pagos (art. 538)', 'ACTUACION', TRUE, 2),
    ('acuerdo-convalidacion', 'Acuerdo de pago firmado / convalidado', 'DOCUMENTO', TRUE, 1),
    ('liquidacion-patrimonial', 'Demanda de liquidación patrimonial', 'DOCUMENTO', TRUE, 1),
    ('liquidacion-patrimonial', 'Inventario de bienes y deudas', 'DOCUMENTO', TRUE, 2),
    ('cierre', 'Seguimiento al cumplimiento y cierre', 'ACTUACION', TRUE, 1)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'insolvencia-persona-natural'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('negociacion', 'Negociación de deudas', 60, 'HABIL', 'ENTRADA_ETAPA', FALSE, 'CGP arts. 531 ss.: negociación en 60 días, prorrogable 30 más (Ley 2445/2025).'),
    ('negociacion', 'Prórroga de la negociación', 30, 'HABIL', 'MANUAL', FALSE, 'CGP: prórroga de 30 días de la negociación si se acuerda. Fecha disparadora: acuerdo de prórroga (manual).')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'insolvencia-persona-natural'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Tutela — Ordinaria [tutela-ordinaria]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'tutela-ordinaria', 'Tutela — Ordinaria', t.id, NULL,
       'Decreto 2591/1991, Constitución art. 86', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Tutela'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('radicacion', 'Radicación', 1, FALSE, FALSE, 'Todos los días y horas hábiles (art. 1); reparto inmediato. Sin caducidad, pero exige inmediatez razonable. Medida provisional urgente (art. 7) desde la admisión.'),
    ('admision-informes', 'Admisión e informes', 2, FALSE, FALSE, 'El juez pide informe al accionado en el término que fije.'),
    ('fallo-primera', 'Fallo de primera instancia', 3, FALSE, FALSE, 'Fallo en 10 días desde la presentación (art. 29); la orden se cumple en máx. 48 horas.'),
    ('impugnacion', 'Impugnación', 4, FALSE, FALSE, 'Impugnación y remisión al superior (art. 32).'),
    ('fallo-segunda', 'Fallo de segunda instancia', 5, FALSE, FALSE, 'Decisión del superior; remisión a la Corte Constitucional.'),
    ('revision-corte', 'Revisión Corte Constitucional', 6, FALSE, FALSE, 'Selección eventual (arts. 33-36): no es tercera instancia; insistencia posible.'),
    ('cumplimiento-desacato', 'Cumplimiento / desacato', 7, TRUE, FALSE, 'Requerimientos de cumplimiento (art. 27) e incidente de desacato (art. 52): arresto hasta 6 meses y multa hasta 20 SMLMV; consulta al superior en 3 días.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'tutela-ordinaria'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('radicacion', 'admision-informes', 'SIGUIENTE'),
    ('admision-informes', 'fallo-primera', 'SIGUIENTE'),
    ('fallo-primera', 'impugnacion', 'SIGUIENTE'),
    ('impugnacion', 'fallo-segunda', 'SIGUIENTE'),
    ('fallo-segunda', 'revision-corte', 'SIGUIENTE'),
    ('revision-corte', 'cumplimiento-desacato', 'SIGUIENTE'),
    ('fallo-primera', 'cumplimiento-desacato', 'SALIDA_ANTICIPADA')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'tutela-ordinaria'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('radicacion', 'Escrito de tutela con pruebas', 'DOCUMENTO', TRUE, 1),
    ('radicacion', 'Solicitar medida provisional si urge (art. 7)', 'ACTUACION', TRUE, 2),
    ('radicacion', 'Verificar inmediatez y subsidiariedad', 'ACTUACION', TRUE, 3),
    ('admision-informes', 'Auto admisorio', 'DOCUMENTO', TRUE, 1),
    ('admision-informes', 'Seguimiento al informe del accionado', 'ACTUACION', TRUE, 2),
    ('fallo-primera', 'Fallo de primera instancia', 'DOCUMENTO', TRUE, 1),
    ('fallo-primera', 'Verificar cumplimiento en 48 horas', 'ACTUACION', TRUE, 2),
    ('impugnacion', 'Escrito de impugnación', 'DOCUMENTO', TRUE, 1),
    ('fallo-segunda', 'Fallo de segunda instancia', 'DOCUMENTO', TRUE, 1),
    ('revision-corte', 'Seguimiento a selección / insistencia si aplica', 'ACTUACION', TRUE, 1),
    ('cumplimiento-desacato', 'Verificar cumplimiento con prueba', 'ACTUACION', TRUE, 1),
    ('cumplimiento-desacato', 'Incidente de desacato si incumple', 'DOCUMENTO', TRUE, 2)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'tutela-ordinaria'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('radicacion', 'Corrección de la tutela', 3, 'HABIL_SIN_VACANCIA', 'ENTRADA_ETAPA', FALSE, 'Decreto 2591/1991. Cómputo conservador: días hábiles sin descontar vacancia judicial (práctica mayoritaria; el decreto dice «días»). Alertar como si venciera antes. Art. 17: corregir en 3 días si no se determina el hecho o la razón, so pena de rechazo.'),
    ('admision-informes', 'Informe del accionado', 3, 'HABIL_SIN_VACANCIA', 'MANUAL', FALSE, 'Decreto 2591/1991. Cómputo conservador: días hábiles sin descontar vacancia judicial (práctica mayoritaria; el decreto dice «días»). Alertar como si venciera antes. Art. 19: informe en 1 a 3 días según fije el juez; se propone el máximo (3). Fecha disparadora: auto admisorio (manual).'),
    ('fallo-primera', 'Fallo de primera instancia', 10, 'HABIL_SIN_VACANCIA', 'MANUAL', FALSE, 'Decreto 2591/1991. Cómputo conservador: días hábiles sin descontar vacancia judicial (práctica mayoritaria; el decreto dice «días»). Alertar como si venciera antes. Art. 29: fallo en 10 días desde la presentación. Fecha disparadora: radicación (manual; si el caso se creó al radicar, usar la entrada a Radicación).'),
    ('fallo-primera', 'Cumplimiento de la orden', 48, 'HORAS', 'MANUAL', FALSE, 'Decreto 2591 art. 29: la orden del fallo se cumple en plazo perentorio máx. de 48 horas corridas desde la notificación del fallo (manual).'),
    ('fallo-primera', 'Impugnación del fallo', 3, 'HABIL_SIN_VACANCIA', 'NOTIFICACION', FALSE, 'Decreto 2591/1991. Cómputo conservador: días hábiles sin descontar vacancia judicial (práctica mayoritaria; el decreto dice «días»). Alertar como si venciera antes. Art. 31: impugnar en 3 días desde la notificación; impugnar NO suspende el cumplimiento.'),
    ('impugnacion', 'Fallo de segunda instancia', 20, 'HABIL_SIN_VACANCIA', 'ENTRADA_ETAPA', FALSE, 'Decreto 2591/1991. Cómputo conservador: días hábiles sin descontar vacancia judicial (práctica mayoritaria; el decreto dice «días»). Alertar como si venciera antes. Art. 32: fallo de segunda instancia en 20 días desde la recepción del expediente (remisión en 2 días).'),
    ('fallo-segunda', 'Remisión a la Corte Constitucional', 10, 'HABIL_SIN_VACANCIA', 'EJECUTORIA', FALSE, 'Decreto 2591/1991. Cómputo conservador: días hábiles sin descontar vacancia judicial (práctica mayoritaria; el decreto dice «días»). Alertar como si venciera antes. Art. 32: remisión a la Corte en 10 días desde la ejecutoria de segunda instancia (día siguiente si no se impugnó, art. 31).'),
    ('cumplimiento-desacato', 'Consulta del desacato', 3, 'HABIL_SIN_VACANCIA', 'MANUAL', FALSE, 'Decreto 2591/1991. Cómputo conservador: días hábiles sin descontar vacancia judicial (práctica mayoritaria; el decreto dice «días»). Alertar como si venciera antes. Art. 52: la sanción de desacato se consulta al superior en 3 días. Fecha disparadora: auto sancionatorio (manual).')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'tutela-ordinaria'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Tutela — Contra providencia judicial [tutela-contra-providencia]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'tutela-contra-providencia', 'Tutela — Contra providencia judicial', t.id, (SELECT s.id FROM subtipo_casos s JOIN tipo_casos t ON t.id = s.id_tipo_caso WHERE t.nombre = 'Tutela' AND s.nombre = 'Tutela Contra Providencia'),
       'Decreto 2591/1991, Constitución art. 86', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Tutela'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('verificacion-requisitos', 'Verificación de requisitos (C-590/2005)', 1, FALSE, FALSE, 'Legitimación, relevancia constitucional, inmediatez, subsidiariedad (agotar recursos ordinarios/extraordinarios salvo perjuicio irremediable), efecto decisivo, identificación de hechos/derechos; no procede contra sentencias de tutela. Causal específica: defecto orgánico, procedimental, fáctico, sustantivo, error inducido, decisión sin motivación, desconocimiento del precedente o violación directa de la Constitución.'),
    ('radicacion', 'Radicación', 2, FALSE, FALSE, 'Todos los días y horas hábiles (art. 1); reparto inmediato. Sin caducidad, pero exige inmediatez razonable. Medida provisional urgente (art. 7) desde la admisión.'),
    ('admision-informes', 'Admisión e informes', 3, FALSE, FALSE, 'El juez pide informe al accionado en el término que fije.'),
    ('fallo-primera', 'Fallo de primera instancia', 4, FALSE, FALSE, 'Fallo en 10 días desde la presentación (art. 29); la orden se cumple en máx. 48 horas.'),
    ('impugnacion', 'Impugnación', 5, FALSE, FALSE, 'Impugnación y remisión al superior (art. 32).'),
    ('fallo-segunda', 'Fallo de segunda instancia', 6, FALSE, FALSE, 'Decisión del superior; remisión a la Corte Constitucional.'),
    ('revision-corte', 'Revisión Corte Constitucional', 7, FALSE, FALSE, 'Selección eventual (arts. 33-36): no es tercera instancia; insistencia posible.'),
    ('cumplimiento-desacato', 'Cumplimiento / desacato', 8, TRUE, FALSE, 'Requerimientos de cumplimiento (art. 27) e incidente de desacato (art. 52): arresto hasta 6 meses y multa hasta 20 SMLMV; consulta al superior en 3 días.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'tutela-contra-providencia'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('verificacion-requisitos', 'radicacion', 'SIGUIENTE'),
    ('radicacion', 'admision-informes', 'SIGUIENTE'),
    ('admision-informes', 'fallo-primera', 'SIGUIENTE'),
    ('fallo-primera', 'impugnacion', 'SIGUIENTE'),
    ('impugnacion', 'fallo-segunda', 'SIGUIENTE'),
    ('fallo-segunda', 'revision-corte', 'SIGUIENTE'),
    ('revision-corte', 'cumplimiento-desacato', 'SIGUIENTE'),
    ('fallo-primera', 'cumplimiento-desacato', 'SALIDA_ANTICIPADA')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'tutela-contra-providencia'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('verificacion-requisitos', 'Verificar requisitos generales C-590/2005', 'ACTUACION', TRUE, 1),
    ('verificacion-requisitos', 'Providencia atacada y recursos agotados', 'DOCUMENTO', TRUE, 2),
    ('verificacion-requisitos', 'Identificar la causal específica de procedibilidad', 'ACTUACION', TRUE, 3),
    ('radicacion', 'Escrito de tutela con pruebas', 'DOCUMENTO', TRUE, 1),
    ('radicacion', 'Solicitar medida provisional si urge (art. 7)', 'ACTUACION', TRUE, 2),
    ('radicacion', 'Verificar inmediatez y subsidiariedad', 'ACTUACION', TRUE, 3),
    ('admision-informes', 'Auto admisorio', 'DOCUMENTO', TRUE, 1),
    ('admision-informes', 'Seguimiento al informe del accionado', 'ACTUACION', TRUE, 2),
    ('fallo-primera', 'Fallo de primera instancia', 'DOCUMENTO', TRUE, 1),
    ('fallo-primera', 'Verificar cumplimiento en 48 horas', 'ACTUACION', TRUE, 2),
    ('impugnacion', 'Escrito de impugnación', 'DOCUMENTO', TRUE, 1),
    ('fallo-segunda', 'Fallo de segunda instancia', 'DOCUMENTO', TRUE, 1),
    ('revision-corte', 'Seguimiento a selección / insistencia si aplica', 'ACTUACION', TRUE, 1),
    ('cumplimiento-desacato', 'Verificar cumplimiento con prueba', 'ACTUACION', TRUE, 1),
    ('cumplimiento-desacato', 'Incidente de desacato si incumple', 'DOCUMENTO', TRUE, 2)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'tutela-contra-providencia'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('radicacion', 'Corrección de la tutela', 3, 'HABIL_SIN_VACANCIA', 'ENTRADA_ETAPA', FALSE, 'Decreto 2591/1991. Cómputo conservador: días hábiles sin descontar vacancia judicial (práctica mayoritaria; el decreto dice «días»). Alertar como si venciera antes. Art. 17: corregir en 3 días si no se determina el hecho o la razón, so pena de rechazo.'),
    ('admision-informes', 'Informe del accionado', 3, 'HABIL_SIN_VACANCIA', 'MANUAL', FALSE, 'Decreto 2591/1991. Cómputo conservador: días hábiles sin descontar vacancia judicial (práctica mayoritaria; el decreto dice «días»). Alertar como si venciera antes. Art. 19: informe en 1 a 3 días según fije el juez; se propone el máximo (3). Fecha disparadora: auto admisorio (manual).'),
    ('fallo-primera', 'Fallo de primera instancia', 10, 'HABIL_SIN_VACANCIA', 'MANUAL', FALSE, 'Decreto 2591/1991. Cómputo conservador: días hábiles sin descontar vacancia judicial (práctica mayoritaria; el decreto dice «días»). Alertar como si venciera antes. Art. 29: fallo en 10 días desde la presentación. Fecha disparadora: radicación (manual; si el caso se creó al radicar, usar la entrada a Radicación).'),
    ('fallo-primera', 'Cumplimiento de la orden', 48, 'HORAS', 'MANUAL', FALSE, 'Decreto 2591 art. 29: la orden del fallo se cumple en plazo perentorio máx. de 48 horas corridas desde la notificación del fallo (manual).'),
    ('fallo-primera', 'Impugnación del fallo', 3, 'HABIL_SIN_VACANCIA', 'NOTIFICACION', FALSE, 'Decreto 2591/1991. Cómputo conservador: días hábiles sin descontar vacancia judicial (práctica mayoritaria; el decreto dice «días»). Alertar como si venciera antes. Art. 31: impugnar en 3 días desde la notificación; impugnar NO suspende el cumplimiento.'),
    ('impugnacion', 'Fallo de segunda instancia', 20, 'HABIL_SIN_VACANCIA', 'ENTRADA_ETAPA', FALSE, 'Decreto 2591/1991. Cómputo conservador: días hábiles sin descontar vacancia judicial (práctica mayoritaria; el decreto dice «días»). Alertar como si venciera antes. Art. 32: fallo de segunda instancia en 20 días desde la recepción del expediente (remisión en 2 días).'),
    ('fallo-segunda', 'Remisión a la Corte Constitucional', 10, 'HABIL_SIN_VACANCIA', 'EJECUTORIA', FALSE, 'Decreto 2591/1991. Cómputo conservador: días hábiles sin descontar vacancia judicial (práctica mayoritaria; el decreto dice «días»). Alertar como si venciera antes. Art. 32: remisión a la Corte en 10 días desde la ejecutoria de segunda instancia (día siguiente si no se impugnó, art. 31).'),
    ('cumplimiento-desacato', 'Consulta del desacato', 3, 'HABIL_SIN_VACANCIA', 'MANUAL', FALSE, 'Decreto 2591/1991. Cómputo conservador: días hábiles sin descontar vacancia judicial (práctica mayoritaria; el decreto dice «días»). Alertar como si venciera antes. Art. 52: la sanción de desacato se consulta al superior en 3 días. Fecha disparadora: auto sancionatorio (manual).')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'tutela-contra-providencia'
ON CONFLICT (id_etapa, nombre) DO NOTHING;

-- Tutela — Ordinaria (desde Administrativo) [admin-accion-tutela]
INSERT INTO flujos_rama (clave, nombre, id_tipo_caso, id_subtipo_caso,
        version_normativa, vigencia_desde, vigencia_hasta, id_firma, activo)
SELECT 'admin-accion-tutela', 'Tutela — Ordinaria (desde Administrativo)', t.id, (SELECT s.id FROM subtipo_casos s JOIN tipo_casos t ON t.id = s.id_tipo_caso WHERE t.nombre = 'Administrativo' AND s.nombre = 'Acción de Tutela'),
       'Decreto 2591/1991, Constitución art. 86', NULL, NULL, NULL, TRUE
FROM tipo_casos t WHERE t.nombre = 'Administrativo'
ON CONFLICT (clave) DO NOTHING;
INSERT INTO etapas_flujo (id_flujo, clave, nombre, orden, es_terminal, es_salida_anticipada, descripcion)
SELECT fl.id, v.clave, v.nombre, v.orden, v.es_terminal, v.es_salida, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('radicacion', 'Radicación', 1, FALSE, FALSE, 'Todos los días y horas hábiles (art. 1); reparto inmediato. Sin caducidad, pero exige inmediatez razonable. Medida provisional urgente (art. 7) desde la admisión.'),
    ('admision-informes', 'Admisión e informes', 2, FALSE, FALSE, 'El juez pide informe al accionado en el término que fije.'),
    ('fallo-primera', 'Fallo de primera instancia', 3, FALSE, FALSE, 'Fallo en 10 días desde la presentación (art. 29); la orden se cumple en máx. 48 horas.'),
    ('impugnacion', 'Impugnación', 4, FALSE, FALSE, 'Impugnación y remisión al superior (art. 32).'),
    ('fallo-segunda', 'Fallo de segunda instancia', 5, FALSE, FALSE, 'Decisión del superior; remisión a la Corte Constitucional.'),
    ('revision-corte', 'Revisión Corte Constitucional', 6, FALSE, FALSE, 'Selección eventual (arts. 33-36): no es tercera instancia; insistencia posible.'),
    ('cumplimiento-desacato', 'Cumplimiento / desacato', 7, TRUE, FALSE, 'Requerimientos de cumplimiento (art. 27) e incidente de desacato (art. 52): arresto hasta 6 meses y multa hasta 20 SMLMV; consulta al superior en 3 días.')
) AS v(clave, nombre, orden, es_terminal, es_salida, descripcion) ON TRUE
WHERE fl.clave = 'admin-accion-tutela'
ON CONFLICT (id_flujo, clave) DO NOTHING;
INSERT INTO transiciones_etapa (id_etapa_origen, id_etapa_destino, tipo)
SELECT eo.id, ed.id, v.tipo
FROM flujos_rama fl
JOIN (VALUES
    ('radicacion', 'admision-informes', 'SIGUIENTE'),
    ('admision-informes', 'fallo-primera', 'SIGUIENTE'),
    ('fallo-primera', 'impugnacion', 'SIGUIENTE'),
    ('impugnacion', 'fallo-segunda', 'SIGUIENTE'),
    ('fallo-segunda', 'revision-corte', 'SIGUIENTE'),
    ('revision-corte', 'cumplimiento-desacato', 'SIGUIENTE'),
    ('fallo-primera', 'cumplimiento-desacato', 'SALIDA_ANTICIPADA')
) AS v(origen, destino, tipo) ON TRUE
JOIN etapas_flujo eo ON eo.id_flujo = fl.id AND eo.clave = v.origen
JOIN etapas_flujo ed ON ed.id_flujo = fl.id AND ed.clave = v.destino
WHERE fl.clave = 'admin-accion-tutela'
ON CONFLICT (id_etapa_origen, id_etapa_destino) DO NOTHING;
INSERT INTO checklist_etapa (id_etapa, texto, tipo, sugerido, orden)
SELECT et.id, v.texto, v.tipo, v.sugerido, v.orden
FROM flujos_rama fl
JOIN (VALUES
    ('radicacion', 'Escrito de tutela con pruebas', 'DOCUMENTO', TRUE, 1),
    ('radicacion', 'Solicitar medida provisional si urge (art. 7)', 'ACTUACION', TRUE, 2),
    ('radicacion', 'Verificar inmediatez y subsidiariedad', 'ACTUACION', TRUE, 3),
    ('admision-informes', 'Auto admisorio', 'DOCUMENTO', TRUE, 1),
    ('admision-informes', 'Seguimiento al informe del accionado', 'ACTUACION', TRUE, 2),
    ('fallo-primera', 'Fallo de primera instancia', 'DOCUMENTO', TRUE, 1),
    ('fallo-primera', 'Verificar cumplimiento en 48 horas', 'ACTUACION', TRUE, 2),
    ('impugnacion', 'Escrito de impugnación', 'DOCUMENTO', TRUE, 1),
    ('fallo-segunda', 'Fallo de segunda instancia', 'DOCUMENTO', TRUE, 1),
    ('revision-corte', 'Seguimiento a selección / insistencia si aplica', 'ACTUACION', TRUE, 1),
    ('cumplimiento-desacato', 'Verificar cumplimiento con prueba', 'ACTUACION', TRUE, 1),
    ('cumplimiento-desacato', 'Incidente de desacato si incumple', 'DOCUMENTO', TRUE, 2)
) AS v(etapa, texto, tipo, sugerido, orden) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'admin-accion-tutela'
ON CONFLICT (id_etapa, texto) DO NOTHING;
INSERT INTO plazos_etapa (id_etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion)
SELECT et.id, v.nombre, v.cantidad, v.tipo_termino, v.evento, v.es_caducidad, v.descripcion
FROM flujos_rama fl
JOIN (VALUES
    ('radicacion', 'Corrección de la tutela', 3, 'HABIL_SIN_VACANCIA', 'ENTRADA_ETAPA', FALSE, 'Decreto 2591/1991. Cómputo conservador: días hábiles sin descontar vacancia judicial (práctica mayoritaria; el decreto dice «días»). Alertar como si venciera antes. Art. 17: corregir en 3 días si no se determina el hecho o la razón, so pena de rechazo.'),
    ('admision-informes', 'Informe del accionado', 3, 'HABIL_SIN_VACANCIA', 'MANUAL', FALSE, 'Decreto 2591/1991. Cómputo conservador: días hábiles sin descontar vacancia judicial (práctica mayoritaria; el decreto dice «días»). Alertar como si venciera antes. Art. 19: informe en 1 a 3 días según fije el juez; se propone el máximo (3). Fecha disparadora: auto admisorio (manual).'),
    ('fallo-primera', 'Fallo de primera instancia', 10, 'HABIL_SIN_VACANCIA', 'MANUAL', FALSE, 'Decreto 2591/1991. Cómputo conservador: días hábiles sin descontar vacancia judicial (práctica mayoritaria; el decreto dice «días»). Alertar como si venciera antes. Art. 29: fallo en 10 días desde la presentación. Fecha disparadora: radicación (manual; si el caso se creó al radicar, usar la entrada a Radicación).'),
    ('fallo-primera', 'Cumplimiento de la orden', 48, 'HORAS', 'MANUAL', FALSE, 'Decreto 2591 art. 29: la orden del fallo se cumple en plazo perentorio máx. de 48 horas corridas desde la notificación del fallo (manual).'),
    ('fallo-primera', 'Impugnación del fallo', 3, 'HABIL_SIN_VACANCIA', 'NOTIFICACION', FALSE, 'Decreto 2591/1991. Cómputo conservador: días hábiles sin descontar vacancia judicial (práctica mayoritaria; el decreto dice «días»). Alertar como si venciera antes. Art. 31: impugnar en 3 días desde la notificación; impugnar NO suspende el cumplimiento.'),
    ('impugnacion', 'Fallo de segunda instancia', 20, 'HABIL_SIN_VACANCIA', 'ENTRADA_ETAPA', FALSE, 'Decreto 2591/1991. Cómputo conservador: días hábiles sin descontar vacancia judicial (práctica mayoritaria; el decreto dice «días»). Alertar como si venciera antes. Art. 32: fallo de segunda instancia en 20 días desde la recepción del expediente (remisión en 2 días).'),
    ('fallo-segunda', 'Remisión a la Corte Constitucional', 10, 'HABIL_SIN_VACANCIA', 'EJECUTORIA', FALSE, 'Decreto 2591/1991. Cómputo conservador: días hábiles sin descontar vacancia judicial (práctica mayoritaria; el decreto dice «días»). Alertar como si venciera antes. Art. 32: remisión a la Corte en 10 días desde la ejecutoria de segunda instancia (día siguiente si no se impugnó, art. 31).'),
    ('cumplimiento-desacato', 'Consulta del desacato', 3, 'HABIL_SIN_VACANCIA', 'MANUAL', FALSE, 'Decreto 2591/1991. Cómputo conservador: días hábiles sin descontar vacancia judicial (práctica mayoritaria; el decreto dice «días»). Alertar como si venciera antes. Art. 52: la sanción de desacato se consulta al superior en 3 días. Fecha disparadora: auto sancionatorio (manual).')
) AS v(etapa, nombre, cantidad, tipo_termino, evento, es_caducidad, descripcion) ON TRUE
JOIN etapas_flujo et ON et.id_flujo = fl.id AND et.clave = v.etapa
WHERE fl.clave = 'admin-accion-tutela'
ON CONFLICT (id_etapa, nombre) DO NOTHING;
