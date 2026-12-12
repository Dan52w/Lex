package com.example.lexcloud.api;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;

/**
 * Fase 3 — Health check público para Render y el keep-alive.
 *
 * {@code GET /health} verifica conectividad real con la base de datos
 * (abre una conexión y la valida) y responde:
 * <ul>
 *   <li>200 {@code {"status":"UP"}} si la BD responde;</li>
 *   <li>503 {@code {"status":"DOWN"}} si no conecta.</li>
 * </ul>
 * Es público a propósito (ver {@code WebSecurityConfig}): Render lo usa
 * como {@code healthCheckPath} y UptimeRobot lo usa como keep-alive. El
 * cuerpo es fijo en ambos casos: nunca expone detalles internos del error
 * (ni mensaje de la excepción, ni stack, ni host de la BD).
 */
@RestController
public class HealthController {

    /** OWASP: el resultado de la BD se cachea 5 s (ver health()). */
    private static final long CACHE_MS = 5_000L;

    private final DataSource dataSource;

    private volatile long ultimoChequeoMs = 0L;
    private volatile boolean ultimoResultadoUp = false;

    public HealthController(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        // OWASP: /health es público y sin caché cada petición abría una
        // conexión real a la BD: un martilleo anónimo agotaba el pool
        // (5 conexiones) y tumbaba el servicio. El resultado se cachea
        // 5 s; el synchronized evita la estampida al expirar la caché
        // (un solo hilo chequea, el resto espera y lee el resultado).
        // Render/UptimeRobot chequean con mucha menos frecuencia que
        // 5 s, así que la detección de caída no se resiente.
        synchronized (this) {
            long ahora = System.currentTimeMillis();
            if (ahora - ultimoChequeoMs < CACHE_MS) {
                return respuesta(ultimoResultadoUp);
            }
            boolean up;
            try (Connection connection = dataSource.getConnection()) {
                up = connection.isValid(2);
            } catch (SQLException ex) {
                up = false;
            }
            ultimoResultadoUp = up;
            ultimoChequeoMs = ahora;
            return respuesta(up);
        }
    }

    private ResponseEntity<Map<String, String>> respuesta(boolean up) {
        return up
                ? ResponseEntity.ok(Map.of("status", "UP"))
                : ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                        .body(Map.of("status", "DOWN"));
    }
}
