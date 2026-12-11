-- ============================================================================
-- V7__baremo.sql
-- Baremo configurable + tramos de liquidación (Fase 2A-1).
--
-- Contenido:
--   1. Tabla baremo: un baremo por tipo de caso (UNIQUE id_tipo_caso),
--      con vigencia (desde/hasta, extremos abiertos si son NULL),
--      descripción y flag activo.
--   2. Tabla baremo_tramo: rangos de cuantía [desde, hasta) con porcentaje
--      y tope máximo por tramo (hasta NULL = tramo final abierto;
--      tope_maximo NULL = sin tope). UNIQUE (id_baremo, desde).
--   3. Siembra de ejemplo FICTICIA (no oficial, solo para demo): baremos
--      de Civil, Laboral y Familia, con 2-3 tramos cada uno. Los tipos se
--      resuelven por NOMBRE (seed datos_semilla.sql: 'Civil', 'Penal',
--      'Laboral', 'Familia', 'Comercial', 'Administrativo'); nunca por id.
--
-- Todo es IDEMPOTENTE (CREATE TABLE IF NOT EXISTS / ON CONFLICT DO NOTHING /
-- ADD ... IF NOT EXISTS) para que la migración pueda reintentarse sin error
-- si falla a mitad, igual que V1–V6.
--
-- APLICACIÓN MANUAL: Flyway no migra en el PC de Daniel (no hay
-- flyway_schema_history pese a la configuración correcta; además
-- spring-boot-starter-flyway solo está en alcance test), así que esta V7
-- se aplica a mano en pgAdmin, igual que V1–V6. NO editar V1–V6.
--
-- DECISIÓN DE CÁLCULO (ver BaremoServiceImpl / CalculadoraLiquidacion):
-- la liquidación aplica UN SOLO tramo (el que contiene a la cuantía,
-- intervalo semiabierto [desde, hasta)): honorario = min(cuantía *
-- porcentaje / 100, tope_maximo). NO es progresivo por tramos acumulados.
-- La cuantía NO vive en la entidad Caso (no hay columna de cuantía):
-- el endpoint de liquidación la recibe por parámetro en cada consulta.
-- ============================================================================

CREATE TABLE IF NOT EXISTS baremo (
    id SERIAL PRIMARY KEY,
    -- Un baremo por tipo de caso. Si a futuro se quiere historiar baremos
    -- (varias versiones por tipo), esta UNIQUE debe sustituirse por una
    -- UNIQUE (id_tipo_caso, vigencia_desde) + lógica de vigencia en el
    -- servicio; hoy un tipo tiene, como mucho, un baremo.
    id_tipo_caso INTEGER NOT NULL UNIQUE REFERENCES tipo_casos(id),
    descripcion VARCHAR(255),
    -- Vigencia del baremo. NULL en un extremo = abierto por ese lado.
    -- El servicio rechaza calcular con un baremo fuera de su vigencia.
    vigencia_desde DATE,
    vigencia_hasta DATE,
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    CHECK (vigencia_desde IS NULL OR vigencia_hasta IS NULL
           OR vigencia_desde <= vigencia_hasta)
);
CREATE INDEX IF NOT EXISTS idx_baremo_tipo_caso ON baremo(id_tipo_caso);

CREATE TABLE IF NOT EXISTS baremo_tramo (
    id SERIAL PRIMARY KEY,
    id_baremo INTEGER NOT NULL REFERENCES baremo(id) ON DELETE CASCADE,
    -- Rango de cuantía en COP, intervalo semiabierto [desde, hasta):
    -- una cuantía exactamente igual a `hasta` pertenece al tramo siguiente.
    desde NUMERIC(19, 2) NOT NULL,
    -- NULL = tramo final abierto (sin límite superior).
    hasta NUMERIC(19, 2),
    -- Porcentaje del honorario sobre la cuantía (0 < porcentaje <= 100).
    porcentaje NUMERIC(5, 2) NOT NULL,
    -- Tope máximo del honorario en este tramo. NULL = sin tope.
    tope_maximo NUMERIC(19, 2),
    UNIQUE (id_baremo, desde),
    CHECK (desde >= 0),
    CHECK (hasta IS NULL OR hasta > desde),
    CHECK (porcentaje > 0 AND porcentaje <= 100),
    CHECK (tope_maximo IS NULL OR tope_maximo >= 0)
);
CREATE INDEX IF NOT EXISTS idx_baremo_tramo_baremo ON baremo_tramo(id_baremo);

-- ----------------------------------------------------------------------------
-- Siembra de ejemplo FICTICIA (no oficial). Valores inventados solo para
-- demo y para probar el cálculo; no corresponden a ninguna tarifa real.
-- ----------------------------------------------------------------------------

