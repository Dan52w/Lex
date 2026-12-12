package com.example.lexcloud.service;

import com.example.lexcloud.dto.response.NotificacionResponseDTO;

import java.util.List;
import java.util.Set;

/**
 * Notificaciones EN APP (Fase 2A-2, migración V8).
 *
 * <p>Alcance: solo en app. WhatsApp Business y correo quedan FUERA de
 * este lote por decisión de alcance del 8-dic-2026 (el correo queda como
 * trabajo futuro aparte, tal vez verificación de usuarios). Este servicio
 * no envía nada fuera de la base de datos: crea la fila y el front la
 * muestra en la bandeja.</p>
 *
 * <h2>Contrato para el agente de asignación por distrito (Fase 2A-3)</h2>
 * <p>Cuando implementes la asignación por distrito, notifica al abogado
 * asignado llamando a {@link #notificar(Integer, String, String, String, Integer)}
 * con:</p>
 * <ul>
 *   <li>{@code idPersonaDestino}: el id de persona del abogado asignado
 *       (no el id de abogado: la bandeja es por persona).</li>
 *   <li>{@code tipo}: {@link #TIPO_ASIGNACION_DISTRITO}.</li>
 *   <li>{@code titulo}: p. ej. "Te asignaron el caso «&lt;título&gt;»".</li>
 *   <li>{@code mensaje}: p. ej. "Se te asignó el caso «&lt;título&gt;»
 *       (radicado &lt;radicado&gt;) por distrito judicial."</li>
 *   <li>{@code idCaso}: el id del caso asignado (nunca null en este tipo:
 *       la notificación enlaza al caso).</li>
 * </ul>
 * <p>Reglas que ya cumple este servicio y NO debes reimplementar: el
 * destinatario debe existir (si no, 404); el tipo debe ser uno de
 * {@link #TIPOS_VALIDOS} (si no, 400); título ≤ 200 y mensaje ≤ 2000
 * caracteres (si no, 400); el caso, si se indica, debe existir (si no,
 * 404). La creación es transaccional independiente
 * ({@code REQUIRES_NEW}): un fallo de notificación no revierte la
 * operación principal, y por eso debes llamar a {@code notificar}
 * DESPUÉS de que la asignación haya terminado con éxito (guardado el
 * vínculo, auditado lo que corresponda), nunca antes ni en medio. Si la
 * asignación falla y revierte, no debe quedar una notificación de una
 * asignación que no ocurrió.</p>
 */
public interface NotificacionService {

    /** Nuevo documento subido a un caso (lo emite DocumentoController). */
    String TIPO_DOCUMENTO_SUBIDO = "DOCUMENTO_SUBIDO";
    /** Cambio de estado de un caso (lo emite CasoServiceImpl). */
    String TIPO_CAMBIO_ESTADO_CASO = "CAMBIO_ESTADO_CASO";
    /**
     * Asignación de un caso a un abogado por distrito judicial. RESERVADO:
     * lo emitirá el agente de asignación por distrito (Fase 2A-3); este
     * lote no crea ninguna notificación de este tipo.
     */
    String TIPO_ASIGNACION_DISTRITO = "ASIGNACION_DISTRITO";
    /**
     * Alerta de vencimiento próximo de una agenda (control de plazos,
     * 11-dic-2026; lo emite AlertaVencimientoService).
     */
    String TIPO_VENCIMIENTO_AGENDA = "VENCIMIENTO_AGENDA";
    /**
     * Asignación de apoyo (V15): una secretaria o abogado aprendiz apoya
     * a un abogado; lo emite AsignacionApoyoService al crear/desactivar
     * la asignación y al aplicar el acceso a casos. Sin caso asociado
     * (idCaso null): el evento es de la asignación, no de un caso.
     */
    String TIPO_ASIGNACION_APOYO = "ASIGNACION_APOYO";
    /**
     * Plazos automáticos de flujo creados (fase 2, V18): al entrar a una
     * etapa o registrar la fecha disparadora se agendaron vencimientos
     * y se avisa al abogado Principal del caso.
     */
    String TIPO_PLAZO_FLUJO_CREADO = "PLAZO_FLUJO_CREADO";

    /** Tipos aceptados por {@link #notificar}. Fuera de esta lista: 400. */
    Set<String> TIPOS_VALIDOS = Set.of(
            TIPO_DOCUMENTO_SUBIDO,
            TIPO_CAMBIO_ESTADO_CASO,
            TIPO_ASIGNACION_DISTRITO,
            TIPO_VENCIMIENTO_AGENDA,
            TIPO_ASIGNACION_APOYO,
            TIPO_PLAZO_FLUJO_CREADO);

    /** Longitud máxima del título (columna VARCHAR(200)). */
    int TITULO_MAXIMO = 200;
    /** Longitud máxima del mensaje (guarda de aplicación; la columna es TEXT). */
    int MENSAJE_MAXIMO = 2000;

