package com.example.lexcloud.service;

/**
 * Control de alertas de vencimientos (11-dic-2026): que no se pase un
 * plazo. Revisa las agendas próximas y crea notificaciones en app
 * (tipo {@link NotificacionService#TIPO_VENCIMIENTO_AGENDA}) para los
 * responsables, con ventanas de 3 días, 1 día y el mismo día
 * ({@link VentanaAlerta}).
 *
 * <p>Destinatarios: el abogado responsable de la agenda y las personas
 * con vínculo AUTORIZADO al caso, activas y de personal de firma
 * (nunca CLIENTE). Deduplicación por la tabla
 * {@code alertas_vencimiento} (V12): cada alerta se genera una sola
 * vez aunque la revisión corra muchas veces o el proceso reinicie.</p>
 */
public interface AlertaVencimientoService {

    /**
     * Revisión completa: busca agendas activas de casos activos que
     * vencen entre hoy y en {@link VentanaAlerta#DIAS_ANTICIPACION}
     * días (hora de Colombia) y genera las alertas que toquen y no
     * existan todavía. Best-effort: un fallo con una agenda o un
     * destinatario se registra y no impide las demás; nunca lanza.
     *
     * @return cuántas notificaciones de alerta se crearon
     */
    int revisarAlertas();

    /**
     * Revisión oportunista con freno: como {@link #revisarAlertas()}
     * pero como máximo una vez cada 15 minutos por proceso. La llama la
     * bandeja de notificaciones al consultarse, para que la alerta
     * aparezca al abrir la campana sin esperar al ciclo programado y
     * para cubrir caídas del proceso. Nunca lanza.
     *
     * @return cuántas notificaciones de alerta se crearon (0 si el
     *         freno la saltó)
     */
    int revisarAlertasOportunista();
}
