package com.example.lexcloud.flujos;

import com.example.lexcloud.entidades.TipoTermino;
import com.example.lexcloud.service.CalculadorPlazos;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests unitarios del motor puro de plazos (flujos por rama, fase 1).
 * Sin Spring ni base de datos. Se ejecutan en el PC de Daniel con:
 * {@code .\gradlew.bat test --tests "com.example.lexcloud.flujos.CalculadorPlazosTest"}
 *
 * <p>Los festivos esperados 2026-2028 son los del calendario colombiano
 * (Ley 51/1983): fijos, trasladados al lunes y de Pascua (Pascua
 * 2026-04-05, 2027-03-28, 2028-04-16).</p>
 */
class CalculadorPlazosTest {

    private static LocalDate f(String iso) {
        return LocalDate.parse(iso);
    }

    // ------------------------------------------------------------------
    // Festivos por regla
    // ------------------------------------------------------------------

    @Test
    void festivos2026() {
        assertEquals(Set.of(
                f("2026-01-01"), f("2026-01-12"), f("2026-03-23"),
                f("2026-04-02"), f("2026-04-03"), f("2026-05-01"),
                f("2026-05-18"), f("2026-06-08"), f("2026-06-15"),
                f("2026-06-29"), f("2026-07-20"), f("2026-08-07"),
                f("2026-08-17"), f("2026-10-12"), f("2026-11-02"),
                f("2026-11-16"), f("2026-12-08"), f("2026-12-25")),
                CalculadorPlazos.festivos(2026));
    }

    @Test
    void festivos2027() {
        assertEquals(Set.of(
                f("2027-01-01"), f("2027-01-11"), f("2027-03-22"),
                f("2027-03-25"), f("2027-03-26"), f("2027-05-01"),
                f("2027-05-10"), f("2027-05-31"), f("2027-06-07"),
                f("2027-07-05"), f("2027-07-20"), f("2027-08-07"),
                f("2027-08-16"), f("2027-10-18"), f("2027-11-01"),
                f("2027-11-15"), f("2027-12-08"), f("2027-12-25")),
                CalculadorPlazos.festivos(2027));
    }

    @Test
    void festivos2028Bisiesto() {
        assertEquals(Set.of(
                f("2028-01-01"), f("2028-01-10"), f("2028-03-20"),
                f("2028-04-13"), f("2028-04-14"), f("2028-05-01"),
                f("2028-05-29"), f("2028-06-19"), f("2028-06-26"),
                f("2028-07-03"), f("2028-07-20"), f("2028-08-07"),
                f("2028-08-21"), f("2028-10-16"), f("2028-11-06"),
                f("2028-11-13"), f("2028-12-08"), f("2028-12-25")),
                CalculadorPlazos.festivos(2028));
    }

    @Test
    void pascuaYTraslados() {
        assertEquals(f("2026-04-05"), CalculadorPlazos.domingoDePascua(2026));
        assertEquals(f("2027-03-28"), CalculadorPlazos.domingoDePascua(2027));
        assertEquals(f("2028-04-16"), CalculadorPlazos.domingoDePascua(2028));
        // Reyes 2026-01-06 (martes) se traslada al lunes 2026-01-12:
        // el 6 es hábil y el 12 festivo.
        assertFalse(CalculadorPlazos.esFestivo(f("2026-01-06")));
        assertTrue(CalculadorPlazos.esFestivo(f("2026-01-12")));
        // San Pedro 2026-06-29 ya es lunes: no se mueve.
        assertTrue(CalculadorPlazos.esFestivo(f("2026-06-29")));
        // Fijos no se trasladan: 20-jul-2026 es lunes, 7-ago-2026 viernes.
        assertTrue(CalculadorPlazos.esFestivo(f("2026-08-07")));
        assertFalse(CalculadorPlazos.esFestivo(f("2026-08-10")));
    }

    // ------------------------------------------------------------------
    // Vacancia y días hábiles
    // ------------------------------------------------------------------

    @Test
    void vacanciaNavidadYSemanaSanta() {
        assertTrue(CalculadorPlazos.esVacancia(f("2026-12-20")));
        assertTrue(CalculadorPlazos.esVacancia(f("2026-12-31")));
        assertTrue(CalculadorPlazos.esVacancia(f("2027-01-10")));
        assertFalse(CalculadorPlazos.esVacancia(f("2026-12-19")));
        assertFalse(CalculadorPlazos.esVacancia(f("2027-01-11")));
        // Jueves/Viernes Santo 2026 en vacancia; miércoles santo hábil.
        assertTrue(CalculadorPlazos.esVacancia(f("2026-04-02")));
        assertTrue(CalculadorPlazos.esVacancia(f("2026-04-03")));
        assertFalse(CalculadorPlazos.esVacancia(f("2026-04-01")));
        assertTrue(CalculadorPlazos.esHabil(f("2026-04-01"), true));
    }

