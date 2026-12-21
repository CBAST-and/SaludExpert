package com.saludxpert.dominio;

/**
 * Invalid data. The message is written to be shown to the user as-is, so it is
 * in Spanish like the rest of the product vocabulary.
 */
public final class ValidacionException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * @param message user-facing explanation of what is wrong
     */
    public ValidacionException(final String message) {
        super(message);
    }
}
