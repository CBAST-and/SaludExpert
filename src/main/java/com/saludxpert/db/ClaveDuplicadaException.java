package com.saludxpert.db;

/**
 * Se intentó guardar un valor que debe ser único y ya existe
 * (correo repetido, cédula repetida, franja de cita ocupada...).
 * Los servicios la traducen a un mensaje concreto para el usuario.
 */
public final class ClaveDuplicadaException extends DbException {

    private static final long serialVersionUID = 1L;

    public ClaveDuplicadaException(final Throwable cause) {
        super("Ya existe un registro con ese valor único.", cause);
    }
}
