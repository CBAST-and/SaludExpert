package com.saludxpert.servicios;

import java.time.Duration;

/** Cuántos intentos fallidos se toleran y cuánto dura el bloqueo. */
public record PoliticaBloqueo(int maxIntentos, Duration duracion) {

    public static final PoliticaBloqueo POR_DEFECTO = new PoliticaBloqueo(5, Duration.ofMinutes(15));

    public PoliticaBloqueo {
        if (maxIntentos < 1) {
            throw new IllegalArgumentException("maxIntentos debe ser al menos 1.");
        }
        if (duracion == null || duracion.isNegative() || duracion.isZero()) {
            throw new IllegalArgumentException("La duración del bloqueo debe ser positiva.");
        }
    }
}
