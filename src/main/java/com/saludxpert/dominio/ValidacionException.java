package com.saludxpert.dominio;

/** Dato inválido. El mensaje está pensado para mostrarse tal cual al usuario. */
public final class ValidacionException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ValidacionException(final String message) {
        super(message);
    }
}