-- Baremo Civil (ejemplo): 30% hasta 10M (tope 2M), 25% hasta 50M (tope 8M),
-- 20% en adelante (tope 20M).
INSERT INTO baremo (id_tipo_caso, descripcion, vigencia_desde, vigencia_hasta, activo)
SELECT id, 'Baremo de ejemplo — Civil (ficticio, no oficial)', DATE '2026-01-01', NULL, TRUE
FROM tipo_casos WHERE nombre = 'Civil'
ON CONFLICT (id_tipo_caso) DO NOTHING;

INSERT INTO baremo_tramo (id_baremo, desde, hasta, porcentaje, tope_maximo)
SELECT b.id, 0, 10000000, 30, 2000000
FROM baremo b WHERE b.id_tipo_caso = (SELECT id FROM tipo_casos WHERE nombre = 'Civil')
ON CONFLICT (id_baremo, desde) DO NOTHING;

INSERT INTO baremo_tramo (id_baremo, desde, hasta, porcentaje, tope_maximo)
SELECT b.id, 10000000, 50000000, 25, 8000000
FROM baremo b WHERE b.id_tipo_caso = (SELECT id FROM tipo_casos WHERE nombre = 'Civil')
ON CONFLICT (id_baremo, desde) DO NOTHING;

INSERT INTO baremo_tramo (id_baremo, desde, hasta, porcentaje, tope_maximo)
SELECT b.id, 50000000, NULL, 20, 20000000
FROM baremo b WHERE b.id_tipo_caso = (SELECT id FROM tipo_casos WHERE nombre = 'Civil')
ON CONFLICT (id_baremo, desde) DO NOTHING;

-- Baremo Laboral (ejemplo): 25% hasta 5M (tope 1M), 20% hasta 30M (tope 4M),
-- 15% en adelante (tope 10M).
INSERT INTO baremo (id_tipo_caso, descripcion, vigencia_desde, vigencia_hasta, activo)
SELECT id, 'Baremo de ejemplo — Laboral (ficticio, no oficial)', DATE '2026-01-01', NULL, TRUE
FROM tipo_casos WHERE nombre = 'Laboral'
ON CONFLICT (id_tipo_caso) DO NOTHING;

INSERT INTO baremo_tramo (id_baremo, desde, hasta, porcentaje, tope_maximo)
SELECT b.id, 0, 5000000, 25, 1000000
FROM baremo b WHERE b.id_tipo_caso = (SELECT id FROM tipo_casos WHERE nombre = 'Laboral')
ON CONFLICT (id_baremo, desde) DO NOTHING;

INSERT INTO baremo_tramo (id_baremo, desde, hasta, porcentaje, tope_maximo)
SELECT b.id, 5000000, 30000000, 20, 4000000
FROM baremo b WHERE b.id_tipo_caso = (SELECT id FROM tipo_casos WHERE nombre = 'Laboral')
ON CONFLICT (id_baremo, desde) DO NOTHING;

INSERT INTO baremo_tramo (id_baremo, desde, hasta, porcentaje, tope_maximo)
SELECT b.id, 30000000, NULL, 15, 10000000
FROM baremo b WHERE b.id_tipo_caso = (SELECT id FROM tipo_casos WHERE nombre = 'Laboral')
ON CONFLICT (id_baremo, desde) DO NOTHING;

-- Baremo Familia (ejemplo): 20% hasta 20M (tope 3M), 15% en adelante SIN tope
-- (muestra el caso tope_maximo NULL).
INSERT INTO baremo (id_tipo_caso, descripcion, vigencia_desde, vigencia_hasta, activo)
SELECT id, 'Baremo de ejemplo — Familia (ficticio, no oficial)', DATE '2026-01-01', NULL, TRUE
FROM tipo_casos WHERE nombre = 'Familia'
ON CONFLICT (id_tipo_caso) DO NOTHING;

INSERT INTO baremo_tramo (id_baremo, desde, hasta, porcentaje, tope_maximo)
SELECT b.id, 0, 20000000, 20, 3000000
FROM baremo b WHERE b.id_tipo_caso = (SELECT id FROM tipo_casos WHERE nombre = 'Familia')
ON CONFLICT (id_baremo, desde) DO NOTHING;

INSERT INTO baremo_tramo (id_baremo, desde, hasta, porcentaje, tope_maximo)
SELECT b.id, 20000000, NULL, 15, NULL
FROM baremo b WHERE b.id_tipo_caso = (SELECT id FROM tipo_casos WHERE nombre = 'Familia')
ON CONFLICT (id_baremo, desde) DO NOTHING;
