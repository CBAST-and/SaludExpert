package com.saludxpert.dominio;

/**
 * Role of an account. The constant name is the value stored in the database
 * ({@code usuarios.rol}).
 */
public enum Rol {
    PACIENTE("Paciente"),
    DOCTOR("Doctor"),
    RECEPCIONISTA("Recepcionista"),
    ADMIN("Administrador");

    private final String etiqueta;

    Rol(final String etiqueta) {
        this.etiqueta = etiqueta;
    }

    /** @return the Spanish label shown to users */
    public String etiqueta() {
        return etiqueta;
    }
}
