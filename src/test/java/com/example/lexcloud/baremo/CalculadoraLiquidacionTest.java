package com.example.lexcloud.baremo;

import com.example.lexcloud.entidades.Baremo_Tramo;
import com.example.lexcloud.service.CalculadoraLiquidacion;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests unitarios del cálculo de liquidación (Fase 2A-1).
 *
 * <p>Lógica pura ({@link CalculadoraLiquidacion}): no usan Spring, ni
 * base de datos, ni Testcontainers. Se ejecutan en el PC de Daniel con:
 * {@code .\gradlew.bat test --tests "com.example.lexcloud.baremo.CalculadoraLiquidacionTest"}</p>
 *
 * <p>Los tramos reproducen el baremo Civil de la V7 (ficticio):
 * [0, 10.000.000) 30% tope 2.000.000; [10.000.000, 50.000.000) 25% tope
 * 8.000.000; [50.000.000, ∞) 20% tope 20.000.000.</p>
 */
class CalculadoraLiquidacionTest {

    private static Baremo_Tramo tramo(String desde, String hasta,
                                      String porcentaje, String tope) {
        Baremo_Tramo t = new Baremo_Tramo();
        t.setDesde(new BigDecimal(desde));
        t.setHasta(hasta == null ? null : new BigDecimal(hasta));
        t.setPorcentaje(new BigDecimal(porcentaje));
        t.setTopeMaximo(tope == null ? null : new BigDecimal(tope));
        return t;
    }

    private static List<Baremo_Tramo> tramosCivil() {
        return List.of(
                tramo("0", "10000000", "30", "2000000"),
                tramo("10000000", "50000000", "25", "8000000"),
                tramo("50000000", null, "20", "20000000"));
    }

    private static BigDecimal pesos(String valor) {
        return new BigDecimal(valor);
    }

    @Test
    void tramoMedioSinTope() {
        // Ejemplo del informe: 25.000.000 * 25% = 6.250.000 < tope 8.000.000.
        CalculadoraLiquidacion.ResultadoLiquidacion r =
                CalculadoraLiquidacion.calcular(pesos("25000000"), tramosCivil());
        assertEquals(pesos("25"), r.porcentaje());
        assertEquals(pesos("6250000.00"), r.honorarioBruto());
        assertFalse(r.topeAplicado());
        assertEquals(pesos("6250000.00"), r.honorario());
    }

    @Test
    void topeRecortaElBruto() {
        // 9.000.000 * 30% = 2.700.000 > tope 2.000.000 → cobra 2.000.000.
        CalculadoraLiquidacion.ResultadoLiquidacion r =
                CalculadoraLiquidacion.calcular(pesos("9000000"), tramosCivil());
        assertEquals(pesos("30"), r.porcentaje());
        assertEquals(pesos("2700000.00"), r.honorarioBruto());
        assertTrue(r.topeAplicado());
        assertEquals(pesos("2000000.00"), r.honorario());
    }

    @Test
    void bordeExactoDelTramoPerteneceAlSiguiente() {
        // Intervalo semiabierto [desde, hasta): 10.000.000 ya es tramo 2 (25%).
        CalculadoraLiquidacion.ResultadoLiquidacion r =
                CalculadoraLiquidacion.calcular(pesos("10000000"), tramosCivil());
        assertEquals(pesos("25"), r.porcentaje());
        assertEquals(pesos("2500000.00"), r.honorario());
    }

    @Test
    void justoDebajoDelBordeSigueEnElTramoAnterior() {
        CalculadoraLiquidacion.ResultadoLiquidacion r =
                CalculadoraLiquidacion.calcular(pesos("9999999.99"), tramosCivil());
        assertEquals(pesos("30"), r.porcentaje());
        // 9.999.999,99 * 30% = 2.999.999,997 → HALF_UP 3.000.000,00 > tope.
        assertTrue(r.topeAplicado());
        assertEquals(pesos("2000000.00"), r.honorario());
    }

    @Test
    void ultimoTramoAbiertoSinLimiteSuperior() {
        CalculadoraLiquidacion.ResultadoLiquidacion r =
                CalculadoraLiquidacion.calcular(pesos("100000000"), tramosCivil());
        assertEquals(pesos("20"), r.porcentaje());
        assertEquals(pesos("20000000.00"), r.honorarioBruto());
        // Bruto exactamente igual al tope: no hay recorte (tope solo si bruto > tope).
        assertFalse(r.topeAplicado());
        assertEquals(pesos("20000000.00"), r.honorario());
    }

    @Test
    void tramoSinTopeCobraElBrutoIntegro() {
        // Baremo Familia (V7): [20.000.000, ∞) 15% sin tope.
        List<Baremo_Tramo> tramos = List.of(
                tramo("0", "20000000", "20", "3000000"),
                tramo("20000000", null, "15", null));
        CalculadoraLiquidacion.ResultadoLiquidacion r =
                CalculadoraLiquidacion.calcular(pesos("40000000"), tramos);
        assertEquals(pesos("15"), r.porcentaje());
        assertEquals(pesos("6000000.00"), r.honorario());
        assertFalse(r.topeAplicado());
    }

    @Test
    void redondeoHalfUpADosDecimales() {
        // 3.333.333,33 * 30% = 999.999,999 → 1.000.000,00.
        CalculadoraLiquidacion.ResultadoLiquidacion r =
                CalculadoraLiquidacion.calcular(pesos("3333333.33"), tramosCivil());
        assertEquals(pesos("1000000.00"), r.honorarioBruto());
    }

    @Test
    void cuantiaCeroONegativaEsError() {
        assertThrows(IllegalArgumentException.class,
                () -> CalculadoraLiquidacion.calcular(pesos("0"), tramosCivil()));
        assertThrows(IllegalArgumentException.class,
                () -> CalculadoraLiquidacion.calcular(pesos("-100"), tramosCivil()));
        assertThrows(IllegalArgumentException.class,
                () -> CalculadoraLiquidacion.calcular(null, tramosCivil()));
    }

    @Test
    void cuantiaDebajoDelPrimerTramoEsError() {
        // Primer tramo empieza en 1.000.000: 500.000 no está cubierto.
        List<Baremo_Tramo> tramos = List.of(tramo("1000000", null, "10", null));
        assertThrows(IllegalArgumentException.class,
                () -> CalculadoraLiquidacion.calcular(pesos("500000"), tramos));
    }

    @Test
    void baremoSinTramosEsErrorDeConfiguracion() {
        assertThrows(IllegalStateException.class,
                () -> CalculadoraLiquidacion.calcular(pesos("1000000"), List.of()));
    }

    @Test
    void tramosDesordenadosSeOrdenanAntesDeCalcular() {
        List<Baremo_Tramo> desordenados = List.of(
                tramo("50000000", null, "20", "20000000"),
                tramo("0", "10000000", "30", "2000000"),
                tramo("10000000", "50000000", "25", "8000000"));
        CalculadoraLiquidacion.ResultadoLiquidacion r =
                CalculadoraLiquidacion.calcular(pesos("25000000"), desordenados);
        assertEquals(pesos("25"), r.porcentaje());
        assertEquals(pesos("6250000.00"), r.honorario());
    }
}
