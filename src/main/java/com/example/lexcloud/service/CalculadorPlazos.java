package com.example.lexcloud.service;

import com.example.lexcloud.entidades.TipoTermino;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.TreeSet;

/**
 * Motor puro de plazos procesales colombianos (fase 1 de flujos por rama).
 * Sin Spring ni base de datos: festivos por regla (Ley 51/1983) para
 * cualquier año y vacancia judicial configurable.
 *
 * <p><b>Convención de conteo:</b> el término empieza a correr el día
 * SIGUIENTE al evento disparador y vence al final del último día contado
 * (regla general de términos en días: Ley 4/1913 art. 62, CGP art. 118;
 * caducidad CPACA art. 164 «desde el día siguiente»). Por eso
 * {@code calcular(evento, 1, CALENDARIO)} es {@code evento + 1 día} y un
 * traslado de 20 días hábiles notificado un lunes vence el vigésimo día
 * hábil contado desde el martes.</p>
 *
 * <p><b>Notificación electrónica (+2 días hábiles):</b> NO se suma aquí.
 * La fecha de notificación que guarda el caso ya es la fecha en que se
 * entiende surtida la notificación (Ley 2213/2022 arts. 6-8, CPACA
 * art. 199, Ley 2452/2025 art. 209); quien la registra aplica el +2.
 * Sumarlo también en el motor correría el vencimiento dos días tarde,
 * que es el error peligroso.</p>
 *
 * <p><b>Tipos de término:</b></p>
 * <ul>
 *   <li>{@code HABIL}: salta sábados, domingos, festivos y vacancia
 *       judicial (20 dic–10 ene y Jueves/Viernes Santo).</li>
 *   <li>{@code HABIL_SIN_VACANCIA}: salta fines de semana y festivos,
 *       pero corre en vacancia (tutela, penal con detenidos, garantías).
 *       En tutela es el cómputo conservador: el Decreto 2591 dice
 *       «días» y la práctica mayoritaria cuenta hábiles sin vacancia.</li>
 *   <li>{@code CALENDARIO}: días corridos, sin saltar nada.</li>
 *   <li>{@code MESES}/{@code ANOS}: calendario, vence el mismo día del
 *       mes/año destino (con ajuste de fin de mes de
 *       {@link LocalDate#plusMonths}: 31-ene + 1 mes = 28/29-feb); si ese
 *       día es inhábil (fin de semana o festivo) pasa al hábil
 *       siguiente (CGP art. 118). La vacancia NO corre este vencimiento:
 *       si el mismo día cae en vacancia pero es hábil entre semana, el
 *       vencimiento queda ahí (alerta conservadora; verificar si el
 *       despacho receptor está en vacancia).</li>
 *   <li>{@code HORAS}: horas corridas desde el momento del evento
 *       (36 h captura, 48 h cumplimiento de tutela). Solo tiene sentido
 *       con fecha-hora: la variante {@link LocalDate} lo rechaza.</li>
 * </ul>
 *
 * <p><b>Festivos (Ley 51/1983, «Ley Emiliani»):</b> fijos (1-ene, 1-may,
 * 20-jul, 7-ago, 8-dic, 25-dic), trasladados al lunes siguiente si no
 * caen en lunes (6-ene Reyes, 19-mar San José, 29-jun San Pedro y San
 * Pablo, 15-ago Asunción, 12-oct Día de la Raza, 1-nov Todos los Santos,
 * 11-nov Independencia de Cartagena) y de Pascua (Jueves y Viernes
 * Santo sin trasladar; Ascensión, Corpus Christi y Sagrado Corazón
 * trasladados al lunes). La Pascua se calcula con el cómputo gregoriano
 * (algoritmo de Meeus/Jones/Butcher), válido para cualquier año.</p>
 *
 * <p><b>Vacancia:</b> 20 de diciembre a 10 de enero inclusive, más
 * Jueves y Viernes Santo (que ya son festivos, así que en la práctica
 * no añaden días: lunes a miércoles de Semana Santa son hábiles
 * judiciales). Configurable con {@link ConfiguracionVacancia} por si un
 * distrito o una rama aplica otra cosa.</p>
 */
public final class CalculadorPlazos {

    private CalculadorPlazos() {
    }

    /**
     * Qué tramos de vacancia descuenta el término {@code HABIL}.
     * Por defecto ambos, que es la vacancia judicial general.
     */
    public record ConfiguracionVacancia(boolean navidad, boolean semanaSanta) {
        public static final ConfiguracionVacancia POR_DEFECTO =
                new ConfiguracionVacancia(true, true);
        public static final ConfiguracionVacancia SIN_VACANCIA =
                new ConfiguracionVacancia(false, false);
    }

