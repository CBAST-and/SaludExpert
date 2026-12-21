package com.saludxpert.dominio;

import java.util.Objects;

/**
 * Data to create an account.
 *
 * @param correo               unique email (login identifier)
 * @param passwordHash         Argon2id hash of the password; never the plain text
 * @param rol                  role granted to the account
 * @param debeCambiarPassword  true for temporary passwords that must be changed on first login
 */
public record NuevoUsuario(Correo correo, PasswordHash passwordHash, Rol rol, boolean debeCambiarPassword) {

    public NuevoUsuario {
        Objects.requireNonNull(correo, "correo");
        Objects.requireNonNull(passwordHash, "passwordHash");
        Objects.requireNonNull(rol, "rol");
    }
}
