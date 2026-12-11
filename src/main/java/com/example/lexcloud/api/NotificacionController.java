package com.example.lexcloud.api;

import com.example.lexcloud.dto.response.NotificacionResponseDTO;
import com.example.lexcloud.dto.response.NotificacionesNoLeidasResponseDTO;
import com.example.lexcloud.service.NotificacionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Bandeja de notificaciones en app (Fase 2A-2).
 *
 * <p>Sin {@code @PreAuthorize}: estos endpoints son de acceso propio y
 * el servicio resuelve la persona desde el token
 * ({@code ContextoSeguridad}); ningún parámetro decide de quién es la
 * bandeja, así que no hay acceso ajeno que un rol pudiera romper. La
 * única guarda es la de propiedad en "marcar como leída" (una
 * notificación ajena es 404).</p>
 */
@RestController
@RequestMapping("/api/notificaciones")
public class NotificacionController {

    private final NotificacionService notificacionService;

    public NotificacionController(NotificacionService notificacionService) {
        this.notificacionService = notificacionService;
    }

    @GetMapping("/mis-notificaciones")
    public ResponseEntity<List<NotificacionResponseDTO>> misNotificaciones(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(notificacionService.listarMisNotificaciones(page, size));
    }

    @GetMapping("/no-leidas")
    public ResponseEntity<NotificacionesNoLeidasResponseDTO> noLeidas() {
        return ResponseEntity.ok(new NotificacionesNoLeidasResponseDTO(
                notificacionService.contarMisNoLeidas()));
    }

    @PatchMapping("/{id}/leida")
    public ResponseEntity<Void> marcarLeida(@PathVariable Integer id) {
        notificacionService.marcarComoLeida(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/leidas-todas")
    public ResponseEntity<Void> marcarTodasLeidas() {
        notificacionService.marcarTodasComoLeidas();
        return ResponseEntity.noContent().build();
    }
}
