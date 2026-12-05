package com.saludxpert.seguridad;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/** Guarda la sesión de la persona que está usando la aplicación en este momento. */
public final class SesionActual {

    private final AtomicReference<Sesion> actual = new AtomicReference<>();

    public void iniciar(final Sesion sesion) {
        actual.set(sesion);
    }

    public Optional<Sesion> obtener() {
        return Optional.ofNullable(actual.get());
    }

    /** @throws AccesoDenegadoException si no hay sesión iniciada */
    public Sesion requerida() {
        final Sesion sesion = actual.get();
        if (sesion == null) {
            throw new AccesoDenegadoException("Debes iniciar sesión.");
        }
        return sesion;
    }

    public void cerrar() {
        actual.set(null);
    }
}
