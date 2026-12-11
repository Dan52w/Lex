-- ============================================================================
-- V13__plantillas_documento.sql
-- Generación de documentos con plantillas (11-dic-2026): la firma tiene
-- plantillas de texto con variables {{...}} y desde un caso se genera el
-- documento Word relleno con los datos del caso, el cliente y la firma.
--
-- Contenido:
--   1. Tabla plantillas_documento. id_firma NULL = plantilla GLOBAL
--      (visible para todas las firmas; solo el súper admin la crea o
--      edita). Con id_firma = plantilla de esa firma (la gestiona su
--      administrador; las demás firmas no la ven).
--   2. Unicidad de nombre por alcance: dos índices únicos parciales
--      (global por nombre; por firma+nombre), para que la siembra de
--      abajo sea idempotente con ON CONFLICT ... WHERE.
--   3. Catálogo tipo_documentos mínimo (el mismo de la semilla): el
--      documento generado necesita un tipo; sin esto, una base sin
--      semilla no podría generar. Idempotente.
--   4. Cuatro plantillas globales de ejemplo, ficticias y genéricas,
--      listas para las firmas de prueba de la demo y como punto de
--      partida editable (copiar a la firma y ajustar) en producción.
--
-- Todo es IDEMPOTENTE (IF NOT EXISTS / ON CONFLICT DO NOTHING), igual
-- que V8/V12, para reintentar sin error si falla a mitad.
-- ============================================================================