    // ------------------------------------------------------------------
    // Festivos de Colombia por regla (Ley 51/1983)
    // ------------------------------------------------------------------

    /** Domingo de Pascua del año (cómputo gregoriano). */
    public static LocalDate domingoDePascua(int anio) {
        int a = anio % 19;
        int b = anio / 100;
        int c = anio % 100;
        int d = b / 4;
        int e = b % 4;
        int f = (b + 8) / 25;
        int g = (b - f + 1) / 3;
        int h = (19 * a + b - d - g + 15) % 30;
        int i = c / 4;
        int k = c % 4;
        int l = (32 + 2 * e + 2 * i - h - k) % 7;
        int m = (a + 11 * h + 22 * l) / 451;
        int mes = (h + l - 7 * m + 114) / 31;
        int dia = ((h + l - 7 * m + 114) % 31) + 1;
        return LocalDate.of(anio, mes, dia);
    }

    /** Lunes siguiente si la fecha no cae en lunes (traslado Emiliani). */
    private static LocalDate trasladarALunes(LocalDate fecha) {
        int desplazamiento = (DayOfWeek.MONDAY.getValue() - fecha.getDayOfWeek().getValue() + 7) % 7;
        return fecha.plusDays(desplazamiento);
    }

    /**
     * Festivos colombianos del año (18 fechas; en años raros dos pueden
     * coincidir y el conjunto trae menos). Ordenados.
     */
    public static Set<LocalDate> festivos(int anio) {
        LocalDate pascua = domingoDePascua(anio);
        Set<LocalDate> festivos = new TreeSet<>();
        // Fijos, no trasladables.
        festivos.add(LocalDate.of(anio, 1, 1));    // Año Nuevo
        festivos.add(LocalDate.of(anio, 5, 1));    // Día del Trabajo
        festivos.add(LocalDate.of(anio, 7, 20));   // Independencia
        festivos.add(LocalDate.of(anio, 8, 7));    // Batalla de Boyacá
        festivos.add(LocalDate.of(anio, 12, 8));   // Inmaculada Concepción
        festivos.add(LocalDate.of(anio, 12, 25));  // Navidad
        // Trasladados al lunes siguiente (Ley 51/1983).
        festivos.add(trasladarALunes(LocalDate.of(anio, 1, 6)));   // Reyes Magos
        festivos.add(trasladarALunes(LocalDate.of(anio, 3, 19)));  // San José
        festivos.add(trasladarALunes(LocalDate.of(anio, 6, 29)));  // San Pedro y San Pablo
        festivos.add(trasladarALunes(LocalDate.of(anio, 8, 15)));  // Asunción
        festivos.add(trasladarALunes(LocalDate.of(anio, 10, 12))); // Día de la Raza
        festivos.add(trasladarALunes(LocalDate.of(anio, 11, 1)));  // Todos los Santos
        festivos.add(trasladarALunes(LocalDate.of(anio, 11, 11))); // Independencia de Cartagena
        // De Pascua.
        festivos.add(pascua.minusDays(3));                        // Jueves Santo
        festivos.add(pascua.minusDays(2));                        // Viernes Santo
        festivos.add(trasladarALunes(pascua.plusDays(39)));       // Ascensión (jueves → lunes)
        festivos.add(trasladarALunes(pascua.plusDays(60)));       // Corpus Christi (jueves → lunes)
        festivos.add(trasladarALunes(pascua.plusDays(68)));       // Sagrado Corazón (viernes → lunes)
        return festivos;
    }

    public static boolean esFestivo(LocalDate fecha) {
        return festivos(fecha.getYear()).contains(fecha);
    }

    /** Vacancia judicial con la configuración por defecto. */
    public static boolean esVacancia(LocalDate fecha) {
        return esVacancia(fecha, ConfiguracionVacancia.POR_DEFECTO);
    }

    public static boolean esVacancia(LocalDate fecha, ConfiguracionVacancia config) {
        if (config == null) {
            config = ConfiguracionVacancia.POR_DEFECTO;
        }
        if (config.navidad()) {
            // 20 dic – 10 ene inclusive (cruza el año).
            if ((fecha.getMonthValue() == 12 && fecha.getDayOfMonth() >= 20)
                    || (fecha.getMonthValue() == 1 && fecha.getDayOfMonth() <= 10)) {
                return true;
            }
        }
        if (config.semanaSanta()) {
            LocalDate pascua = domingoDePascua(fecha.getYear());
            if (fecha.equals(pascua.minusDays(3)) || fecha.equals(pascua.minusDays(2))) {
                return true;
            }
        }
        return false;
    }

