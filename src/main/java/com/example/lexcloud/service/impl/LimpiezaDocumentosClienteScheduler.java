package com.example.lexcloud.service.impl;

import com.example.lexcloud.service.DocumentoClienteService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Limpieza diaria de documentos temporales de cliente vencidos
 * (V15): borra el archivo de storage y marca la fila eliminada,
 * para que un documento sin caso no viva en el bucket más allá de
 * sus 7 días aunque nadie vuelva a listar ese cliente (la limpieza
 * oportunista al listar/generar cubre el resto).
 *
 * <p>Mismo patrón que la revisión programada de alertas de
 * vencimiento ({@code AlertaVencimientoServiceImpl}): método
 * {@code @Scheduled} que delega en el servicio (la transacción vive
 * allí), registra el resultado y nunca tumba el scheduler si una
 * corrida falla. La diferencia es el disparo: las alertas corren
 * cada hora con {@code fixedDelay} porque su ventana es horaria;
 * aquí basta una vez al día y se fija por cron a las 03:30 de
 * America/Bogota (madrugada, fuera del horario de la firma), con la
 * zona explícita porque el servidor corre en UTC.</p>
 *
 * <p>{@code @EnableScheduling} ya está en la aplicación (alertas de
 * vencimiento); este componente solo añade su tarea.</p>
 */
@Component
public class LimpiezaDocumentosClienteScheduler {

    private static final Logger log =
            LoggerFactory.getLogger(LimpiezaDocumentosClienteScheduler.class);

    private final DocumentoClienteService documentoClienteService;

    public LimpiezaDocumentosClienteScheduler(DocumentoClienteService documentoClienteService) {
        this.documentoClienteService = documentoClienteService;
    }

    /** Todos los días a las 03:30 (America/Bogota). */
    @Scheduled(cron = "0 30 3 * * *", zone = "America/Bogota")
    public void limpiezaDiaria() {
        try {
            int limpiados = documentoClienteService.limpiarVencidos();
            if (limpiados > 0) {
                log.info("Documentos temporales de cliente vencidos limpiados: {}", limpiados);
            }
        } catch (RuntimeException e) {
            // Nunca tumbar el scheduler: mañana se reintenta (y la
            // limpieza oportunista sigue cubriendo por cliente).
            log.warn("Falló la limpieza diaria de documentos de cliente vencidos: {}",
                    e.getMessage());
        }
    }
}
