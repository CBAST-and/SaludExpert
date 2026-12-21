package com.saludxpert.db;

/**
 * A value that must be unique was about to be stored and already exists
 * (repeated email, repeated cedula, taken appointment slot...). Services
 * translate it into a concrete message for the user.
 */
public final class ClaveDuplicadaException extends DbException {

    private static final long serialVersionUID = 1L;

    /**
     * @param cause the underlying JDBC error (duplicate key)
     */
    public ClaveDuplicadaException(final Throwable cause) {
        super("Ya existe un registro con ese valor único.", cause);
    }
}
