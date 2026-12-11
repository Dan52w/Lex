package com.example.lexcloud.service.impl;

import com.example.lexcloud.dto.response.NotificacionResponseDTO;
import com.example.lexcloud.entidades.Agenda;
import com.example.lexcloud.entidades.EstadoVinculo;
import com.example.lexcloud.entidades.Persona;
import com.example.lexcloud.repositorios.Agenda_Repository;
import com.example.lexcloud.repositorios.AlertaVencimiento_Repository;
import com.example.lexcloud.repositorios.VinculoCaso_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import com.example.lexcloud.service.AlertaVencimientoService;
import com.example.lexcloud.service.NotificacionService;
import com.example.lexcloud.service.VentanaAlerta;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Control de alertas de vencimientos (11-dic-2026).
 *
 * <h2>Disparo</h2>
 * <p>Dos vías, ambas deduplicadas por la tabla
 * {@code alertas_vencimiento} (V12), así que da igual cuál corra o
 * cuántas veces:</p>
 * <ul>
 *   <li><b>Programada</b> cada hora ({@code @Scheduled}, primera al
 *       minuto de arrancar): no depende de que alguien entre. Render
 *       free con keep-alive mantiene el proceso despierto casi siempre;
 *       si reinicia o se despliega, la corrida del minuto 1 recupera
 *       las ventanas pendientes (ver {@link VentanaAlerta}).</li>
 *   <li><b>Oportunista</b> al consultar la bandeja de notificaciones,
 *       con freno de 15 minutos por proceso: la alerta aparece al abrir
 *       la campana sin esperar a la hora en punto.</li>
 * </ul>
 *
 * <h2>Zona horaria</h2>
 * <p>Las fechas de agenda ({@code fechaExp}) son hora local de
 * Colombia sin zona, y el servidor corre en UTC. «Hoy» se resuelve en
 * America/Bogota y el rango de búsqueda se construye con esos días
 * locales: a las 8 p. m. de Bogotá (1 a. m. UTC del día siguiente) una
 * agenda de mañana sigue siendo «mañana», no «hoy».</p>
 *
 * <h2>Destinatarios y deduplicación</h2>
 * <p>Abogado responsable de la agenda + personas con vínculo
 * AUTORIZADO al caso, activas y de personal de firma (nunca CLIENTE,
 * aunque apareciera vinculada). Cada alerta se reclama de forma
 * atómica ({@code ON CONFLICT DO NOTHING}) antes de crear la
 * notificación: si el reclamo ya existía, no se notifica. Si la
 * notificación falla, el reclamo se borra para reintentar en la
 * próxima revisión. Reprogramar la agenda a otra fecha genera alertas
 * nuevas para esa fecha (la fecha forma parte de la clave); cancelar
 * (activa = false) o desactivar el caso detiene las alertas futuras.
 * Una alerta ya enviada por la fecha vieja no se retira.</p>
 *
 * <p>Sin auditoría propia: la fila de {@code alertas_vencimiento}
 * enlazada a su notificación es la trazabilidad.</p>
 */
@Service
public class AlertaVencimientoServiceImpl implements AlertaVencimientoService {

    private static final Logger log = LoggerFactory.getLogger(AlertaVencimientoServiceImpl.class);

    /** Zona de las fechas de agenda y de «hoy» (el servidor corre en UTC). */
    static final ZoneId ZONA_COLOMBIA = ZoneId.of("America/Bogota");

    /** Freno de la revisión oportunista: máximo una cada 15 minutos. */
    private static final long FRENO_OPORTUNISTA_MS = TimeUnit.MINUTES.toMillis(15);

    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy", Locale.forLanguageTag("es-CO"));
    private static final DateTimeFormatter FORMATO_HORA =
            DateTimeFormatter.ofPattern("h:mm a", Locale.forLanguageTag("es-CO"));

    private final Agenda_Repository agendaRepository;
    private final AlertaVencimiento_Repository alertaRepository;
    private final VinculoCaso_Repository vinculoCasoRepository;
    private final NotificacionService notificacionService;
    /** Proxy propio para que la transacción de lectura aplique también desde el scheduler. */
    private final AlertaVencimientoService self;

