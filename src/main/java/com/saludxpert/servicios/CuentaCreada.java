package com.saludxpert.servicios;

import com.saludxpert.dominio.Usuario;

/**
 * Resultado de crear la cuenta de una persona del personal. La contraseña temporal se muestra una
 * sola vez al administrador y no se guarda en ninguna parte; quien la recibe debe cambiarla al entrar.
 */
public record CuentaCreada<T>(T perfil, Usuario cuenta, String passwordTemporal) {

    @Override
    public String toString() {
        return "CuentaCreada[cuenta=" + cuenta.id() + ", passwordTemporal=****]";
    }
}
