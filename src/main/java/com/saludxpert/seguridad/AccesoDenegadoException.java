package com.saludxpert.seguridad;

/** La persona no tiene permiso para esa acción. El mensaje se puede mostrar tal cual. */
public final class AccesoDenegadoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public AccesoDenegadoException(final String message) {
        super(message);
    }

    public AccesoDenegadoException() {
        this("No tienes permiso para realizar esta acción.");
    }
}