    /**
     * Día hábil judicial: entre semana y no festivo; con
     * {@code descontarVacancia}, tampoco en vacancia.
     */
    public static boolean esHabil(LocalDate fecha, boolean descontarVacancia) {
        return esHabil(fecha, descontarVacancia
                ? ConfiguracionVacancia.POR_DEFECTO
                : ConfiguracionVacancia.SIN_VACANCIA);
    }

    public static boolean esHabil(LocalDate fecha, ConfiguracionVacancia config) {
        DayOfWeek dia = fecha.getDayOfWeek();
        if (dia == DayOfWeek.SATURDAY || dia == DayOfWeek.SUNDAY) {
            return false;
        }
        if (esFestivo(fecha)) {
            return false;
        }
        return !esVacancia(fecha, config);
    }

    // ------------------------------------------------------------------
    // Cálculo de vencimientos
    // ------------------------------------------------------------------

    /** Vencimiento con vacancia por defecto. Ver convención en la clase. */
    public static LocalDate calcular(LocalDate evento, int cantidad, TipoTermino tipo) {
        return calcular(evento, cantidad, tipo, ConfiguracionVacancia.POR_DEFECTO);
    }

    public static LocalDate calcular(LocalDate evento, int cantidad, TipoTermino tipo,
                                     ConfiguracionVacancia config) {
        if (evento == null || tipo == null) {
            throw new IllegalArgumentException("Evento y tipo de término son obligatorios.");
        }
        if (cantidad < 0) {
            throw new IllegalArgumentException("La cantidad del plazo no puede ser negativa.");
        }
        if (config == null) {
            config = ConfiguracionVacancia.POR_DEFECTO;
        }
        return switch (tipo) {
            case HABIL -> sumarDiasHabiles(evento, cantidad, config);
            case HABIL_SIN_VACANCIA -> sumarDiasHabiles(
                    evento, cantidad, ConfiguracionVacancia.SIN_VACANCIA);
            case CALENDARIO -> evento.plusDays(cantidad);
            case MESES -> correrAlHabilSiguiente(evento.plusMonths(cantidad));
            case ANOS -> correrAlHabilSiguiente(evento.plusYears(cantidad));
            case HORAS -> throw new IllegalArgumentException(
                    "Un plazo en HORAS necesita fecha-hora: usar calcular(LocalDateTime, ...).");
        };
    }

    /**
     * Variante con fecha-hora: {@code HORAS} suma horas corridas; el
     * resto calcula la fecha de vencimiento y conserva la hora del
     * evento (quien agenda decide la hora del recordatorio).
     */
    public static LocalDateTime calcular(LocalDateTime evento, int cantidad, TipoTermino tipo) {
        return calcular(evento, cantidad, tipo, ConfiguracionVacancia.POR_DEFECTO);
    }

    public static LocalDateTime calcular(LocalDateTime evento, int cantidad, TipoTermino tipo,
                                         ConfiguracionVacancia config) {
        if (evento == null || tipo == null) {
            throw new IllegalArgumentException("Evento y tipo de término son obligatorios.");
        }
        if (cantidad < 0) {
            throw new IllegalArgumentException("La cantidad del plazo no puede ser negativa.");
        }
        if (tipo == TipoTermino.HORAS) {
            return evento.plusHours(cantidad);
        }
        return LocalDateTime.of(
                calcular(evento.toLocalDate(), cantidad, tipo, config), evento.toLocalTime());
    }

    /**
     * Suma días hábiles contando desde el día siguiente al evento.
     * Cantidad 0 devuelve el evento tal cual (sin correrlo).
     */
    public static LocalDate sumarDiasHabiles(LocalDate evento, int cantidad,
                                             ConfiguracionVacancia config) {
        if (evento == null || cantidad < 0) {
            throw new IllegalArgumentException("Evento obligatorio y cantidad no negativa.");
        }
        LocalDate fecha = evento;
        int contados = 0;
        while (contados < cantidad) {
            fecha = fecha.plusDays(1);
            if (esHabil(fecha, config)) {
                contados++;
            }
        }
        return fecha;
    }

    /**
     * Si la fecha es inhábil (fin de semana o festivo) pasa al hábil
     * siguiente. No descuenta vacancia (ver MESES/ANOS en la clase).
     */
    public static LocalDate correrAlHabilSiguiente(LocalDate fecha) {
        LocalDate resultado = fecha;
        while (!esHabil(resultado, ConfiguracionVacancia.SIN_VACANCIA)) {
            resultado = resultado.plusDays(1);
        }
        return resultado;
    }
}
