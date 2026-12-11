package com.example.lexcloud.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bloqueo por cuenta en el login (fusión Fase 1A, B7; portado del
 * {@code LoginAttemptService} del snapshot P0, adaptado al modelo Bearer).
 *
 * <p>Regla: 5 intentos fallidos por cuenta (correo normalizado) en 15
 * minutos; el 6º intento — aunque la clave sea correcta — responde 429
 * hasta que venza la ventana. El contador es POR CUENTA, independiente del
 * filtro por IP existente ({@link RateLimitLoginFilter}, 10/min por IP):
 * un atacante que rota IPs sigue bloqueado por cuenta, y un usuario
 * legítimo desde una IP compartida no paga los fallos de otro.</p>
 *
 * <p>Diferencia con el snapshot: allí la clave era IP + cuenta (más
 * estricta: el mismo correo desde otra IP no sumaba). Aquí la clave es
 * solo la cuenta, como pide la fusión: el bloqueo debe frenar la fuerza
 * bruta contra UNA cuenta venga de donde venga. El filtro por IP sigue
 * existiendo como capa separada y compone con este bloqueo.</p>
 *
 * <p>Implementación en memoria, mismo patrón que
 * {@link RateLimitLoginFilter}: {@link ConcurrentHashMap} de correo a
 * marcas de tiempo con ventana deslizante. Sin persistencia: un reinicio
 * del backend vacía los contadores (limitación conocida; la ventana es
 * de solo 15 minutos y el filtro por IP sigue activo). No se guarda la
 * contraseña intentada, solo marcas de tiempo.</p>
 *
 * <p>El bloqueo lo aplica {@code AuthController.login} (que ya tiene el
 * correo deserializado): comprueba {@link #estaBloqueada(String)} ANTES
 * de autenticar, registra el fallo en {@link #registrarFallo(String)}
 * cuando la autenticación falla y limpia en {@link #limpiar(String)}
 * cuando tiene éxito.</p>
 */
@Service
public class BloqueoCuentaLoginService {

    private static final Logger log = LoggerFactory.getLogger(BloqueoCuentaLoginService.class);

    /** Intentos fallidos permitidos por cuenta dentro de la ventana. */
    public static final int MAX_FALLOS = 5;

    /** Ventana deslizante en milisegundos (15 minutos). */
    public static final long VENTANA_MS = 15 * 60 * 1000L;

    /** Límite de entradas del mapa antes de una limpieza oportunista. */
    private static final int MAX_CUENTAS_RASTREADAS = 10_000;

    private final ConcurrentHashMap<String, ArrayDeque<Long>> fallosPorCuenta = new ConcurrentHashMap<>();

    /** Normaliza el identificador de cuenta: trim + minúsculas (igual que el registro). */
    public static String normalizar(String correo) {
        return correo == null ? null : correo.trim().toLowerCase();
    }

    /** Verdadero si la cuenta acumula {@link #MAX_FALLOS} fallos vigentes (bloqueada). */
    public boolean estaBloqueada(String correoNormalizado) {
        if (correoNormalizado == null) {
            return false;
        }
        ArrayDeque<Long> fallos = fallosPorCuenta.get(correoNormalizado);
        if (fallos == null) {
            return false;
        }
        synchronized (fallos) {
            podar(fallos, System.currentTimeMillis());
            return fallos.size() >= MAX_FALLOS;
        }
    }

    /** Registra un intento fallido para la cuenta (marca de tiempo actual). */
    public void registrarFallo(String correoNormalizado) {
        if (correoNormalizado == null) {
            return;
        }
        long ahora = System.currentTimeMillis();
        ArrayDeque<Long> fallos = fallosPorCuenta.computeIfAbsent(correoNormalizado, k -> new ArrayDeque<>());
        int fallosEnVentana;
        synchronized (fallos) {
            podar(fallos, ahora);
            fallos.addLast(ahora);
            fallosEnVentana = fallos.size();
        }
        log.warn("Login fallido registrado para la cuenta {} ({} fallos en ventana)",
                correoNormalizado, fallosEnVentana);
        if (fallosPorCuenta.size() > MAX_CUENTAS_RASTREADAS) {
            limpiarVacios();
        }
    }

    /** Limpia el contador de la cuenta (login exitoso: la racha se rompe). */
    public void limpiar(String correoNormalizado) {
        if (correoNormalizado != null) {
            fallosPorCuenta.remove(correoNormalizado);
        }
    }

    /**
     * Segundos hasta que el fallo más antiguo salga de la ventana (para el
     * header {@code Retry-After} del 429). 0 si la cuenta no está bloqueada.
     */
    public long segundosRestantes(String correoNormalizado) {
        if (correoNormalizado == null) {
            return 0;
        }
        ArrayDeque<Long> fallos = fallosPorCuenta.get(correoNormalizado);
        if (fallos == null) {
            return 0;
        }
        long ahora = System.currentTimeMillis();
        synchronized (fallos) {
            podar(fallos, ahora);
            if (fallos.size() < MAX_FALLOS) {
                return 0;
            }
            return Math.max(1, (VENTANA_MS - (ahora - fallos.peekFirst())) / 1000);
        }
    }

    /** Elimina las marcas fuera de la ventana (el deque queda ordenado por inserción). */
    private void podar(ArrayDeque<Long> fallos, long ahora) {
        while (!fallos.isEmpty() && ahora - fallos.peekFirst() > VENTANA_MS) {
            fallos.pollFirst();
        }
    }

    /** Elimina las entradas sin fallos vigentes (evita crecimiento sin límite del mapa). */
    private void limpiarVacios() {
        long ahora = System.currentTimeMillis();
        fallosPorCuenta.entrySet().removeIf(entrada -> {
            ArrayDeque<Long> fallos = entrada.getValue();
            synchronized (fallos) {
                podar(fallos, ahora);
                return fallos.isEmpty();
            }
        });
    }
}
