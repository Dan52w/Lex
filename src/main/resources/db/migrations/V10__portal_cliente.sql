-- ============================================================================
-- V10__portal_cliente.sql
-- Fase 2B-2 — Portal de cliente de solo lectura.
--
-- Contenido:
--   1. Seed del rol CLIENTE (es_admin = FALSE).
--   2. Columna clientes.id_persona (nullable, UNIQUE, FK a personas):
--      el vínculo entre la ficha de cliente y la persona que inicia
--      sesión como ese cliente. Una ficha tiene, como mucho, una persona
--      (UNIQUE); una persona puede no ser cliente de nadie (nullable).
--
-- Todo es IDEMPOTENTE (ON CONFLICT / IF NOT EXISTS / bloque DO con
-- comprobación de pg_constraint) para que la migración pueda reintentarse
-- sin error si falla a mitad, igual que V2, V5 y V6.
--
-- APLICACIÓN MANUAL: Flyway no migra en el PC de Daniel (no hay
-- flyway_schema_history pese a la configuración correcta), así que esta V10
-- se aplica a mano en pgAdmin, igual que V1–V8. NO editar V1–V8.
--
-- CÓMO SE CREA UN LOGIN DE CLIENTE (no hay siembra de personas aquí: las
-- personas y sus logins se crean por la UI de administración, nunca por
-- migración):
--   1. El admin de la firma crea la persona con rol CLIENTE y con
--      id_firma = la firma del cliente (PersonaServiceImpl ya lo permite:
--      CLIENTE no es rol admin, así que no exige súper admin; y
--      AuthServiceImpl.registrar ya permite al admin de firma registrar
--      login para una persona no-admin de su propia firma).
--   2. Vincular la ficha al login:
--      UPDATE clientes SET id_persona = <id de la persona CLIENTE>
--      WHERE id = <id del cliente>;
--   3. Registrar el login por la UI (POST /api/auth/register como admin)
--      o, si la persona ya tiene login, nada más.
-- Sin el paso 2 el portal responde 404 neutro a todo (fail-closed): un
-- CLIENTE sin ficha vinculada no ve ningún caso, ni siquiera los de su
-- propia firma.
--
-- DECISIÓN DE MODELO (ver fusion-fase2-portal-cliente.md): rol CLIENTE
-- nuevo + esta columna, en vez de reutilizar ABOGADO/SECRETARIA (les
-- daría acceso de personal de firma) o de crear una tabla de logins
-- paralela (duplicaría AuthService, JWT y rate limit). El vínculo vive
-- en vinculo_casos (cliente ↔ caso, estado AUTORIZADO): el portal solo
-- muestra casos con vínculo AUTORIZADO y activo de ESA ficha.
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 1. Seed del rol CLIENTE (solo lectura de sus propios casos y documentos).
--    Re-ejecutable: si el rol ya existe, solo se asegura el flag en FALSE
--    (un CLIENTE nunca es admin: esAdmin() se decide por este flag).
-- ----------------------------------------------------------------------------
INSERT INTO roles (nombre, es_admin) VALUES ('CLIENTE', FALSE)
ON CONFLICT (nombre) DO UPDATE SET es_admin = FALSE;

-- ----------------------------------------------------------------------------
-- 2. Columna clientes.id_persona (nullable, UNIQUE, FK a personas).
--    La columna se crea sin FK/UNIQUE inline a propósito: si una aplicación
--    parcial anterior ya la hubiera creado, ADD COLUMN IF NOT EXISTS la
--    omitiría y las restricciones quedarían sin crear. Los bloques DO
--    añaden cada restricción solo si no existe, así que cubren tanto el
--    camino normal como el parcial (mismo patrón que V5 §2).
--    ON DELETE SET NULL: si la persona se borra físicamente, la ficha
--    queda sin login (el portal deja de responder) en vez de borrarse.
-- ----------------------------------------------------------------------------
ALTER TABLE clientes ADD COLUMN IF NOT EXISTS id_persona INTEGER;

DO $do$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'clientes_id_persona_fkey'
    ) THEN
        ALTER TABLE clientes
            ADD CONSTRAINT clientes_id_persona_fkey
            FOREIGN KEY (id_persona) REFERENCES personas(id) ON DELETE SET NULL;
    END IF;
END;
$do$;

DO $do$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'clientes_id_persona_key'
    ) THEN
        ALTER TABLE clientes
            ADD CONSTRAINT clientes_id_persona_key UNIQUE (id_persona);
    END IF;
END;
$do$;

CREATE INDEX IF NOT EXISTS idx_clientes_id_persona ON clientes(id_persona);
