package com.example.lexcloud.service;

import com.example.lexcloud.entidades.AuditoriaSeguridad;
import com.example.lexcloud.repositorios.AuditoriaSeguridad_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Escritura en {@code auditoria_seguridad} (V5).
 *
 * <p>Acciones auditadas: crear firma, actualizar firma, crear admin y
 * cambiar un rol a admin. El actor es el usuario autenticado; si no hay
 * sesión (no debería pasar en estas operaciones, todas exigen admin), el
 * registro queda con {@code id_persona} NULL en vez de romper la operación.</p>
 *
 * <p>Fusión Fase 1A (A3): se añaden login exitoso/fallido, logout, cambios
 * de estado de casos (incluidas desactivación y reactivación) y descargas
 * de documentos.</p>
 *
 * <p>Fusión Fase 2A-2: se añade la creación de enlaces firmados de
 * descarga (fail-closed, misma transacción que la creación del enlace).
 * La descarga por enlace firmado audita la misma acción que la descarga
 * con Bearer ({@code DOCUMENTO_DESCARGADO}), con actor explícito
 * ({@link #registrarConActor}) porque el canje no corre con sesión.</p>
 *
 * <p><b>Fail-closed:</b> si la inserción de auditoría falla, la excepción
 * se propaga y la operación principal se revierte con ella (misma
 * transacción): una creación de firma o de admin sin constancia en
 * auditoría no debe quedar a medias. El único dato que se recorta es el
 * detalle (límite de 500 de la columna); nunca se traga el error.</p>
 *
 * <p><b>Decisión documentada (Fase 1A): ¿el fallo de auditoría bloquea la
 * operación?</b> Depende del punto de llamada, y cada uno lo documenta en
 * su sitio:</p>
 * <ul>
 *   <li>Fail-closed (el fallo de auditoría bloquea y revierte): crear /
 *       actualizar firma, crear admin, cambio de rol a admin, cambios de
 *       estado de casos, descargas de documentos y creación de enlaces de
 *       descarga de documentos (Fase 2A-2). Sin constancia no hay
 *       operación: es el patrón existente y se mantiene.</li>
 *   <li>Fail-closed también (Fase 2B-1): la asignación por distrito y el
 *       intento sin disponibilidad. La notificación en app que sigue a
 *       ambas es best-effort y va después (ver CasoServiceImpl).</li>
 *   <li>Fail-closed también: el vínculo de una ficha de cliente con la
 *       persona CLIENTE de su portal
 *       ({@code CLIENTE_PORTAL_VINCULADO}): concede acceso de lectura a
 *       los casos de la ficha, así que sin constancia no hay vínculo.</li>
 *   <li>Best-effort (el fallo de auditoría se registra en log y la
 *       operación sigue): login FALLIDO y logout. En el login fallido no
 *       hay operación que revertir y propagar convertiría el 401 en un
 *       500 (cambiaría el contrato de autenticación y filtraría la salud
 *       de la auditoría a no autenticados). En el logout la revocación ya
 *       ocurrió: un 500 mentiría sobre una sesión que ya está cerrada.</li>
 *   <li>El login EXITOSO es fail-closed: sin constancia no se entrega el
 *       token. Consecuencia conocida: si la tabla de auditoría cae, nadie
 *       puede iniciar sesión hasta que se recupere.</li>
 * </ul>
 *
 * <p><b>Excepción (Fase 2A-FIX, 8-dic-2026, huecos G-B y G-C):</b> los
 * llamadores que corren en una transacción de solo lectura usan
 * {@link #registrarAislado} en vez de {@link #registrar}: sin una
 * transacción de escritura propia, el {@code save()} se une a la
 * transacción de solo lectura, Hibernate pone el flush en MANUAL y la
 * fila nunca se escribe (sin error: se pierde en silencio). Ver el
 * javadoc de {@link #registrarAislado} para por qué NO se aplica
 * {@code REQUIRES_NEW} a {@link #registrar} en general.</p>
 */
@Service
public class AuditoriaSeguridadService {

    private static final Logger log = LoggerFactory.getLogger(AuditoriaSeguridadService.class);

    /** Acción: creación de una firma (solo súper admin). */
    public static final String ACCION_CREAR_FIRMA = "CREAR_FIRMA";
    /** Acción: actualización de una firma (solo súper admin). */
    public static final String ACCION_ACTUALIZAR_FIRMA = "ACTUALIZAR_FIRMA";
    /** Acción: creación de una persona con rol admin (solo súper admin). */
    public static final String ACCION_CREAR_ADMIN = "CREAR_ADMIN";
    /** Acción: cambio del rol de una persona a un rol admin (solo súper admin). */
    public static final String ACCION_CAMBIO_ROL_A_ADMIN = "CAMBIO_ROL_A_ADMIN";
    /** Acción: inicio de sesión exitoso (fusión Fase 1A, A3). */
    public static final String ACCION_LOGIN_EXITOSO = "LOGIN_EXITOSO";
    /** Acción: intento fallido de inicio de sesión (fusión Fase 1A, A3). Sin contraseña nunca. */
    public static final String ACCION_LOGIN_FALLIDO = "LOGIN_FALLIDO";
    /** Acción: cierre de sesión con revocación del token (fusión Fase 1A, A3). */
    public static final String ACCION_LOGOUT = "LOGOUT";
    /** Acción: cambio de estado de un caso (fusión Fase 1A, A3). */
    public static final String ACCION_CAMBIO_ESTADO_CASO = "CAMBIO_ESTADO_CASO";
    /** Acción: desactivación de un caso (fusión Fase 1A, A3). */
    public static final String ACCION_CASO_DESACTIVADO = "CASO_DESACTIVADO";
    /** Acción: reactivación de un caso (fusión Fase 1A, A3). */
    public static final String ACCION_CASO_REACTIVADO = "CASO_REACTIVADO";
    /** Acción: descarga de un documento (fusión Fase 1A, A3). */
    public static final String ACCION_DOCUMENTO_DESCARGADO = "DOCUMENTO_DESCARGADO";
    /**
     * Acción: creación de un enlace firmado de descarga de documento
     * (fusión Fase 2A-2). El detalle nunca lleva el token.
     */
    public static final String ACCION_ENLACE_DESCARGA_CREADO = "ENLACE_DESCARGA_CREADO";
    /** Acción: creación de un baremo (Fase 2A-1). */
    public static final String ACCION_BAREMO_CREADO = "BAREMO_CREADO";
    /** Acción: actualización de un baremo (Fase 2A-1). */
    public static final String ACCION_BAREMO_ACTUALIZADO = "BAREMO_ACTUALIZADO";
    /** Acción: eliminación de un baremo (Fase 2A-1; borra sus tramos en cascada). */
    public static final String ACCION_BAREMO_ELIMINADO = "BAREMO_ELIMINADO";
    /** Acción: creación de un tramo de baremo (Fase 2A-1). */
    public static final String ACCION_TRAMO_CREADO = "TRAMO_CREADO";
    /** Acción: actualización de un tramo de baremo (Fase 2A-1). */
    public static final String ACCION_TRAMO_ACTUALIZADO = "TRAMO_ACTUALIZADO";
    /** Acción: eliminación de un tramo de baremo (Fase 2A-1). */
    public static final String ACCION_TRAMO_ELIMINADO = "TRAMO_ELIMINADO";
    /** Acción: consulta/cálculo de una liquidación (Fase 2A-1, best-effort: es lectura). */
    public static final String ACCION_LIQUIDACION_CONSULTADA = "LIQUIDACION_CONSULTADA";
    /** Acción: exportación a Excel de casos o liquidaciones (Fase 2A-1, fail-closed). */
    public static final String ACCION_EXPORTACION_EXCEL = "EXPORTACION_EXCEL";
    /**
     * Acción: asignación de un caso a un abogado por distrito judicial
     * (Fase 2B-1, fail-closed: misma transacción que la creación o
     * autorización del vínculo; sin constancia no hay asignación).
     */
    public static final String ACCION_ASIGNACION_DISTRITO = "ASIGNACION_DISTRITO";
    /**
     * Acción: intento de asignación por distrito sin abogado disponible
     * (Fase 2B-1, fail-closed: misma transacción que el intento; la
     * alerta en app a los administradores es best-effort y va después).
     */
    public static final String ACCION_ASIGNACION_DISTRITO_SIN_DISPONIBILIDAD =
            "ASIGNACION_DISTRITO_SIN_DISPONIBILIDAD";
    /**
     * Acción: el usuario actualizó su propio perfil (nombre, apellido,
     * teléfono; PUT /api/auth/me/perfil, fail-closed). El detalle lleva
     * solo los nombres de los campos que cambiaron, nunca sus valores.
     */
    public static final String ACCION_PERFIL_ACTUALIZADO = "PERFIL_ACTUALIZADO";
    /** Acción: creación de una plantilla de documento (V13, fail-closed). */
    public static final String ACCION_PLANTILLA_CREADA = "PLANTILLA_CREADA";
    /** Acción: actualización de una plantilla de documento (V13, fail-closed). */
    public static final String ACCION_PLANTILLA_ACTUALIZADA = "PLANTILLA_ACTUALIZADA";
    /** Acción: desactivación de una plantilla de documento (V13, fail-closed). */
    public static final String ACCION_PLANTILLA_DESACTIVADA = "PLANTILLA_DESACTIVADA";
    /**
     * Acción: documento generado desde una plantilla en un caso (V13,
     * fail-closed: misma transacción que el registro del documento; el
     * archivo en storage se compensa borrándolo si algo revierte).
     */
    public static final String ACCION_DOCUMENTO_GENERADO = "DOCUMENTO_GENERADO";
    /**
     * Acción: documento temporal generado desde una plantilla a partir
     * de un cliente sin caso (V15, fail-closed: misma transacción que
     * el registro temporal y el historial del cliente; el detalle
     * nunca lleva el token de descarga).
     */
    public static final String ACCION_DOCUMENTO_CLIENTE_GENERADO =
            "DOCUMENTO_CLIENTE_GENERADO";
    /**
     * Acción: descarga de un documento temporal de cliente por su
     * enlace de 7 días (V15, fail-closed: si la auditoría falla, el
     * archivo no se entrega; el enlace es reutilizable, así que se
     * puede reintentar). El actor es quien generó el documento, como
     * en la descarga por enlace firmado de documentos de caso.
     */
    public static final String ACCION_DOCUMENTO_CLIENTE_DESCARGADO =
            "DOCUMENTO_CLIENTE_DESCARGADO";

    /** Flujos por rama (V16): se asignó el flujo de su rama a un caso. */
    public static final String ACCION_FLUJO_ASIGNADO = "FLUJO_ASIGNADO";

    /** Flujos por rama (V16): el caso avanzó/retrocedió de etapa. */
    public static final String ACCION_ETAPA_CAMBIO = "ETAPA_CAMBIO";

    /** Flujos fase 2 (V18): se cambió el interruptor de plazos automáticos. */
    public static final String ACCION_CONFIG_FLUJOS = "CONFIG_FLUJOS_ACTUALIZADA";

    /** Flujos fase 2 (V18): se guardaron campos extra de la rama de un caso. */
    public static final String ACCION_CAMPOS_RAMA = "CAMPOS_RAMA_ACTUALIZADOS";

    /** Flujos fase 3: un admin duplicó un flujo global a su firma. */
    public static final String ACCION_FLUJO_DUPLICADO = "FLUJO_DUPLICADO";

    /** Flujos fase 3: se editó la copia de flujo de una firma. */
    public static final String ACCION_FLUJO_EDITADO = "FLUJO_EDITADO";

    /** Flujos fase 3: se desactivó la copia de flujo de una firma. */
    public static final String ACCION_FLUJO_DESACTIVADO = "FLUJO_DESACTIVADO";

    /**
     * OWASP: se creó una credencial de acceso (registro de login,
     * fail-closed: misma transacción que el alta; sin constancia no hay
     * credencial). El detalle nunca lleva la contraseña.
     */
    public static final String ACCION_CREDENCIAL_CREADA = "CREDENCIAL_CREADA";

    /** OWASP: documento subido manualmente a un caso (fail-closed). */
    public static final String ACCION_DOCUMENTO_SUBIDO = "DOCUMENTO_SUBIDO";

    /** OWASP: documento eliminado de un caso (fail-closed). */
    public static final String ACCION_DOCUMENTO_ELIMINADO = "DOCUMENTO_ELIMINADO";

    /**
     * OWASP: intento de login rechazado por bloqueo de cuenta (5 fallos
     * en 15 min). Best-effort, como el login fallido: propagar el fallo
     * de auditoría convertiría el 429 en un 500.
     */
    public static final String ACCION_LOGIN_BLOQUEADO = "LOGIN_BLOQUEADO";

    /**
     * Acción: una ficha de cliente se vinculó a la persona CLIENTE de
     * su portal (PUT /api/clientes/{id}/persona-portal, fail-closed:
     * misma transacción que el vínculo y el historial del cliente).
     * El detalle lleva solo ids, nunca datos personales.
     */
    public static final String ACCION_CLIENTE_PORTAL_VINCULADO =
            "CLIENTE_PORTAL_VINCULADO";

    private final AuditoriaSeguridad_Repository auditoriaRepository;
    private final ContextoSeguridad contextoSeguridad;

    public AuditoriaSeguridadService(AuditoriaSeguridad_Repository auditoriaRepository,
                                     ContextoSeguridad contextoSeguridad) {
        this.auditoriaRepository = auditoriaRepository;
        this.contextoSeguridad = contextoSeguridad;
    }

    /**
     * Registra una acción. {@code idFirma} es la firma afectada (puede ser
     * null cuando la acción no tiene firma, p. ej. crear un súper admin).
     * El detalle nunca lleva secretos (sin contraseñas ni tokens).
     */
    public void registrar(String accion, String recursoTipo, Integer recursoId,
                          Integer idFirma, String detalle) {
        Integer actor = null;
        try {
            actor = contextoSeguridad.idPersonaAutenticada();
        } catch (RuntimeException e) {
            // Sin sesión válida: se registra sin actor (id_persona NULL)
            // en vez de romper la operación por la auditoría.
            log.warn("Auditoría {} sin actor autenticado (recurso {} {})",
                    accion, recursoTipo, recursoId);
        }
        registrarConActor(accion, recursoTipo, recursoId, idFirma, detalle, actor);
    }

    /**
     * Registra una acción en su PROPIA transacción de escritura
     * ({@code REQUIRES_NEW}), independiente de la transacción del
     * llamador. Mismo contenido que {@link #registrar(String, String,
     * Integer, Integer, String)}; solo cambia la propagación.
     *
     * <p>Úsalo SOLO cuando el llamador corre en una transacción de solo
     * lectura ({@code @Transactional(readOnly = true)}): sin esto, el
     * {@code save()} se une a esa transacción, Hibernate pone el flush
     * en MANUAL y la fila nunca se escribe (ni error: se pierde en
     * silencio). Hoy son dos llamadores (Fase 2A-FIX, huecos G-B y G-C):
     * la exportación a Excel (fail-closed) y la consulta de liquidación
     * (best-effort).</p>
     *
     * <p>NO se puso {@code REQUIRES_NEW} en {@link #registrar} en
     * general, a propósito: los llamadores de Fase 1 (crear/actualizar
     * firma, crear admin, cambio de rol a admin, cambios de estado de
     * casos, descargas, enlaces, login) se unen a la transacción de
     * escritura del llamador para que constancia y operación se
     * confirmen o reviertan JUNTAS. Con {@code REQUIRES_NEW} en
     * {@code registrar}, la fila quedaría confirmada aunque la
     * operación exterior revirtiera después (constancia de algo que no
     * ocurrió), y un fallo de auditoría dejaría de revertir la
     * operación en la misma transacción. El fail-closed de la
     * exportación se mantiene con este método: si la inserción falla,
     * la excepción se propaga y el archivo no se entrega; la única
     * diferencia es que la constancia ya está confirmada cuando se
     * devuelve el archivo, y nada posterior puede revertirla (la
     * exportación no escribe nada más después de auditar).</p>
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrarAislado(String accion, String recursoTipo, Integer recursoId,
                                 Integer idFirma, String detalle) {
        registrar(accion, recursoTipo, recursoId, idFirma, detalle);
    }

    /**
     * Registra una acción con un actor explícito, para las operaciones
     * que no corren con sesión (Fase 2A-2: la descarga por enlace firmado
     * se canjea sin Bearer; el actor es la persona que generó el enlace,
     * que el servicio de enlaces ya validó). El resto es idéntico a
     * {@link #registrar(String, String, Integer, Integer, String)}.
     */
    public void registrarConActor(String accion, String recursoTipo, Integer recursoId,
                                  Integer idFirma, String detalle, Integer idPersonaActor) {
        AuditoriaSeguridad registro = new AuditoriaSeguridad();
        registro.setFecha(LocalDateTime.now());
        registro.setIdPersona(idPersonaActor);
        registro.setIdFirma(idFirma);
        registro.setAccion(accion);
        registro.setRecursoTipo(recursoTipo);
        registro.setRecursoId(recursoId);
        registro.setDetalle(detalle == null || detalle.length() <= 500
                ? detalle : detalle.substring(0, 500));
        auditoriaRepository.save(registro);
    }
}
