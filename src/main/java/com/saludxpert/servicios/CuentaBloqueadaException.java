package com.saludxpert.servicios;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * La cuenta está bloqueada por demasiados intentos fallidos. Solo se lanza cuando la contraseña
 * escrita es la correcta; quien no la sabe recibe el mensaje genérico de credenciales inválidas.
 */
public final class CuentaBloqueadaException extends RuntimeException {

    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final LocalDateTime hasta;

    public CuentaBloqueadaException(final LocalDateTime hasta) {
        super("La cuenta está bloqueada temporalmente por demasiados intentos. Intenta de nuevo a las "
                + hasta.format(HORA) + ".");
        this.hasta = hasta;
    }

    public LocalDateTime hasta() {
        return hasta;
    }
}
