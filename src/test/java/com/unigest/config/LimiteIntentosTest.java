package com.unigest.config;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LimiteIntentosTest {
    private static final class Reloj extends Clock {
        private Instant ahora = Instant.parse("2026-01-01T00:00:00Z");

        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zona) { return this; }
        @Override public Instant instant() { return ahora; }
    }

    private final Reloj reloj = new Reloj();
    private final LimiteIntentos limite = new LimiteIntentos(2, Duration.ofMinutes(15), reloj);

    @Test
    void bloqueaHastaQueTerminaElTiempo() {
        assertTrue(limite.tomar("a"));
        assertTrue(limite.tomar("a"));
        assertFalse(limite.tomar("a"));
        assertTrue(limite.tomar("b"));
        assertEquals(900, limite.segundosRestantes("a"));
        reloj.ahora = reloj.ahora.plusSeconds(899);
        assertFalse(limite.tomar("a"));
        assertEquals(1, limite.segundosRestantes("a"));
        reloj.ahora = reloj.ahora.plusSeconds(1);
        assertTrue(limite.tomar("a"));
    }

    @Test
    void devolverLiberaUnIntentoSinPasarDeCero() {
        limite.devolver("a");
        assertTrue(limite.tomar("a"));
        limite.devolver("a");
        limite.devolver("a");
        assertTrue(limite.tomar("a"));
        assertTrue(limite.tomar("a"));
        assertFalse(limite.tomar("a"));
        assertEquals(1, limite.segundosRestantes("nunca"));
    }
}