    @Test
    void habilSaltaFindeFestivoYVacancia() {
        // Viernes 2026-12-18 + 1 hábil: 19-20 finde, 20-dic a 10-ene
        // vacancia, 11-ene-2027 lunes festivo (Reyes trasladado):
        // vence martes 2027-01-12.
        assertEquals(f("2027-01-12"),
                CalculadorPlazos.calcular(f("2026-12-18"), 1, TipoTermino.HABIL));
        // Sin vacancia (tutela/penal): lunes 2026-12-21.
        assertEquals(f("2026-12-21"),
                CalculadorPlazos.calcular(f("2026-12-18"), 1, TipoTermino.HABIL_SIN_VACANCIA));
    }

    @Test
    void trasladoVerbal20DiasCruzandoVacancia() {
        // Notificado lunes 2026-12-14: hábiles 15,16,17,18 (4), vacancia
        // hasta 10-ene, 11-ene festivo, y del 12-ene cuentan 16 más:
        // 12,13,14,15,18,19,20,21,22,25,26,27,28,29-ene, 1,2-feb.
        assertEquals(f("2027-02-02"),
                CalculadorPlazos.calcular(f("2026-12-14"), 20, TipoTermino.HABIL));
        // El mismo traslado sin descontar vacancia vencería 2027-01-14:
        // la diferencia es exactamente la vacancia + festivos.
        assertEquals(f("2027-01-14"),
                CalculadorPlazos.calcular(f("2026-12-14"), 20, TipoTermino.HABIL_SIN_VACANCIA));
    }

    @Test
    void trasladoVerbal20DiasSinVacanciaDePorMedio() {
        // Notificado lunes 2026-06-01: salta Corpus (8-jun), Sagrado
        // Corazón (15-jun) y San Pedro (29-jun) y los fines de semana.
        assertEquals(f("2026-07-02"),
                CalculadorPlazos.calcular(f("2026-06-01"), 20, TipoTermino.HABIL));
    }

    @Test
    void semanaSantaSaltaJuevesYViernesSanto() {
        // Miércoles santo 2026-04-01 + 3 hábiles: jue/vie santos y finde
        // se saltan; cuentan lun 6, mar 7, mié 8 de abril.
        assertEquals(f("2026-04-08"),
                CalculadorPlazos.calcular(f("2026-04-01"), 3, TipoTermino.HABIL));
        assertEquals(f("2026-04-08"),
                CalculadorPlazos.calcular(f("2026-04-01"), 3, TipoTermino.HABIL_SIN_VACANCIA));
    }

    @Test
    void tutela10DiasSinVacanciaEnNavidad() {
        // Radicada viernes 2026-12-18: el fallo (10 días, Decreto 2591
        // art. 29) corre en vacancia: cuentan 21,22,23,24,28,29,30,31
        // dic, 4 y 5 ene (25-dic y 1-ene festivos).
        assertEquals(f("2027-01-05"),
                CalculadorPlazos.calcular(f("2026-12-18"), 10, TipoTermino.HABIL_SIN_VACANCIA));
        // Con vacancia daría 2027-01-25: por eso tutela NO usa HABIL.
        assertEquals(f("2027-01-25"),
                CalculadorPlazos.calcular(f("2026-12-18"), 10, TipoTermino.HABIL));
    }

    @Test
    void conteoDesdeElDiaSiguiente() {
        // Evento en día hábil: 1 día hábil vence el hábil siguiente,
        // nunca el mismo día.
        assertEquals(f("2026-06-03"),
                CalculadorPlazos.calcular(f("2026-06-02"), 1, TipoTermino.HABIL));
        // Evento en festivo/finde: igual, desde el día siguiente.
        assertEquals(f("2026-06-01"),
                CalculadorPlazos.calcular(f("2026-05-30"), 1, TipoTermino.HABIL));
        // Cantidad 0: el mismo evento, sin correr.
        assertEquals(f("2026-06-02"),
                CalculadorPlazos.calcular(f("2026-06-02"), 0, TipoTermino.HABIL));
    }

