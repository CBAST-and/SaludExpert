package com.saludxpert.seguridad;

/** The person has no permission for that action. The message can be shown as-is. */
public final class AccesoDenegadoException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * @param message user-facing explanation
     */
    public AccesoDenegadoException(final String message) {
        super(message);
    }

    /** Creates the exception with the generic "no permission" message. */
    public AccesoDenegadoException() {
        this("No tienes permiso para realizar esta acción.");
    }
}
