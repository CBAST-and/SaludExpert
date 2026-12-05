package com.saludxpert.dominio;

/** Rol de una cuenta. El nombre de la constante es el valor guardado en la base de datos. */
public enum Rol {
    PACIENTE("Paciente"),
    DOCTOR("Doctor"),
    RECEPCIONISTA("Recepcionista"),
    ADMIN("Administrador");

    private final String etiqueta;

    Rol(final String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }
}
