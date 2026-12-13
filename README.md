# IusFolio — Backend

> Marca visible: **IusFolio** (antes LexCloud). El dominio, el paquete Java `com.example.lexcloud`, las propiedades `lexcloud.*`, el `iss`/`aud` JWT y los nombres de infraestructura se conservan a propósito.

Gestor de casos para firmas de abogados en Colombia: casos, clientes,
abogados y equipos, documentos con descarga mediada, agendas, baremo de
honorarios con exportación a Excel, notificaciones en app, asignación por
distrito judicial y portal del cliente. Proyecto de Daniel de Jesús Flórez
Martínez ([Dan52w](https://github.com/Dan52w)), construido con asistencia
de agentes bajo su dirección (ver el historial de Git por lote y autor).

- **Front:** Next.js en `Dan52w/Lex-Front`, desplegado en
  `https://lex-cloud.vercel.app`.
- **Repo:** `Dan52w/Lex` (este directorio es la raíz del backend).

> **⚠️ S1 — LEER ANTES DE DESPLEGAR:** el historial de Git contiene
> secretos reales (contraseña de la BD, secreto JWT y key de Supabase).
> **No desplegar sin ejecutar S1 o sin aceptación explícita del riesgo
> por Daniel.** Plan completo en `fusion-fase3-s1-inventario.md`
> (en `~/workspace/lexcloud-fdfb198/`, fuera del repo).

## Stack

| Capa | Tecnología |
|---|---|
| Lenguaje / runtime | Java 25 (toolchain Gradle), Spring Boot 4.0.4 |
| Build | Gradle (Kotlin DSL), `gradlew` / `gradlew.bat` |
| Web / seguridad | Spring WebMVC, Spring Security, JWT Bearer + `jti` + revocación (V6) |
| Persistencia | Spring Data JPA / Hibernate (`ddl-auto=validate`), Flyway V1–V10, PostgreSQL |
| Almacenamiento de documentos | Supabase Storage, descarga siempre mediada por el backend |
| Excel | Apache POI 5.5.1 (`poi-ooxml`) |
| Tests | JUnit 5, Testcontainers (PostgreSQL), suite A4 de seguridad (12 tests en `A4SecurityIT`; 13 en total con `A4TokenExpiracionIT`) |

Modelo de sesión canónico: **Bearer + `jti` + revocación**. El token vive
en `localStorage` del front (riesgo XSS conocido y documentado: la CSP vive en `src/proxy.ts` del front y mitiga, no cura; mitigaciones reales: revocación por `jti` y
expiración de 24 h). No hay cookies de sesión ni refresh.

## Arquitectura

```
src/main/java/com/example/lexcloud/
├── api/            # Controladores REST (uno por recurso)
├── service/        # Interfaces de servicio
├── service/impl/   # Implementación (reglas de negocio y guardas)
├── entidades/      # Entidades JPA
├── repositorios/   # Spring Data JPA (+ @Query)
├── security/       # JWT, filtros, ContextoSeguridad (guardas centrales)
├── dto/            # DTOs de request/response
├── exception/      # GlobalExceptionHandler (403/404/429...)
└── config/…        # Configuración varia
src/main/resources/db/
├── migrations/     # V1–V10 (Flyway; V7 baremo, V8 notificaciones,
│                   #   V9 distrito judicial, V10 portal cliente)
└── seed/           # datos_semilla.sql (solo demo, ver abajo)
```

La autorización tiene dos capas: `@PreAuthorize` en el controlador y las
guardas centrales de `ContextoSeguridad` en el servicio
(`verificarAccesoACaso`, `verificarMismaFirma`,
`exigirAdminOPrincipalAutorizado`, `exigirPersonalDeFirma`…). La guarda
central rechaza al rol `CLIENTE` de todos los recursos de personal de
firma con 403 (fix G1, Fase 2B); el portal del cliente usa sus propias
guardas por ficha (`verificarAccesoACasoComoCliente`, 404 neutro).

### Mapeo RBAC — oferta Workana

| Rol IusFolio | Equivalente en la oferta |
|---|---|
| `SUPER_ADMIN` | Gerencia Nacional (acceso global, sin firma) |
| `ADMINISTRADOR` | Administración provincial (admin de su firma) |
| `ABOGADO` | Abogado de la firma (Principal / Co-Abogado por vínculo) |
| `SECRETARIA` | Personal de apoyo (equipo de un abogado) |
| `CLIENTE` | Cliente de la firma (solo portal, por ficha y vínculo) |

La liquidación del baremo y la asignación por distrito son las piezas
que la oferta pedía y IusFolio ya tiene: `GET
/api/baremos/liquidacion/caso/{id}?cuantia=…`, exportación a Excel y
`POST /api/casos/{id}/asignar-por-distrito`. Quedaron fuera del alcance:
LexNET, SEPA, mapas interactivos y módulo de pagos (ver la nota de
retoma `fusion-p0-workana-2026-12-08.md`).

## Configuración

**Nunca commitear `application.properties` con valores reales.** La
plantilla repo-segura es `src/main/resources/application.properties.example`
(solo placeholders `${...}`); en producción todo llega por variables de
entorno. En local, copiarla como `application.properties` y rellenar, o
exportar las variables.

| Variable | Uso |
|---|---|
| `SPRING_DATASOURCE_URL` | JDBC de PostgreSQL (pooler Supabase: conservar `?pgbouncer=true&prepareThreshold=0`) |
| `SPRING_DATASOURCE_USERNAME` | Usuario de la BD |
| `SPRING_DATASOURCE_PASSWORD` | Contraseña de la BD |
| `JWT_SECRET` | Secreto HS256 de firma de tokens (mín. 32 bytes aleatorios) |
| `SUPABASE_STORAGE_URL` | URL base del bucket `documentos` |
| `SUPABASE_STORAGE_KEY` | Key de servicio de Supabase Storage |
| `PORT` | Puerto HTTP (Render lo inyecta; por defecto `8080`) |

El resto de la config vive en la plantilla: `ddl-auto=validate`, Flyway
activado (`locations=classpath:db/migrations`, `baseline-on-migrate=true`),
expiración JWT 24 h (`86400000` ms).

## Cómo correrlo

Requisitos: JDK 25 y PostgreSQL accesible (o el pooler de Supabase).

```bash
# Linux / contenedor
./gradlew build
./gradlew bootRun
# Windows (PC de Daniel)
.\gradlew.bat build
.\gradlew.bat bootRun
```

La app arranca en `http://localhost:8080` (o `$PORT`).

### ⚠️ Primer arranque con Flyway en la BD demo EXISTENTE

Desde la Fase 3 el starter Flyway es `implementation`: el `bootRun`
aplica las migraciones al arrancar. **Pero la BD demo no tiene
`flyway_schema_history`** (V1–V5 se aplicaron a mano en pgAdmin), así
que el primer arranque con Flyway exige orden:

1. **Primero** aplicar V6–V10 a mano en pgAdmin (como hasta ahora).
2. **Verificar la aplicación manual ANTES de baselinar** (paso
   obligatorio; ver abajo). Si algo falta, **no baselinar**: completar
   la migración a mano y volver a verificar.
3. **Después**, en el primer `bootRun`, pasar una sola vez
   `SPRING_FLYWAY_BASELINE_VERSION=10` para que Flyway marque V1–V10
   como ya aplicadas sin re-ejecutarlas. El baseline en 10 se usa para
   no re-ejecutar nada: **V2–V10 son idempotentes** — V3 usa 7
   funciones `CREATE OR REPLACE` y 8 `CREATE TRIGGER` precedidos cada
   uno de `DROP TRIGGER IF EXISTS`
   (`V3__triggers_y_reglas.sql:15,45,84,109,135,152,176` y
   `:35-36, :60-61, :65-66, :98-99, :124-125, :146-147, :163-164,
   :204-205`); V2/V4–V10 usan `IF NOT EXISTS` / `ON CONFLICT` — así
   que un primer arranque con baseline en V1 también re-ejecutaría
   V2–V10 sin fallo. (La primera versión de la nota de Fase 3
   afirmaba erróneamente que "V3 falla"; corregido 2026-12-10/11, ver
   `fusion-fase3-backend-vnuevo-fix.md`.)
4. En una base **nueva y vacía** no hace falta nada: Flyway ejecuta
   V1–V10 sola. La variable es inerte una vez existe la tabla de
   historial.

#### Verificación de la aplicación manual de V6–V10 (antes del baseline)

El baseline marca V1–V10 como aplicadas **sin ejecutarlas ni
comprobarlas**: si la aplicación manual quedó incompleta, la BD queda
marcada como migrada con objetos que faltan. Ejecutar en pgAdmin
contra la BD demo y comprobar que **todo** devuelve lo esperado:

```sql
-- Tablas de V6–V10: las 5 deben devolver un valor (no NULL).
SELECT to_regclass('public.tokens_revocados')          AS v6_tokens_revocados,
       to_regclass('public.baremo')                    AS v7_baremo,
       to_regclass('public.baremo_tramo')              AS v7_baremo_tramo,
       to_regclass('public.notificaciones')            AS v8_notificaciones,
       to_regclass('public.tokens_descarga_documento') AS v8_tokens_descarga;

-- Filas semilla de V7: 3 baremos y 8 tramos.
SELECT (SELECT count(*) FROM baremo)       AS baremos,
       (SELECT count(*) FROM baremo_tramo) AS tramos;

-- Columnas de V9 (distrito_judicial en casos y abogados): 2 filas.
SELECT table_name, column_name FROM information_schema.columns
WHERE column_name = 'distrito_judicial'
  AND table_name IN ('casos', 'abogados');

-- Columna de V10 (clientes.id_persona): 1 fila.
SELECT table_name, column_name FROM information_schema.columns
WHERE table_name = 'clientes' AND column_name = 'id_persona';

-- Rol CLIENTE de V10: 1 fila, es_admin = false.
SELECT nombre, es_admin FROM roles WHERE nombre = 'CLIENTE';
```

Si algo falta o un conteo no cuadra: **no baselinar**. Re-ejecutar en
pgAdmin el archivo V que corresponda (V6–V10 son idempotentes:
re-ejecutarlos no falla) y repetir las consultas hasta que todo esté
en verde. Solo entonces pasar `SPRING_FLYWAY_BASELINE_VERSION=10`.

## Demo y semilla

`src/main/resources/db/seed/datos_semilla.sql` siembra 2 firmas demo
(Norte / Sur), 11 personas con login, 10 casos y vínculos. **Datos
ficticios; borrar antes de cualquier uso con datos reales.**

Contraseña de **todas** las cuentas demo: `Semilla123*`

| Correo | Persona | Rol | Firma |
|---|---|---|---|
| `superadmin@lexdemo.local` | Sofía Mendoza Ruiz | Súper admin (global) | — |
| `admin.norte@lexdemo.local` | Carlos Rojas Medina | Admin (no abogado) | Norte |
| `admin.sur@lexdemo.local` | Diana Páez Cárdenas | Admin (no abogado) | Sur |
| `felipe.navarro@lexdemo.local` | Felipe Navarro Ortiz | Abogado-admin | Norte |
| `valentina.castro@lexdemo.local` | Valentina Castro Gil | Abogada | Norte |
| `mateo.silva@lexdemo.local` | Mateo Silva Torres | Abogado | Norte |
| `camilo.duarte@lexdemo.local` | Camilo Duarte Peña | Abogado-admin | Sur |
| `isabella.ramos@lexdemo.local` | Isabella Ramos Soto | Abogada | Sur |
| `sebastian.vega@lexdemo.local` | Sebastián Vega Luna | Abogado | Sur |
| `laura.gomez@lexdemo.local` | Laura Gómez Niño | Secretaria | Norte |
| `natalia.ortiz@lexdemo.local` | Natalia Ortiz Rey | Secretaria | Sur |

Login: `POST /api/auth/login` con `{"correo": "...", "password":
"Semilla123*"}` → responde el Bearer (con `jti`) para el header
`Authorization: Bearer <token>`. No hay cuenta `CLIENTE` en la semilla:
el login cliente de prueba se crea por UI (persona `CLIENTE` +
`UPDATE clientes SET id_persona=…` + registro de login).

Detalle completo de la semilla (conteos, casos, vínculos): ver
`datos-semilla-2026-11-12.md` en las notas del proyecto.

## Endpoints de salud

- `GET /health` → `200 {"status":"UP"}` si la BD responde, `503
  {"status":"DOWN"}` si no. Público (sin Bearer): lo usan Render
  (`healthCheckPath`) y el keep-alive. Nunca expone detalles del error.

## Despliegue en Render (plan free)

Archivos: `Dockerfile` (Gradle + Temurin 25, `-Xmx300m`) y `render.yaml`
(Blueprint en la raíz del backend).

1. Subir el backend a GitHub (orden de Daniel; ver S1 arriba).
2. En Render: **New → Blueprint**, elegir el repo y rellenar **una vez**
   en el dashboard las variables marcadas `sync: false`:
   `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`,
   `SPRING_DATASOURCE_PASSWORD`, `SUPABASE_STORAGE_URL`,
   `SUPABASE_STORAGE_KEY`. `JWT_SECRET` lo genera Render solo
   (`generateValue: true`).
3. La BD **no** está en el Blueprint: sigue viviendo en Supabase (la
   URL llega por variable). Si se migra a un Postgres de Render, hay que
   añadir el bloque `databases:` al Blueprint.
4. `PORT` lo inyecta Render solo; no se declara.

### Keep-alive y límites del plan free

- **Keep-alive:** monitor tipo UptimeRobot contra `/health` **cada 5
  minutos** (el plan gratuito de UptimeRobot no permite menos; "cada 4
  min" no existe en gratis). Render gratis **duerme el servicio a los
  15 min sin tráfico**; cold start de **30–60 s** en la primera petición
  tras despertar.
- **Límite de horas:** 750 h/mes gratis por cuenta. Un servicio 24/7
  consume ~720 h, así que cabe justo **un** servicio; Daniel desplegará
  con otra cuenta para no pasarse (decisión documentada en la nota de
  retoma).
- El `Dockerfile` excluye `application.properties` del build
  (`.dockerignore`) y usa la plantilla: la imagen **no contiene
  secretos**.

## Qué debe verificar Daniel en su PC

Windows, `C:\Users\cuent\Documents\my_proyects\Lex\LexCloud`:

1. `.\gradlew.bat build` + `.\gradlew.bat bootRun` (el rearmado nunca se
   ha compilado ni arrancado; aquí solo se verificó sintaxis estática).
2. Aplicar a mano en pgAdmin: **V6** (revocación JWT), **V7** (baremo),
   **V8** (notificaciones + tokens), **V9** (distrito), **V10** (portal
   cliente). Verificar con las consultas del apartado "Primer arranque
   con Flyway" (las 5 tablas existen, 3 baremos / 8 tramos, 2 columnas
   `distrito_judicial`, `clientes.id_persona` y rol `CLIENTE` con
   `es_admin = false`); si algo falta, **no baselinar**: completar a
   mano y volver a verificar. Luego el primer arranque con Flyway
   según el apartado de arriba (`SPRING_FLYWAY_BASELINE_VERSION=10`
   una vez).
3. Ejecutar: las 13 A4 (12 en `A4SecurityIT` + 1 en
   `A4TokenExpiracionIT`) con `.\gradlew.bat test --tests
   "com.example.lexcloud.security.A4*"` (con Docker Desktop o BD local
   `lexcloud_test`) y `CalculadoraLiquidacionTest` (11 tests puros).
4. Probar en vivo: login/logout con revocación; flujos por rol de la
   semilla; subida → `DOCUMENTO_SUBIDO` en la bandeja del otro
   vinculado; cambio de estado → notificación; exportación → fila
   `EXPORTACION_EXCEL`; liquidación → fila `LIQUIDACION_CONSULTADA`;
   enlace firmado (descarga sin Bearer, segundo uso 404, expirado a
   los 10 min, sin `token` 404); asignación por distrito con y sin
   disponibilidad; portal como cliente (2 casos de prueba) y matriz
   negativa G1 (CLIENTE → 403 en `/api/casos/{id}`,
   `/api/documentos/caso/{id}`, `/api/documentos/descargar/{id}`,
   `POST /api/casos`; y 403 —no `200 []`— en
   `/api/agendas/caso/{id}` y `/rango` tras el fix H2).
5. Migrar su cuenta a `SUPER_ADMIN` por SQL antes de registrar nada.
6. Verificar el bucket Supabase (¿proyecto vivo? ¿bucket existe y es
   público/privado? ¿key `anon` o `service_role`? ¿se reutiliza en otro
   proyecto?) + prueba de humo subir/descargar.
7. Crear un login cliente de prueba por UI y revisar/limpiar vínculos
   stale si algún CLIENTE se hizo Principal por el hueco G1 antes del
   cierre.
8. Respaldar su `application.properties` local antes de cualquier
   cambio (nunca se sube; S1 lo reemplaza por la plantilla al pushear).

## Decisiones pendientes de Daniel

- Baremo global editable por admin de firma vs solo `SUPER_ADMIN`
  (cambio de una línea en el `@PreAuthorize`); baremos legibles por
  `CLIENTE` hoy (H3, sin decidir).
- `CLIENTE` sin ficha: 404 (actual) vs `[]`.
- Render free vs Starter (~$7/mes, sin cold start).
- Cómo expone las credenciales demo al reclutador; dónde vive la BD de
  demo (Supabase actual o Postgres de Render); si la contraseña demo se
  cambia antes de exponer el seed y si la demo `SUPER_ADMIN` se mantiene.
