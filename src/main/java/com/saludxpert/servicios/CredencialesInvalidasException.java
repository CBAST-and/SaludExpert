package com.saludxpert.servicios;

/**
 * El correo o la contraseña no sirven. El mensaje es siempre el mismo, exista o no el correo,
 * para no revelar qué correos están registrados.
 */
public final class CredencialesInvalidasException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public CredencialesInvalidasException() {
        super("Correo o contraseña incorrectos.");
    }
}
