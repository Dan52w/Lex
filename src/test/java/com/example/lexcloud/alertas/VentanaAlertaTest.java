package com.example.lexcloud.alertas;

import com.example.lexcloud.service.VentanaAlerta;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests unitarios de las ventanas de alerta de vencimientos
 * (11-dic-2026).
 *
 * <p>Lógica pura ({@link VentanaAlerta}): no usan Spring, ni base de
 * datos, ni Testcontainers. Se ejecutan en el PC de Daniel con:
 * {@code .\gradlew.bat test --tests "com.example.lexcloud.alertas.VentanaAlertaTest"}</p>
 *
 * <p>La deduplicación (una alerta por agenda+destinatario+ventana+fecha)
 * la garantiza la restricción UNIQUE de la tabla
 * {@code alertas_vencimiento} (V12) con el reclamo atómico
 * {@code ON CONFLICT DO NOTHING}: eso solo se prueba contra PostgreSQL
 * real, no aquí.</p>
 */
class VentanaAlertaTest {

    private static final LocalDate HOY = LocalDate.of(2026, 12, 11);

    @Test
    void venceHoyEsMismoDia() {
        assertEquals(Optional.of(VentanaAlerta.MISMO_DIA),
                VentanaAlerta.ventanaPara(HOY, HOY));
    }

    @Test
    void venceMananaEsUnDia() {
        assertEquals(Optional.of(VentanaAlerta.UN_DIA),
                VentanaAlerta.ventanaPara(HOY.plusDays(1), HOY));
    }

    @Test
    void venceEnTresDiasEsTresDias() {
        assertEquals(Optional.of(VentanaAlerta.TRES_DIAS),
                VentanaAlerta.ventanaPara(HOY.plusDays(3), HOY));
    }

    @Test
    void recuperacionTrasCaidaFaltanDosDiasSigueSiendoTresDias() {
        // El proceso estuvo apagado el día del aviso de 3 días: al
        // volver faltan 2 y el aviso anticipado sale igual (el mensaje
        // dirá «en 2 días» por textoCuando).
        assertEquals(Optional.of(VentanaAlerta.TRES_DIAS),
                VentanaAlerta.ventanaPara(HOY.plusDays(2), HOY));
        assertEquals("en 2 días", VentanaAlerta.textoCuando(2));
    }

    @Test
    void masDeTresDiasTodaviaNoAlerta() {
        assertTrue(VentanaAlerta.ventanaPara(HOY.plusDays(4), HOY).isEmpty());
        assertTrue(VentanaAlerta.ventanaPara(HOY.plusDays(30), HOY).isEmpty());
    }

    @Test
    void agendaPasadaNoAlerta() {
        assertTrue(VentanaAlerta.ventanaPara(HOY.minusDays(1), HOY).isEmpty());
    }

    @Test
    void cruceDeMesYDeAno() {
        LocalDate finDeAno = LocalDate.of(2026, 12, 30);
        assertEquals(Optional.of(VentanaAlerta.TRES_DIAS),
                VentanaAlerta.ventanaPara(LocalDate.of(2027, 1, 2), finDeAno));
        assertEquals(Optional.of(VentanaAlerta.UN_DIA),
                VentanaAlerta.ventanaPara(LocalDate.of(2026, 12, 31), finDeAno));
    }

    @Test
    void textoCuando() {
        assertEquals("hoy", VentanaAlerta.textoCuando(0));
        assertEquals("mañana", VentanaAlerta.textoCuando(1));
        assertEquals("en 3 días", VentanaAlerta.textoCuando(3));
    }

    @Test
    void diasRestantes() {
        assertEquals(3, VentanaAlerta.diasRestantes(HOY.plusDays(3), HOY));
        assertEquals(0, VentanaAlerta.diasRestantes(HOY, HOY));
        assertEquals(-1, VentanaAlerta.diasRestantes(HOY.minusDays(1), HOY));
    }
}
