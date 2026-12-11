package com.example.lexcloud.service;

import com.example.lexcloud.entidades.Baremo_Tramo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Lógica pura del cálculo de liquidación (Fase 2A-1).
 *
 * <p>Sin Spring ni base de datos: recibe la cuantía y los tramos ya
 * ordenados y devuelve el resultado. Es la única pieza con tests
 * unitarios ejecutables sin Postgres (ver
 * {@code CalculadoraLiquidacionTest}).</p>
 *
 * <p><b>Fórmula (acuerdo por tramos, NO progresivo):</b> se aplica UN SOLO
 * tramo, el que contiene a la cuantía, con intervalo semiabierto
 * {@code [desde, hasta)} (una cuantía igual a {@code hasta} cae en el
 * tramo siguiente; {@code hasta == null} es el tramo final abierto):</p>
 * <pre>
 *   honorarioBruto = cuantía * porcentaje / 100   (escala 2, HALF_UP)
 *   honorario      = min(honorarioBruto, topeMaximo) si hay tope, si no honorarioBruto
 *   topeAplicado   = topeMaximo != null &amp;&amp; honorarioBruto &gt; topeMaximo
 * </pre>
 *
 * <p><b>Ejemplo (baremo Civil de la V7, ficticio):</b> cuantía
 * $25.000.000 → tramo [10.000.000, 50.000.000), 25%:
 * honorarioBruto = 25.000.000 * 25 / 100 = $6.250.000; tope $8.000.000
 * no aplica → honorario = <b>$6.250.000</b>. Con cuantía $9.000.000 →
 * tramo [0, 10.000.000), 30%: bruto $2.700.000, tope $2.000.000 →
 * honorario = <b>$2.000.000</b> (tope aplicado).</p>
 */
public final class CalculadoraLiquidacion {

    private CalculadoraLiquidacion() {
    }

    /** Resultado del cálculo para un caso y una cuantía dados. */
    public record ResultadoLiquidacion(
            Baremo_Tramo tramo,
            BigDecimal porcentaje,
            BigDecimal honorarioBruto,
            BigDecimal topeMaximo,
            boolean topeAplicado,
            BigDecimal honorario) {
    }

    /**
     * Calcula la liquidación de una cuantía contra los tramos de un baremo.
     *
     * @param cuantia cuantía del caso en COP; debe ser mayor que cero.
     * @param tramos  tramos del baremo (se ordenan por {@code desde} aquí
     *                mismo; la lista vacía o nula es error de configuración).
     * @return el tramo aplicado, el porcentaje visible, el bruto, el tope
     *         y el honorario final.
     * @throws IllegalArgumentException si la cuantía es nula, menor o igual
     *         que cero, o si ningún tramo la cubre (p. ej. cuantía por
     *         debajo del primer {@code desde}) → 400 por
     *         {@code GlobalExceptionHandler}.
     * @throws IllegalStateException si el baremo no tiene tramos
     *         (configuración incompleta) → 409 por
     *         {@code GlobalExceptionHandler}.
     */
    public static ResultadoLiquidacion calcular(BigDecimal cuantia, List<Baremo_Tramo> tramos) {
        if (cuantia == null || cuantia.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("La cuantía debe ser mayor que cero.");
        }
        if (tramos == null || tramos.isEmpty()) {
            throw new IllegalStateException("El baremo no tiene tramos configurados.");
        }
        List<Baremo_Tramo> ordenados = tramos.stream()
                .sorted((a, b) -> a.getDesde().compareTo(b.getDesde()))
                .toList();
        Baremo_Tramo tramo = ordenados.stream()
                .filter(t -> cuantia.compareTo(t.getDesde()) >= 0
                        && (t.getHasta() == null || cuantia.compareTo(t.getHasta()) < 0))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "La cuantía no está cubierta por ningún tramo del baremo."));
        BigDecimal honorarioBruto = cuantia.multiply(tramo.getPorcentaje())
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        BigDecimal tope = tramo.getTopeMaximo();
        boolean topeAplicado = tope != null && honorarioBruto.compareTo(tope) > 0;
        BigDecimal honorario = topeAplicado ? tope : honorarioBruto;
        return new ResultadoLiquidacion(tramo, tramo.getPorcentaje(),
                honorarioBruto, tope, topeAplicado, honorario);
    }
}
