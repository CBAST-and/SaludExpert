package com.saludxpert.servicios;

import com.saludxpert.dominio.Usuario;

/**
 * Result of creating a staff account. The temporary password is shown once to
 * the administrator and stored nowhere; whoever receives it must change it on
 * first login.
 *
 * @param <T>              profile type (doctor or receptionist)
 * @param perfil           the created profile
 * @param cuenta           the created account
 * @param passwordTemporal one-time temporary password
 */
public record CuentaCreada<T>(T perfil, Usuario cuenta, String passwordTemporal) {

    /** @return a representation that never prints the temporary password */
    @Override
    public String toString() {
        return "CuentaCreada[cuenta=" + cuenta.id() + ", passwordTemporal=****]";
    }
}
