package com.saludxpert.config;

/** Configuration error with a message written to be shown to the user. */
public final class ConfigException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * @param message user-facing description
     */
    public ConfigException(final String message) {
        super(message);
    }

    /**
     * @param message user-facing description
     * @param cause   underlying error
     */
    public ConfigException(final String message, final Throwable cause) {
        super(message, cause);
    }
}
