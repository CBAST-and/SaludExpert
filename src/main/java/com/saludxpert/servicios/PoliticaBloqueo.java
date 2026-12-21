package com.saludxpert.servicios;

import java.time.Duration;

/**
 * How many failed attempts are tolerated and how long the lock lasts.
 *
 * @param maxIntentos failed attempts before locking
 * @param duracion    how long the lock lasts
 */
public record PoliticaBloqueo(int maxIntentos, Duration duracion) {

    /** Production policy: 5 attempts, 15-minute lock. */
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
