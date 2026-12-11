package com.example.lexcloud.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

/**
 * Ventanas de aviso del control de alertas de vencimientos
 * (11-dic-2026). Lógica pura, sin Spring ni base de datos, igual que
 * {@link CalculadoraLiquidacion}: se prueba con tests unitarios.
 *
 * <p>Una agenda recibe hasta tres avisos: {@link #TRES_DIAS},
 * {@link #UN_DIA} y {@link #MISMO_DIA}. La ventana se calcula por días
 * de calendario entre «hoy» y la fecha de la agenda, ambos en hora de
 * Colombia (America/Bogota): quien llama resuelve «hoy» en esa zona,
 * porque el servidor corre en UTC y a las 8 p. m. de Bogotá en UTC ya
 * es el día siguiente.</p>
 *
 * <p>Recuperación tras caída: si el proceso estuvo apagado el día en
 * que tocaba una ventana, la siguiente revisión genera la ventana que
 * corresponda a los días que falten AHORA (p. ej. faltan 2 días y nunca
 * salió el aviso de 3: sale {@link #TRES_DIAS} con el mensaje diciendo
 * «en 2 días»). Solo se genera UNA ventana por revisión y agenda, la
 * más urgente aplicable: si la caída duró hasta el mismo día, sale
 * solo {@link #MISMO_DIA}, no las tres de golpe. Agendas ya pasadas
 * (días &lt; 0) no alertan.</p>
 */
public enum VentanaAlerta {

    /** Aviso anticipado: faltan 2 o 3 días (3 es lo normal; 2 es recuperación). */
    TRES_DIAS,
    /** Falta 1 día: vence mañana. */
    UN_DIA,
    /** Vence hoy. */
    MISMO_DIA;

    /** Días de anticipación del primer aviso. */
    public static final int DIAS_ANTICIPACION = 3;

    /**
     * Ventana que toca generar hoy para una agenda, si alguna.
     *
     * @param fechaAgenda fecha (día) de la agenda, hora de Colombia
     * @param hoy         día actual en America/Bogota
     * @return la ventana aplicable, o vacío si falta más de
     *         {@link #DIAS_ANTICIPACION} días o la agenda ya pasó
     */
    public static Optional<VentanaAlerta> ventanaPara(LocalDate fechaAgenda, LocalDate hoy) {
        long dias = diasRestantes(fechaAgenda, hoy);
        if (dias < 0 || dias > DIAS_ANTICIPACION) {
            return Optional.empty();
        }
        if (dias == 0) {
            return Optional.of(MISMO_DIA);
        }
        if (dias == 1) {
            return Optional.of(UN_DIA);
        }
        return Optional.of(TRES_DIAS);
    }

    /** Días de calendario entre hoy y la fecha de la agenda (negativo si ya pasó). */
    public static long diasRestantes(LocalDate fechaAgenda, LocalDate hoy) {
        return ChronoUnit.DAYS.between(hoy, fechaAgenda);
    }

    /**
     * Texto humano de cuándo vence, para título y mensaje:
     * «hoy», «mañana» o «en N días» con los días reales que faltan
     * (en recuperación el aviso TRES_DIAS puede decir «en 2 días»).
     */
    public static String textoCuando(long diasRestantes) {
        if (diasRestantes <= 0) {
            return "hoy";
        }
        if (diasRestantes == 1) {
            return "mañana";
        }
        return "en " + diasRestantes + " días";
    }
}
