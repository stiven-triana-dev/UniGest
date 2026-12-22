package com.unigest.config;

import java.time.Clock;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

final class LimiteIntentos {
    private static final class Ventana {
        private final long fin;
        private int usados;

        private Ventana(long fin) {
            this.fin = fin;
        }
    }

    private final Map<String, Ventana> ventanas = new HashMap<>();
    private final int maximo;
    private final long duracion;
    private final Clock reloj;
    private long proximaLimpieza;

    LimiteIntentos(int maximo, Duration duracion, Clock reloj) {
        this.maximo = maximo;
        this.duracion = duracion.toMillis();
        this.reloj = reloj;
    }

    synchronized boolean tomar(String clave) {
        long ahora = reloj.millis();
        if (ahora >= proximaLimpieza) {
            ventanas.values().removeIf(v -> ahora >= v.fin);
            proximaLimpieza = ahora + 60_000;
        }
        Ventana ventana = ventanas.get(clave);
        if (ventana == null || ahora >= ventana.fin) {
            ventana = new Ventana(ahora + duracion);
            ventanas.put(clave, ventana);
        }
        if (ventana.usados >= maximo) return false;
        ventana.usados++;
        return true;
    }

    synchronized void devolver(String clave) {
        Ventana ventana = ventanas.get(clave);
        if (ventana != null && ventana.usados > 0) ventana.usados--;
    }

    synchronized long segundosRestantes(String clave) {
        Ventana ventana = ventanas.get(clave);
        return ventana == null ? 1 : Math.max(1, (ventana.fin - reloj.millis() + 999) / 1000);
    }
}