CREATE TABLE IF NOT EXISTS plantillas_documento (
    id SERIAL PRIMARY KEY,
    nombre VARCHAR(150) NOT NULL,
    descripcion VARCHAR(500),
    -- Texto de la plantilla con variables {{cliente.nombre}} etc.
    -- (catálogo en RenderizadorPlantilla). TEXT: sin límite práctico.
    contenido TEXT NOT NULL,
    -- NULL = global. CASCADE: si una firma se borra físicamente, sus
    -- plantillas no tienen sentido (el borrado habitual de firmas no
    -- existe; es solo la red de seguridad referencial).
    id_firma INTEGER REFERENCES firmas(id) ON DELETE CASCADE,
    -- Desactivación lógica: una plantilla inactiva no se ofrece para
    -- generar, pero se conserva para reactivarla o auditar su uso.
    activo BOOLEAN NOT NULL DEFAULT TRUE,
    creada_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actualizada_en TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
-- Nombre único entre las globales y único dentro de cada firma (la
-- misma plantilla «Poder especial» puede existir global y en una firma
-- con su propio texto, pero no dos veces en el mismo alcance).
CREATE UNIQUE INDEX IF NOT EXISTS uq_plantillas_global_nombre
    ON plantillas_documento (nombre) WHERE id_firma IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uq_plantillas_firma_nombre
    ON plantillas_documento (id_firma, nombre) WHERE id_firma IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_plantillas_documento_firma
    ON plantillas_documento (id_firma);

-- Catálogo mínimo de tipos de documento (mismo de datos_semilla.sql).
INSERT INTO tipo_documentos (nombre) VALUES
    ('Demanda'), ('Contrato'), ('Poder'), ('Prueba'), ('Otro')
ON CONFLICT (nombre) DO NOTHING;

-- ----------------------------------------------------------------------------
-- Plantillas globales de ejemplo (ficticias, texto jurídico colombiano
-- genérico). Las variables sin dato quedan como «[sin dato: ...]» en el
-- documento generado para completarlas a mano en Word.
-- ----------------------------------------------------------------------------

INSERT INTO plantillas_documento (nombre, descripcion, contenido, id_firma)
VALUES (
    'Poder especial',
    'Poder especial para actuar en el proceso del caso. Plantilla de ejemplo: revísala y ajústala antes de usarla.',
    $plantilla$Señor
JUEZ DE LA REPÚBLICA
{{caso.distrito}}
E. S. D.

Referencia: {{caso.titulo}}
Radicado: {{caso.radicadoJudicial}}

{{cliente.nombre}}, mayor de edad, identificado(a) con cédula de ciudadanía No. {{cliente.cedula}}, domiciliado(a) en {{cliente.ciudad}}, manifiesto que confiero PODER ESPECIAL, amplio y suficiente a {{abogado.nombre}}, abogado(a) en ejercicio, identificado(a) con cédula de ciudadanía No. {{abogado.cedula}} y tarjeta profesional No. {{abogado.tarjetaProfesional}}, para que en mi nombre y representación actúe dentro del proceso de la referencia ({{caso.tipo}} — {{caso.subtipo}}), radicado interno {{caso.radicadoInterno}}.

Mi apoderado(a) queda facultado(a) para presentar memoriales, asistir a audiencias, solicitar y aportar pruebas, interponer recursos, conciliar, transigir, recibir y, en general, realizar todas las actuaciones necesarias para la defensa de mis intereses, sin que pueda decirse que carece de facultades para actuar.

El presente poder se otorga el {{fecha.hoy}}.

Atentamente,

______________________________
{{cliente.nombre}}
C. C. No. {{cliente.cedula}}
Teléfono: {{cliente.telefono}}
Correo: {{cliente.correo}}

Acepto,

______________________________
{{abogado.nombre}}
C. C. No. {{abogado.cedula}}
T. P. No. {{abogado.tarjetaProfesional}}
{{firma.nombre}} — NIT {{firma.nit}}$plantilla$,
    NULL
)
ON CONFLICT (nombre) WHERE id_firma IS NULL DO NOTHING;

INSERT INTO plantillas_documento (nombre, descripcion, contenido, id_firma)
VALUES (
    'Contrato de prestación de servicios profesionales',
    'Contrato de honorarios entre la firma y el cliente para el caso. Plantilla de ejemplo: revísala y ajústala antes de usarla.',
    $plantilla$CONTRATO DE PRESTACIÓN DE SERVICIOS PROFESIONALES

Entre los suscritos, de una parte {{firma.nombre}}, identificada con NIT {{firma.nit}}, en adelante LA FIRMA, representada para este acto por {{abogado.nombre}}, identificado(a) con cédula de ciudadanía No. {{abogado.cedula}} y tarjeta profesional No. {{abogado.tarjetaProfesional}}; y de la otra parte {{cliente.nombre}}, identificado(a) con cédula de ciudadanía No. {{cliente.cedula}}, domiciliado(a) en {{cliente.direccion}}, {{cliente.ciudad}}, en adelante EL CLIENTE, hemos celebrado el presente contrato de prestación de servicios profesionales, que se rige por las siguientes cláusulas:

PRIMERA. OBJETO. LA FIRMA prestará sus servicios profesionales de asesoría y representación jurídica a EL CLIENTE dentro del asunto «{{caso.titulo}}» ({{caso.tipo}} — {{caso.subtipo}}), radicado interno {{caso.radicadoInterno}} y radicado judicial {{caso.radicadoJudicial}}, en el distrito judicial de {{caso.distrito}}.

SEGUNDA. OBLIGACIONES DE LA FIRMA. LA FIRMA se obliga a actuar con diligencia y lealtad, a mantener informado a EL CLIENTE sobre el estado del asunto y a guardar reserva profesional sobre la información recibida.

TERCERA. OBLIGACIONES DEL CLIENTE. EL CLIENTE se obliga a entregar oportunamente la información y los documentos que el asunto requiera, a decir la verdad sobre los hechos y a pagar los honorarios pactados en las fechas acordadas.

CUARTA. HONORARIOS. Los honorarios se liquidarán conforme al baremo vigente de LA FIRMA para este tipo de asunto, sobre la cuantía que corresponda. El valor, la forma y las fechas de pago se consignan en la cuenta de cobro que LA FIRMA expida. [Completar: valor y forma de pago acordados.]

QUINTA. GASTOS. Los gastos del proceso (notificaciones, copias, peritajes y demás expensas) corren por cuenta de EL CLIENTE, previa autorización de su valor cuando superen lo ordinario.

SEXTA. TERMINACIÓN. Cualquiera de las partes podrá dar por terminado este contrato avisando por escrito a la otra; en tal caso se liquidarán los honorarios causados hasta la fecha de terminación.

En constancia, se firma el {{fecha.hoy}}.

LA FIRMA,

______________________________
{{abogado.nombre}}
C. C. No. {{abogado.cedula}}
T. P. No. {{abogado.tarjetaProfesional}}
{{firma.nombre}} — NIT {{firma.nit}}

EL CLIENTE,

______________________________
{{cliente.nombre}}
C. C. No. {{cliente.cedula}}
Teléfono: {{cliente.telefono}}
Correo: {{cliente.correo}}$plantilla$,
    NULL
)
ON CONFLICT (nombre) WHERE id_firma IS NULL DO NOTHING;

INSERT INTO plantillas_documento (nombre, descripcion, contenido, id_firma)
VALUES (
    'Derecho de petición',
    'Derecho de petición genérico (art. 23 C. P. y Ley 1755 de 2015). Plantilla de ejemplo: revísala y ajústala antes de usarla.',
    $plantilla${{cliente.ciudad}}, {{fecha.hoy}}

Señores
[Entidad o persona a quien se dirige la petición]
E. S. D.

Asunto: Derecho de petición — {{caso.titulo}}
Radicado interno: {{caso.radicadoInterno}}

Yo, {{cliente.nombre}}, mayor de edad, identificado(a) con cédula de ciudadanía No. {{cliente.cedula}}, domiciliado(a) en {{cliente.direccion}}, {{cliente.ciudad}}, actuando en nombre propio y en ejercicio del derecho fundamental de petición consagrado en el artículo 23 de la Constitución Política y regulado por la Ley 1755 de 2015, respetuosamente me permito formular la siguiente petición:

HECHOS

[Describir los hechos en orden cronológico, con fechas y soportes. Asunto relacionado: {{caso.descripcion}}]

PETICIÓN

Solicito respetuosamente que se [indicar con claridad lo que se pide: información, documentos, una actuación o una respuesta de fondo], dentro del término legal de quince (15) días hábiles siguientes a la recepción de esta petición, conforme a la Ley 1755 de 2015.

FUNDAMENTOS

Artículo 23 de la Constitución Política; Ley 1755 de 2015; y demás normas concordantes.

NOTIFICACIONES

Recibiré respuesta en {{cliente.direccion}}, {{cliente.ciudad}}, en el teléfono {{cliente.telefono}} o en el correo electrónico {{cliente.correo}}. También puede notificarse a mi apoderado(a), {{abogado.nombre}}, de {{firma.nombre}} (NIT {{firma.nit}}).

Atentamente,

______________________________
{{cliente.nombre}}
C. C. No. {{cliente.cedula}}$plantilla$,
    NULL
)
ON CONFLICT (nombre) WHERE id_firma IS NULL DO NOTHING;

INSERT INTO plantillas_documento (nombre, descripcion, contenido, id_firma)
VALUES (
    'Cuenta de cobro de honorarios',
    'Cuenta de cobro de honorarios al cliente por el caso. Plantilla de ejemplo: revísala y ajústala antes de usarla.',
    $plantilla$CUENTA DE COBRO DE HONORARIOS

{{firma.nombre}}
NIT {{firma.nit}}

Fecha: {{fecha.hoy}}
Cuenta de cobro No. [consecutivo]

Debe a: {{firma.nombre}}, NIT {{firma.nit}}
Por concepto de honorarios profesionales dentro del asunto «{{caso.titulo}}» ({{caso.tipo}} — {{caso.subtipo}}), radicado interno {{caso.radicadoInterno}}, radicado judicial {{caso.radicadoJudicial}}.

Cliente: {{cliente.nombre}}
Identificación: {{cliente.cedula}}
Dirección: {{cliente.direccion}}, {{cliente.ciudad}}
Teléfono: {{cliente.telefono}}
Correo: {{cliente.correo}}

Valor a pagar: $[valor en números] ([valor en letras] pesos m/cte.)
[Detalle de la liquidación según el baremo de la firma, si aplica.]

Forma de pago: [transferencia a la cuenta No. ____ del banco ____ / efectivo en la oficina de la firma].
Fecha límite de pago: [fecha acordada].

Abogado responsable: {{abogado.nombre}}, C. C. No. {{abogado.cedula}}, T. P. No. {{abogado.tarjetaProfesional}}.

______________________________
{{abogado.nombre}}
{{firma.nombre}} — NIT {{firma.nit}}$plantilla$,
    NULL
)
ON CONFLICT (nombre) WHERE id_firma IS NULL DO NOTHING;