    /** Última revisión (programada u oportunista) de este proceso, epoch ms. */
    private final AtomicLong ultimaRevisionMs = new AtomicLong(0);

    public AlertaVencimientoServiceImpl(Agenda_Repository agendaRepository,
                                        AlertaVencimiento_Repository alertaRepository,
                                        VinculoCaso_Repository vinculoCasoRepository,
                                        NotificacionService notificacionService,
                                        @Lazy AlertaVencimientoService self) {
        this.agendaRepository = agendaRepository;
        this.alertaRepository = alertaRepository;
        this.vinculoCasoRepository = vinculoCasoRepository;
        this.notificacionService = notificacionService;
        this.self = self;
    }

    /**
     * Revisión programada cada hora, la primera un minuto tras arrancar
     * (recupera ventanas tras despliegue/reinicio). La deduplicación
     * hace inofensivo correrla de más.
     */
    @Scheduled(initialDelay = 60, fixedDelay = 3600, timeUnit = TimeUnit.SECONDS)
    public void revisionProgramada() {
        ultimaRevisionMs.set(System.currentTimeMillis());
        try {
            int creadas = self.revisarAlertas();
            if (creadas > 0) {
                log.info("Alertas de vencimiento creadas: {}", creadas);
            }
        } catch (RuntimeException e) {
            // Nunca tumbar el scheduler: la próxima hora se reintenta.
            log.warn("Falló la revisión programada de alertas de vencimiento: {}", e.getMessage());
        }
    }

