package com.saludxpert.dominio;

/**
 * Gender as offered by the original form. The constant names are the values
 * stored in the database.
 */
public enum Genero {
    FEMENINO("Femenino"),
    MASCULINO("Masculino");

    private final String etiqueta;

    Genero(final String etiqueta) {
        this.etiqueta = etiqueta;
    }

    /** @return the Spanish label shown to users */
    public String etiqueta() {
        return etiqueta;
    }
}
