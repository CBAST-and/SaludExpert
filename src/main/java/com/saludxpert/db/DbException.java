package com.saludxpert.db;

/** Database access error with a message written for the user. */
public class DbException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * @param message user-facing description
     * @param cause   underlying error, or null
     */
    public DbException(final String message, final Throwable cause) {
        super(message, cause);
    }
}
