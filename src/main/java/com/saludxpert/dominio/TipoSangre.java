package com.saludxpert.dominio;

import java.util.Arrays;

/** Tipos de sangre admitidos. Se guardan con su etiqueta (por ejemplo "O+"). */
public enum TipoSangre {
    A_POSITIVO("A+"),
    A_NEGATIVO("A-"),
    B_POSITIVO("B+"),
    B_NEGATIVO("B-"),
    AB_POSITIVO("AB+"),
    AB_NEGATIVO("AB-"),
    O_POSITIVO("O+"),
    O_NEGATIVO("O-");

    private final String etiqueta;

    TipoSangre(final String etiqueta) {
        this.etiqueta = etiqueta;
    }

    public String etiqueta() {
        return etiqueta;
    }

    public static TipoSangre desdeEtiqueta(final String etiqueta) {
        return Arrays.stream(values())
                .filter(t -> t.etiqueta.equals(etiqueta))
                .findFirst()
                .orElseThrow(() -> new ValidacionException("Tipo de sangre no válido: " + etiqueta));
    }
}
