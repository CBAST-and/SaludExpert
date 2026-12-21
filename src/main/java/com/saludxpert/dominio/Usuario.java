package com.saludxpert.dominio;

import java.time.LocalDateTime;

/**
 * Account used to log in. Profiles (patient, doctor...) hang from it.
 *
 * @param id                   account id
 * @param correo               unique email (login identifier)
 * @param passwordHash         Argon2id hash of the password
 * @param rol                  role that grants permissions
 * @param activo               false for deactivated accounts (never deleted)
 * @param debeCambiarPassword  true while a temporary password must be changed
 * @param intentosFallidos     consecutive failed login attempts
 * @param bloqueadoHasta       end of the lockout, or null if not locked
 * @param ultimoAcceso         last successful login, or null
 * @param creadoEn             account creation timestamp
 */
public record Usuario(
        long id,
        Correo correo,
        PasswordHash passwordHash,
        Rol rol,
        boolean activo,
        boolean debeCambiarPassword,
        int intentosFallidos,
        LocalDateTime bloqueadoHasta,
        LocalDateTime ultimoAcceso,
        LocalDateTime creadoEn) {

    /**
     * Whether the account is still locked at the given moment.
     *
     * @param ahora current time (supplied so callers share one clock)
     * @return true if a lockout is set and has not expired
     */
    public boolean estaBloqueado(final LocalDateTime ahora) {
        return bloqueadoHasta != null && bloqueadoHasta.isAfter(ahora);
    }
}
