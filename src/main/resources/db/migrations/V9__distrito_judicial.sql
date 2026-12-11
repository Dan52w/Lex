-- ============================================================================
-- V9__distrito_judicial.sql
-- Fase 2B-1 — Asignación por distrito judicial + alerta en app.
--
-- Contenido:
--   1. Columna distrito_judicial en casos (el distrito del caso).
--   2. Columna distrito_judicial en abogados (el distrito de cobertura
--      del abogado: los casos de ese distrito se le pueden asignar).
--   3. Siembra del tipo de vínculo 'Co-Abogado' (el que crea la
--      asignación; V1 solo trae 'SIN VÍNCULO' y 'Principal', y el seed
--      datos_semilla.sql —fuera de Flyway— es el único otro sitio que lo
--      crea; sin esta siembra la asignación fallaría en una BD nueva).
--
-- DECISIÓN DE MODELO (8-dic-2026): distrito como VARCHAR(100) en ambas
-- tablas, NO como tabla catálogo con FK. Motivos: es la versión mínima
-- real que pide la oferta (asignar por distrito + alerta); el propio
-- encargo pone VARCHAR como ejemplo; un catálogo exigiría entidad +
-- repositorio + servicio + controlador + DTOs y una UI de administración
-- que ningún lote tiene prevista; y la comparación normalizada (sin
-- espacios extremos, sin distinción de mayúsculas/minúsculas, ver
-- Abogado_Repository.findActivosPorFirmaYDistrito) absorbe las
-- variantes de escritura habituales. Límite conocido: sin FK no hay
-- integridad referencial — dos grafías distintas del mismo distrito
-- ('Bogotá' vs 'Bogota', sin tilde) NO se consideran compatibles; la
-- forma canónica es el nombre del distrito judicial con su ortografía
-- habitual (p. ej. 'Santa Marta', 'Bogotá', 'Medellín'). Camino futuro:
-- si se crea el catálogo distritos_judiciales, estos valores son las
-- claves de la migración (normalizar y luego sustituir por FK).
--
-- Todo es IDEMPOTENTE (ADD COLUMN IF NOT EXISTS / CREATE INDEX IF NOT
-- EXISTS / ON CONFLICT DO NOTHING) para que la migración pueda
-- reintentarse sin error si falla a mitad, igual que V2, V5, V6, V7 y V8.
--
-- APLICACIÓN MANUAL: Flyway no migra en el PC de Daniel (no hay
-- flyway_schema_history pese a la configuración correcta), así que esta V9
-- se aplica a mano en pgAdmin, igual que V1–V8. NO editar V1–V8. La V10
-- es del portal de cliente (otro agente); no usar este número.
--
-- NOTA DE ALCANCE (8-dic-2026): WhatsApp Business y correo quedan FUERA
-- de este lote por decisión de alcance. La alerta de este lote es SOLO en
-- app (NotificacionService, tipo ASIGNACION_DISTRITO, reservado en V8).
-- Tras aplicar V9 todos los distritos quedan en NULL: ningún abogado es
-- candidato hasta que un admin fije su distrito (PUT /api/abogados/{id})
-- y ningún caso se puede asignar hasta que tenga distrito
-- (PUT /api/casos/{id}).
-- ============================================================================

ALTER TABLE casos ADD COLUMN IF NOT EXISTS distrito_judicial VARCHAR(100);
CREATE INDEX IF NOT EXISTS idx_casos_distrito_judicial
    ON casos(distrito_judicial);

ALTER TABLE abogados ADD COLUMN IF NOT EXISTS distrito_judicial VARCHAR(100);
CREATE INDEX IF NOT EXISTS idx_abogados_distrito_judicial
    ON abogados(distrito_judicial);

-- Tipo de vínculo que crea la asignación por distrito. 'Principal' no se
-- puede usar: el trigger V4 (un-solo-Principal) y la guarda A8 lo
-- prohíben cuando el caso ya tiene Principal (todos los casos lo tienen:
-- lo crea CasoService.guardar al radicar). 'SIN VÍNCULO' tampoco: la
-- guarda M29 prohíbe asignarlo. 'Co-Abogado' ya existe en el seed de demo;
-- esta siembra hace que V9 sea autocontenida en una BD sin seed.
INSERT INTO vinculos (nombre) VALUES ('Co-Abogado')
ON CONFLICT (nombre) DO NOTHING;
