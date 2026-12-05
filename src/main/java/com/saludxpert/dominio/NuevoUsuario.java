package com.saludxpert.dominio;

import java.util.Objects;

/** Datos para crear una cuenta. */
public record NuevoUsuario(Correo correo, PasswordHash passwordHash, Rol rol, boolean debeCambiarPassword) {

    public NuevoUsuario {
        Objects.requireNonNull(correo, "correo");
        Objects.requireNonNull(passwordHash, "passwordHash");
        Objects.requireNonNull(rol, "rol");
    }
}
