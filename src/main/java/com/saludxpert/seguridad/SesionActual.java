package com.saludxpert.seguridad;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Holds the session of the person currently using the application. It is
 * thread-safe because the UI may consult it from different threads.
 */
public final class SesionActual {

    private final AtomicReference<Sesion> actual = new AtomicReference<>();

    /**
     * @param sesion the session to make current
     */
    public void iniciar(final Sesion sesion) {
        actual.set(sesion);
    }

    /** @return the current session, or empty if nobody is logged in */
    public Optional<Sesion> obtener() {
        return Optional.ofNullable(actual.get());
    }

    /**
     * @return the current session
     * @throws AccesoDenegadoException if nobody is logged in
     */
    public Sesion requerida() {
        final Sesion sesion = actual.get();
        if (sesion == null) {
            throw new AccesoDenegadoException("Debes iniciar sesión.");
        }
        return sesion;
    }

    /** Clears the current session (logout). */
    public void cerrar() {
        actual.set(null);
    }
}
