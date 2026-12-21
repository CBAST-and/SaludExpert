package com.saludxpert.servicios;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * The account is locked after too many failed attempts. It is only thrown when
 * the typed password is correct; someone who does not know it gets the generic
 * invalid-credentials message instead.
 */
public final class CuentaBloqueadaException extends RuntimeException {

    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final LocalDateTime hasta;

    /**
     * @param hasta moment when the lock expires
     */
    public CuentaBloqueadaException(final LocalDateTime hasta) {
        super("La cuenta está bloqueada temporalmente por demasiados intentos. Intenta de nuevo a las "
                + hasta.format(HORA) + ".");
        this.hasta = hasta;
    }

    /** @return moment when the lock expires */
    public LocalDateTime hasta() {
        return hasta;
    }
}
