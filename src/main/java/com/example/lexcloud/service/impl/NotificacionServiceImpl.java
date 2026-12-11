package com.example.lexcloud.service.impl;

import com.example.lexcloud.dto.mappers.NotificacionMapper;
import com.example.lexcloud.dto.response.NotificacionResponseDTO;
import com.example.lexcloud.entidades.EstadoVinculo;
import com.example.lexcloud.entidades.Notificacion;
import com.example.lexcloud.repositorios.Caso_Repository;
import com.example.lexcloud.repositorios.Notificacion_Repository;
import com.example.lexcloud.repositorios.Persona_Repository;
import com.example.lexcloud.repositorios.VinculoCaso_Repository;
import com.example.lexcloud.security.service.ContextoSeguridad;
import com.example.lexcloud.service.AlertaVencimientoService;
import com.example.lexcloud.service.NotificacionService;
import com.example.lexcloud.util.Paginacion;
import jakarta.persistence.EntityNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class NotificacionServiceImpl implements NotificacionService {

    private static final Logger log = LoggerFactory.getLogger(NotificacionServiceImpl.class);

    /** Tamaño de bandeja cuando el cliente no indica uno válido (la bandeja se lee en tandas cortas). */
    private static final int TAMANO_BANDEJA_POR_DEFECTO = 20;

    private final Notificacion_Repository notificacionRepository;
    private final NotificacionMapper notificacionMapper;
    private final Persona_Repository personaRepository;
    private final Caso_Repository casoRepository;
    private final VinculoCaso_Repository vinculoCasoRepository;
    private final ContextoSeguridad contextoSeguridad;
    /**
     * Proxy de Spring de este mismo servicio (G-A, Fase 2A-FIX,
     * 8-dic-2026). La auto-invocación ({@code this.notificar(...)})
     * NO pasa por el proxy, así que el {@code REQUIRES_NEW} de
     * {@link #notificar} no se aplicaba y el {@code save()} corría
     * dentro de la transacción de solo lectura de esta clase: Hibernate
     * ponía el flush en MANUAL y el INSERT se perdía en silencio al
     * hacer commit (la subida devolvía 201 pero la bandeja nunca
     * recibía {@code DOCUMENTO_SUBIDO}). Con {@code @Lazy} la
     * auto-inyección no crea una referencia circular en arranque: el
     * proxy se resuelve en el primer uso, cuando el bean ya existe.
     */
    private final NotificacionService self;
    /**
     * Alertas de vencimientos (11-dic-2026): la bandeja dispara la
     * revisión oportunista al consultarse. {@code @Lazy} porque
     * AlertaVencimientoService depende de NotificacionService (ciclo
     * que se resuelve en el primer uso, igual que {@code self}).
     */
    private final AlertaVencimientoService alertaVencimientoService;

    public NotificacionServiceImpl(Notificacion_Repository notificacionRepository,
                                   NotificacionMapper notificacionMapper,
                                   Persona_Repository personaRepository,
                                   Caso_Repository casoRepository,
                                   VinculoCaso_Repository vinculoCasoRepository,
                                   ContextoSeguridad contextoSeguridad,
                                   @Lazy NotificacionService self,
                                   @Lazy AlertaVencimientoService alertaVencimientoService) {
        this.notificacionRepository = notificacionRepository;
        this.notificacionMapper = notificacionMapper;
        this.personaRepository = personaRepository;
        this.casoRepository = casoRepository;
        this.vinculoCasoRepository = vinculoCasoRepository;
        this.contextoSeguridad = contextoSeguridad;
        this.self = self;
        this.alertaVencimientoService = alertaVencimientoService;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public NotificacionResponseDTO notificar(Integer idPersonaDestino, String tipo,
                                             String titulo, String mensaje, Integer idCaso) {
        // Fail-fast: nada se crea si algún dato es inválido. Los mensajes
        // de estos 400 sí se exponen (son errores del llamador, no del
        // recurso); el 404 del destinatario/caso es genérico, como en el
        // resto del proyecto.
        if (idPersonaDestino == null) {
            throw new IllegalArgumentException("Debe indicar la persona destinataria.");
        }
        if (!personaRepository.existsById(idPersonaDestino)) {
            throw new EntityNotFoundException("Recurso no encontrado");
        }
        if (tipo == null || !TIPOS_VALIDOS.contains(tipo)) {
            throw new IllegalArgumentException("El tipo de notificación no es válido.");
        }
        String tituloLimpio = titulo == null ? null : titulo.trim();
        if (tituloLimpio == null || tituloLimpio.isBlank()) {
            throw new IllegalArgumentException("El título de la notificación es obligatorio.");
        }
        if (tituloLimpio.length() > TITULO_MAXIMO) {
            throw new IllegalArgumentException("El título de la notificación supera los 200 caracteres.");
        }
        String mensajeLimpio = mensaje == null ? null : mensaje.trim();
        if (mensajeLimpio == null || mensajeLimpio.isBlank()) {
            throw new IllegalArgumentException("El mensaje de la notificación es obligatorio.");
        }
        if (mensajeLimpio.length() > MENSAJE_MAXIMO) {
            throw new IllegalArgumentException("El mensaje de la notificación supera los 2000 caracteres.");
        }
        if (idCaso != null && !casoRepository.existsById(idCaso)) {
            throw new EntityNotFoundException("Recurso no encontrado");
        }

        Notificacion notificacion = new Notificacion();
        notificacion.setIdPersona(idPersonaDestino);
        notificacion.setTipo(tipo);
        notificacion.setTitulo(tituloLimpio);
        notificacion.setMensaje(mensajeLimpio);
        notificacion.setIdCaso(idCaso);
        notificacion.setLeida(false);
        notificacion.setCreadaEn(LocalDateTime.now());
        return notificacionMapper.toResponse(notificacionRepository.save(notificacion));
    }

    @Override
    @Transactional(readOnly = true)
    public int notificarResponsablesDelCaso(Integer idCaso, String tipo,
                                            String titulo, String mensaje) {
        if (idCaso == null) {
            return 0;
        }
        // El actor es quien originó el evento: no se notifica a sí mismo.
        // Sin sesión (no debería pasar en los cableados actuales) se trata
        // como "sin actor" y se notifica a todos los responsables.
        Integer actor = null;
        try {
            actor = contextoSeguridad.idPersonaAutenticada();
        } catch (RuntimeException e) {
            log.warn("Notificación del caso {} sin actor autenticado: se notifica a todos los responsables",
                    idCaso);
        }
        final Integer actorFinal = actor;
        // findPersonalAsignadoAlCaso trae personaFirma con FETCH: sin N+1
        // al filtrar por activo.
        List<Integer> destinatarios = vinculoCasoRepository
                .findPersonalAsignadoAlCaso(idCaso, EstadoVinculo.AUTORIZADO)
                .stream()
                .filter(vc -> vc.getPersonaFirma() != null && vc.getPersonaFirma().getId() != null)
                .filter(vc -> !vc.getPersonaFirma().getId().equals(actorFinal))
                .filter(vc -> Boolean.TRUE.equals(vc.getPersonaFirma().getActivo()))
                .map(vc -> vc.getPersonaFirma().getId())
                .distinct()
                .toList();

        int creadas = 0;
        for (Integer destinatario : destinatarios) {
            try {
                // REQUIRES_NEW por destinatario, A TRAVÉS DEL PROXY
                // (self, no this): la auto-invocación anularía el
                // REQUIRES_NEW y el save() se perdería en la transacción
                // de solo lectura (G-A). Un fallo aislado no impide
                // notificar al resto ni revierte la operación principal
                // (que ya terminó con éxito antes de llegar aquí).
                self.notificar(destinatario, tipo, titulo, mensaje, idCaso);
                creadas++;
            } catch (RuntimeException e) {
                log.warn("No se pudo notificar a la persona {} por el caso {}: {}",
                        destinatario, idCaso, e.getMessage());
            }
        }
        return creadas;
    }

    @Override
    @Transactional(readOnly = true)
    public List<NotificacionResponseDTO> listarMisNotificaciones(int page, int size) {
        // Alertas de vencimientos: revisión oportunista (con freno de
        // 15 min) para que el aviso aparezca al abrir la campana sin
        // esperar al ciclo horario. Nunca lanza.
        alertaVencimientoService.revisarAlertasOportunista();
        Integer yo = contextoSeguridad.idPersonaAutenticada();
        // La bandeja se lee lo más reciente primero (creada_en DESC), no
        // por id ascendente como los listados de Paginacion.crear: por eso
        // el Pageable se construye aquí, con el mismo tope de 100.
        int pagina = Math.max(0, page);
        int tamano = size <= 0 ? TAMANO_BANDEJA_POR_DEFECTO : Math.min(size, Paginacion.TAMANO_MAXIMO);
        PageRequest pageable = PageRequest.of(pagina, tamano, Sort.by(Sort.Direction.DESC, "creadaEn"));
        return notificacionMapper.toResponseList(
                notificacionRepository.findByIdPersona(yo, pageable).getContent());
    }

    @Override
    @Transactional(readOnly = true)
    public long contarMisNoLeidas() {
        // Misma revisión oportunista que en la bandeja: la insignia de
        // la campana debe contar también la alerta recién generada.
        alertaVencimientoService.revisarAlertasOportunista();
        return notificacionRepository.countByIdPersonaAndLeidaFalse(
                contextoSeguridad.idPersonaAutenticada());
    }

    @Override
    @Transactional
    public void marcarComoLeida(Integer idNotificacion) {
        Integer yo = contextoSeguridad.idPersonaAutenticada();
        Notificacion notificacion = notificacionRepository.findByIdAndIdPersona(idNotificacion, yo)
                .orElseThrow(() -> new EntityNotFoundException("Recurso no encontrado"));
        if (!Boolean.TRUE.equals(notificacion.getLeida())) {
            notificacion.setLeida(true);
            notificacionRepository.save(notificacion);
        }
    }

    @Override
    @Transactional
    public void marcarTodasComoLeidas() {
        notificacionRepository.marcarTodasComoLeidas(contextoSeguridad.idPersonaAutenticada());
    }
}
