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

    private final DataSource dataSource;

    public HealthController(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        try (Connection connection = dataSource.getConnection()) {
            if (connection.isValid(2)) {
                return ResponseEntity.ok(Map.of("status", "UP"));
            }
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("status", "DOWN"));
        } catch (SQLException ex) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of("status", "DOWN"));
        }
    }
}
