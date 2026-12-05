package com.saludxpert.servicios;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Reloj que solo avanza cuando la prueba lo ordena. */
final class RelojDePrueba extends Clock {

    private Instant ahora;

    RelojDePrueba(final Instant inicio) {
        this.ahora = inicio;
    }

    void avanzar(final Duration duracion) {
        ahora = ahora.plus(duracion);
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(final ZoneId zone) {
        return this;
    }

    @Override
    public Instant instant() {
        return ahora;
    }
}
