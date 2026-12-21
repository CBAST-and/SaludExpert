package com.saludxpert.dominio;

/**
 * Dominican cedula: 11 digits. Accepted with dashes or spaces, stored without
 * them. If other identity documents must be supported, this is the only place
 * to change.
 *
 * @param valor the 11 digits, without separators
 */
public record Cedula(String valor) {

    private static final int DIGITOS = 11;

    public Cedula {
        if (valor == null || valor.isBlank()) {
            throw new ValidacionException("La cédula es obligatoria.");
        }
        valor = valor.replaceAll("[\\s-]", "");
        if (!valor.matches("[0-9]{" + DIGITOS + "}")) {
            throw new ValidacionException("La cédula debe tener " + DIGITOS + " dígitos.");
        }
    }

    /**
     * Creates a cedula from user input; separators are removed.
     *
     * @param texto raw text, possibly with dashes or spaces
     * @return the normalized cedula
     */
    public static Cedula de(final String texto) {
        return new Cedula(texto);
    }

    /**
     * Display format: 001-1234567-8.
     *
     * @return the cedula grouped as 3-7-1 digits
     */
    public String formateada() {
        return valor.substring(0, 3) + "-" + valor.substring(3, 10) + "-" + valor.substring(10);
    }

    @Override
    public String toString() {
        return valor;
    }
}