    @Test
    void vacanciaConfigurable() {
        var sinNavidad = new CalculadorPlazos.ConfiguracionVacancia(false, true);
        // Sin vacancia de navidad, 1 hábil desde 2026-12-18 = 2026-12-21.
        assertEquals(f("2026-12-21"), CalculadorPlazos.calcular(
                f("2026-12-18"), 1, TipoTermino.HABIL, sinNavidad));
    }

    // ------------------------------------------------------------------
    // Calendario, meses, años, horas
    // ------------------------------------------------------------------

    @Test
    void calendarioNoSaltaNada() {
        // Medida de protección: 30 días calendario desde los hechos,
        // aunque caiga en festivo/vacancia (2026-12-20 + 30 = 2027-01-19).
        assertEquals(f("2027-01-19"),
                CalculadorPlazos.calcular(f("2026-12-20"), 30, TipoTermino.CALENDARIO));
    }

    @Test
    void mesesMismoDiaYFinDeMes() {
        // Caducidad nulidad y restablecimiento: 4 meses desde la
        // notificación 2026-10-15 → 2027-02-15 (lunes hábil).
        assertEquals(f("2027-02-15"),
                CalculadorPlazos.calcular(f("2026-10-15"), 4, TipoTermino.MESES));
        // 31-ene + 1 mes = 28-feb-2026 (sábado) → lunes 2026-03-02.
        assertEquals(f("2026-03-02"),
                CalculadorPlazos.calcular(f("2026-01-31"), 1, TipoTermino.MESES));
        // 31-ago-2026 + 6 meses = 28-feb-2027 (domingo) → 2027-03-01.
        assertEquals(f("2027-03-01"),
                CalculadorPlazos.calcular(f("2026-08-31"), 6, TipoTermino.MESES));
        // Vence en festivo: 2026-11-08 + 1 mes = 2026-12-08 (festivo)
        // → miércoles 2026-12-09.
        assertEquals(f("2026-12-09"),
                CalculadorPlazos.calcular(f("2026-11-08"), 1, TipoTermino.MESES));
    }

    @Test
    void anosBisiestoYCorrimiento() {
        // 29-feb-2024 + 1 año = 28-feb-2025 (viernes hábil).
        assertEquals(f("2025-02-28"),
                CalculadorPlazos.calcular(f("2024-02-29"), 1, TipoTermino.ANOS));
        // 29-feb-2024 + 4 años = 29-feb-2028 (martes hábil).
        assertEquals(f("2028-02-29"),
                CalculadorPlazos.calcular(f("2024-02-29"), 4, TipoTermino.ANOS));
        // Reparación directa: 2 años desde el hecho 2026-12-18 →
        // 2028-12-18 (lunes hábil; la vacancia no lo corre).
        assertEquals(f("2028-12-18"),
                CalculadorPlazos.calcular(f("2026-12-18"), 2, TipoTermino.ANOS));
    }

    @Test
    void horasCorridas() {
        // Cumplimiento tutela 48 h desde el viernes 2026-12-18 15:00:
        // vence domingo 2026-12-20 15:00 (horas corridas, sin saltos).
        assertEquals(LocalDateTime.of(2026, 12, 20, 15, 0),
                CalculadorPlazos.calcular(
                        LocalDateTime.of(2026, 12, 18, 15, 0), 48, TipoTermino.HORAS));
        // Captura 36 h desde 2026-06-02 22:00 → 2026-06-04 10:00.
        assertEquals(LocalDateTime.of(2026, 6, 4, 10, 0),
                CalculadorPlazos.calcular(
                        LocalDateTime.of(2026, 6, 2, 22, 0), 36, TipoTermino.HORAS));
        // Sin fecha-hora no se calcula un plazo en horas.
        assertThrows(IllegalArgumentException.class, () ->
                CalculadorPlazos.calcular(f("2026-06-02"), 48, TipoTermino.HORAS));
    }

    @Test
    void fechaHoraConservaLaHoraEnTerminosDeDias() {
        assertEquals(LocalDateTime.of(2027, 1, 12, 9, 30),
                CalculadorPlazos.calcular(
                        LocalDateTime.of(2026, 12, 18, 9, 30), 1, TipoTermino.HABIL));
    }

    @Test
    void entradasInvalidas() {
        assertThrows(IllegalArgumentException.class, () ->
                CalculadorPlazos.calcular(f("2026-06-02"), -1, TipoTermino.HABIL));
        assertThrows(IllegalArgumentException.class, () ->
                CalculadorPlazos.calcular((LocalDate) null, 1, TipoTermino.HABIL));
        assertThrows(IllegalArgumentException.class, () ->
                CalculadorPlazos.calcular(f("2026-06-02"), 1, null));
    }
}
