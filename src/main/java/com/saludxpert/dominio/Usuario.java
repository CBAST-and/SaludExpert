package com.saludxpert.dominio;

import java.time.LocalDateTime;

/** Cuenta de acceso al sistema. Los perfiles (paciente, doctor...) cuelgan de ella. */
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

    public boolean estaBloqueado(final LocalDateTime ahora) {
        return bloqueadoHasta != null && bloqueadoHasta.isAfter(ahora);
    }
}
