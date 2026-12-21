package com.saludxpert.dominio;

import java.util.Arrays;

/**
 * Accepted blood types. They are stored by label (for example "O+") in the
 * database, not by constant name.
 */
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

    /** @return the label stored in the database and shown to users */
    public String etiqueta() {
        return etiqueta;
    }

    /**
     * Resolves a blood type from its stored label.
     *
     * @param etiqueta label such as "O+"
     * @return the matching constant
     * @throws ValidacionException if no constant has that label
     */
    public static TipoSangre desdeEtiqueta(final String etiqueta) {
        return Arrays.stream(values())
                .filter(t -> t.etiqueta.equals(etiqueta))
                .findFirst()
                .orElseThrow(() -> new ValidacionException("Tipo de sangre no válido: " + etiqueta));
    }
}
