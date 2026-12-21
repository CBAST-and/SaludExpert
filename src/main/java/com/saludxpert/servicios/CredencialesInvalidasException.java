package com.saludxpert.servicios;

/**
 * The email or the password is not valid. The message is always the same,
 * whether or not the email exists, so registered emails are not revealed.
 */
public final class CredencialesInvalidasException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** Creates the exception with the generic credentials message. */
    public CredencialesInvalidasException() {
        super("Correo o contraseña incorrectos.");
    }
}