    /**
     * Crea una notificación en app para una persona.
     *
     * <p>Validación (fail-fast, sin crear nada): destinatario no nulo y
     * existente (si no, {@code EntityNotFoundException} → 404); tipo en
     * {@link #TIPOS_VALIDOS} (si no, {@code IllegalArgumentException} →
     * 400); título y mensaje no vacíos y dentro de
     * {@link #TITULO_MAXIMO} / {@link #MENSAJE_MAXIMO} (si no, 400); caso
     * existente cuando {@code idCaso} no es null (si no, 404).</p>
     *
     * <p>Transacción independiente ({@code REQUIRES_NEW}): la notificación
     * se confirma en su propia transacción, así que un fallo aquí no
     * revierte la operación que la originó. Consecuencia que el llamador
     * debe respetar: llamar DESPUÉS de que la operación principal haya
     * terminado con éxito (ver el contrato de la clase).</p>
     *
     * <p>No comprueba que el destinatario esté activo: una llamada
     * explícita a este método es una decisión explícita de notificar. El
     * filtro de inactivos vive en
     * {@link #notificarResponsablesDelCaso(Integer, String, String, String)}.</p>
     *
     * @param idPersonaDestino id de persona del destinatario (no id de abogado)
     * @param tipo             uno de {@link #TIPOS_VALIDOS}
     * @param titulo           título corto (≤ 200)
     * @param mensaje          cuerpo del aviso (≤ 2000)
     * @param idCaso           caso relacionado, o null si el evento no es de un caso
     * @return la notificación creada
     */
    NotificacionResponseDTO notificar(Integer idPersonaDestino, String tipo,
                                      String titulo, String mensaje, Integer idCaso);

    /**
     * Notifica un evento de un caso a sus responsables.
     *
     * <p><b>Regla de destinatarios (documentada, Fase 2A-2):</b> todas las
     * personas con un vínculo AUTORIZADO al caso (cualquier tipo de
     * vínculo, no solo el 'Principal': el equipo que trabaja el caso),
     * EXCEPTO el usuario autenticado que originó el evento (nadie se
     * notifica a sí mismo) y EXCEPTO las personas inactivas
     * ({@code personas.activo = false}). Los administradores de la firma
     * que NO están vinculados al caso NO reciben la notificación: ya ven
     * el caso en sus listados y notificarles cada evento de cada caso de
     * la firma sería ruido. Si el único vinculado es el actor, no se crea
     * ninguna notificación (no es un error).</p>
     *
     * <p>Best-effort por destinatario: si la creación falla para uno, se
     * registra en log y se sigue con los demás; nunca lanza. Un caso
     * inexistente devuelve 0 sin error (no hay vínculos que notificar).
     * No comprueba el tipo contra {@link #TIPOS_VALIDOS} más allá de lo
     * que ya valida {@link #notificar} por destinatario.</p>
     *
     * <p>Cada notificación se crea en su propia transacción independiente
     * ({@code REQUIRES_NEW}, vía {@link #notificar}): la implementación
     * llama a {@code notificar} a través del proxy de Spring, nunca por
     * auto-invocación dentro de la misma clase (la auto-invocación anula
     * el {@code REQUIRES_NEW} y el INSERT se pierde en la transacción de
     * solo lectura del fan-out; hueco G-A, corregido en Fase 2A-FIX).</p>
     *
     * @param idCaso  caso del evento
     * @param tipo    uno de {@link #TIPOS_VALIDOS}
     * @param titulo  título corto (≤ 200)
     * @param mensaje cuerpo del aviso (≤ 2000)
     * @return cuántas notificaciones se crearon
     */
    int notificarResponsablesDelCaso(Integer idCaso, String tipo,
                                     String titulo, String mensaje);

    /**
     * Bandeja del usuario autenticado, lo más reciente primero.
     * Solo las propias: la persona se resuelve del token, nunca de un
     * parámetro (un usuario no puede listar la bandeja de otro).
     *
     * @param page página (0 = primera; negativos se corrigen a 0)
     * @param size tamaño (≤ 0 usa el valor por defecto; mayor que 100 se recorta a 100)
     */
    List<NotificacionResponseDTO> listarMisNotificaciones(int page, int size);

    /** Número de notificaciones sin leer del usuario autenticado (insignia del front). */
    long contarMisNoLeidas();

    /**
     * Marca una notificación como leída. Solo la propia: una notificación
     * ajena o inexistente responde 404, indistinguible. Idempotente:
     * marcar una ya leída sigue siendo 204.
     */
    void marcarComoLeida(Integer idNotificacion);

    /** Marca todas las notificaciones del usuario autenticado como leídas. */
    void marcarTodasComoLeidas();
}
