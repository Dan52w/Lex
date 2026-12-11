-- ============================================================================
-- V11 — Baremos de ejemplo que V7 no pudo sembrar.
--
-- V7 insertaba los baremos de ejemplo con INSERT ... SELECT sobre
-- tipo_casos ('Civil', 'Laboral', 'Familia'), pero ese catálogo no lo
-- crea ninguna migración: lo siembra datos_semilla.sql DESPUÉS de que
-- Flyway corre. En una base nueva (demo 11-dic-2026) los SELECT no
-- encontraban los tipos y los baremos nunca entraron (la página
-- Honorarios salía vacía). Esta migración repite la siembra de V7 tal
-- cual, idempotente (ON CONFLICT DO NOTHING): en bases donde el
-- catálogo ya existe inserta los tres baremos ficticios; donde ya
-- existan, no toca nada. La semilla también los incluye ahora para
-- instalaciones nuevas.
-- ============================================================================

-- ----------------------------------------------------------------------------
-- Siembra de ejemplo FICTICIA (no oficial), la misma de V7. Valores
-- inventados solo para demo y para probar el cálculo; no corresponden
-- a ninguna tarifa real.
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
