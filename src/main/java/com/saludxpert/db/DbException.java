package com.saludxpert.db;

/** Error de acceso a la base de datos con un mensaje pensado para el usuario. */
public final class DbException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DbException(final String message, final Throwable cause) {
        super(message, cause);
    }
}
