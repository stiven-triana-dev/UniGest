package com.unigest.calificacion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CalculadoraNotasReglasTest {

    private static CalculadoraNotas.EvaluacionCalificada e(String nota, String porcentaje) {
        return new CalculadoraNotas.EvaluacionCalificada(
                nota == null ? null : new BigDecimal(nota),
                porcentaje == null ? null : new BigDecimal(porcentaje));
    }

    @Test
    void sinEvaluacionesNoHayDefinitiva() {
        assertThrows(IllegalArgumentException.class, () -> CalculadoraNotas.calcularDefinitiva(null));
        assertThrows(IllegalArgumentException.class, () -> CalculadoraNotas.calcularDefinitiva(List.of()));
    }

    @Test
    void unaEvaluacionVaciaSeRechaza() {
        List<CalculadoraNotas.EvaluacionCalificada> conNula = new ArrayList<>();
        conNula.add(null);
        assertThrows(IllegalArgumentException.class, () -> CalculadoraNotas.calcularDefinitiva(conNula));
        assertThrows(IllegalArgumentException.class, () -> CalculadoraNotas.calcularDefinitiva(List.of(e(null, "100"))));
        assertThrows(IllegalArgumentException.class, () -> CalculadoraNotas.calcularDefinitiva(List.of(e("4", null))));
    }

    @ParameterizedTest
    @CsvSource({"-0.01, 100", "5.01, 100", "4, 0", "4, -10", "4, 100.01"})
    void rechazaNotasYPonderacionesFueraDeRango(String nota, String porcentaje) {
        assertThrows(IllegalArgumentException.class, () -> CalculadoraNotas.calcularDefinitiva(List.of(e(nota, porcentaje))));
    }

    @Test
    void losExtremosDeLaEscalaSonValidos() {
        assertEquals(new BigDecimal("0.00"), CalculadoraNotas.calcularDefinitiva(List.of(e("0", "100"))));
        assertEquals(new BigDecimal("5.00"), CalculadoraNotas.calcularDefinitiva(List.of(e("5", "100"))));
    }

    @Test
    void ponderacionesQuePasanDeCienSeRechazan() {
        assertThrows(IllegalArgumentException.class,
                () -> CalculadoraNotas.calcularDefinitiva(List.of(e("4", "60"), e("3", "60"))));
    }

    @Test
    void redondeaADosDecimales() {
        assertEquals(new BigDecimal("3.67"),
                CalculadoraNotas.calcularDefinitiva(List.of(e("3", "33.33"), e("4", "33.33"), e("4", "33.34"))));
    }

    @Test
    void aprobarExigeLasDosNotas() {
        assertThrows(IllegalArgumentException.class, () -> CalculadoraNotas.aprobo(null, new BigDecimal("3")));
        assertThrows(IllegalArgumentException.class, () -> CalculadoraNotas.aprobo(new BigDecimal("3"), null));
    }
}
