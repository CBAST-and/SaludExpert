package com.saludxpert.dominio;

/** Género tal como lo ofrecía el formulario original. */
public enum Genero {
    FEMENINO("Femenino"),
    MASCULINO("Masculino");

    private final String etiqueta;

    Genero(final String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }
}