    @Override
    public int revisarAlertasOportunista() {
        long ahora = System.currentTimeMillis();
        long ultima = ultimaRevisionMs.get();
        if (ahora - ultima < FRENO_OPORTUNISTA_MS) {
            return 0;
        }
        // Solo un hilo gana el freno; los demás se saltan esta vez.
        if (!ultimaRevisionMs.compareAndSet(ultima, ahora)) {
            return 0;
        }
        try {
            return self.revisarAlertas();
        } catch (RuntimeException e) {
            // La bandeja no debe fallar por las alertas: se registra y
            // la revisión programada lo reintenta.
            log.warn("Falló la revisión oportunista de alertas de vencimiento: {}", e.getMessage());
            return 0;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public int revisarAlertas() {
        LocalDate hoy = LocalDate.now(ZONA_COLOMBIA);
        LocalDateTime inicio = hoy.atStartOfDay();
        LocalDateTime fin = hoy.plusDays(VentanaAlerta.DIAS_ANTICIPACION).atTime(LocalTime.MAX);
        List<Agenda> agendas = agendaRepository.findActivasDeCasosActivosEnRango(inicio, fin);

        int creadas = 0;
        for (Agenda agenda : agendas) {
            try {
                creadas += alertarAgenda(agenda, hoy);
            } catch (RuntimeException e) {
                log.warn("No se pudo alertar la agenda {}: {}", agenda.getId(), e.getMessage());
            }
        }
        return creadas;
    }

    /** Genera las alertas de una agenda para sus destinatarios. */
    private int alertarAgenda(Agenda agenda, LocalDate hoy) {
        LocalDate fechaAgenda = agenda.getFechaExp().toLocalDate();
        var ventanaOpt = VentanaAlerta.ventanaPara(fechaAgenda, hoy);
        if (ventanaOpt.isEmpty()) {
            return 0;
        }
        VentanaAlerta ventana = ventanaOpt.get();
        long dias = VentanaAlerta.diasRestantes(fechaAgenda, hoy);
        String titulo = tituloAlerta(agenda, dias);
        String mensaje = mensajeAlerta(agenda, dias);

        int creadas = 0;
        for (Integer idPersona : destinatarios(agenda)) {
            Integer idAlerta = alertaRepository.reclamarAlerta(
                    agenda.getId(), idPersona, ventana.name(), agenda.getFechaExp());
            if (idAlerta == null) {
                continue; // Ya alertada: deduplicación.
            }
            try {
                NotificacionResponseDTO notificacion = notificacionService.notificar(
                        idPersona,
                        NotificacionService.TIPO_VENCIMIENTO_AGENDA,
                        titulo, mensaje, agenda.getCaso().getId());
                alertaRepository.vincularNotificacion(idAlerta, notificacion.id());
                creadas++;
            } catch (RuntimeException e) {
                // Sin notificación no hay alerta: liberar el reclamo
                // para reintentar en la próxima revisión.
                log.warn("No se pudo crear la alerta de la agenda {} para la persona {}: {}",
                        agenda.getId(), idPersona, e.getMessage());
                try {
                    alertaRepository.borrarReclamo(idAlerta);
                } catch (RuntimeException e2) {
                    log.warn("No se pudo liberar el reclamo {} de alerta: {}", idAlerta, e2.getMessage());
                }
            }
        }
        return creadas;
    }

    /**
     * Destinatarios: abogado responsable de la agenda + vinculados
     * AUTORIZADO al caso. Solo personas activas de personal de firma:
     * un CLIENTE nunca recibe esta alerta, aunque apareciera vinculado.
     */
    private Set<Integer> destinatarios(Agenda agenda) {
        Set<Integer> ids = new LinkedHashSet<>();
        if (Boolean.TRUE.equals(agenda.getAbogado().getActivo())) {
            agregarSiPersonalActivo(ids, agenda.getAbogado().getPersona());
        }
        vinculoCasoRepository
                .findPersonalAsignadoAlCaso(agenda.getCaso().getId(), EstadoVinculo.AUTORIZADO)
                .forEach(vc -> agregarSiPersonalActivo(ids, vc.getPersonaFirma()));
        return ids;
    }

    private void agregarSiPersonalActivo(Set<Integer> ids, Persona persona) {
        if (persona == null || persona.getId() == null) {
            return;
        }
        if (!Boolean.TRUE.equals(persona.getActivo())) {
            return;
        }
        if (persona.getRol() != null
                && ContextoSeguridad.ROL_CLIENTE.equalsIgnoreCase(
                        persona.getRol().getNombre() == null ? "" : persona.getRol().getNombre().trim())) {
            return;
        }
        ids.add(persona.getId());
    }

    private String tituloAlerta(Agenda agenda, long dias) {
        String tipo = agenda.getTipo_Agenda() != null && agenda.getTipo_Agenda().getNombre() != null
                ? agenda.getTipo_Agenda().getNombre().trim() : "Agenda";
        return recortar("Vence " + VentanaAlerta.textoCuando(dias) + ": " + tipo,
                NotificacionService.TITULO_MAXIMO);
    }

    private String mensajeAlerta(Agenda agenda, long dias) {
        String descripcion = agenda.getDescripcion() == null ? "" : agenda.getDescripcion().trim();
        String tituloCaso = agenda.getCaso().getTitulo() == null ? "" : agenda.getCaso().getTitulo().trim();
        String radicado = agenda.getCaso().getRadicadoInterno();
        StringBuilder mensaje = new StringBuilder();
        if (!descripcion.isEmpty()) {
            mensaje.append("«").append(descripcion).append("» del caso ");
        } else {
            mensaje.append("El caso ");
        }
        mensaje.append("«").append(tituloCaso).append("»");
        if (radicado != null && !radicado.isBlank()) {
            mensaje.append(" (radicado ").append(radicado.trim()).append(")");
        }
        mensaje.append(" vence ").append(VentanaAlerta.textoCuando(dias))
                .append(", ").append(agenda.getFechaExp().format(FORMATO_FECHA))
                .append(" a las ").append(agenda.getFechaExp().format(FORMATO_HORA))
                .append(".");
        return recortar(mensaje.toString(), NotificacionService.MENSAJE_MAXIMO);
    }

    /** Recorta a la longitud máxima sin partir el texto a mitad de palabra si se puede. */
    private static String recortar(String texto, int maximo) {
        if (texto.length() <= maximo) {
            return texto;
        }
        String corte = texto.substring(0, maximo - 1);
        int ultimoEspacio = corte.lastIndexOf(' ');
        if (ultimoEspacio > maximo / 2) {
            corte = corte.substring(0, ultimoEspacio);
        }
        return corte + "…";
    }
}
