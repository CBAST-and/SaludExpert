package com.saludxpert.dominio;

/**
 * Phone number of 10 digits (Dominican format). Accepted with dashes, spaces or
 * parentheses; stored as digits only.
 *
 * @param valor the 10 digits, without separators
 */
public record Telefono(String valor) {

    private static final int DIGITOS = 10;

    public Telefono {
        if (valor == null || valor.isBlank()) {
            throw new ValidacionException("El teléfono es obligatorio.");
        }
        valor = valor.replaceAll("[\\s().-]", "");
        if (!valor.matches("[0-9]{" + DIGITOS + "}")) {
            throw new ValidacionException("El teléfono debe tener " + DIGITOS + " dígitos.");
        }
    }

    /**
     * Creates a phone from user input; separators are removed.
     *
     * @param texto raw text, possibly with dashes, spaces or parentheses
     * @return the normalized phone
     */
    public static Telefono de(final String texto) {
        return new Telefono(texto);
    }

    /**
     * Display format: 809-555-1234.
     *
     * @return the phone grouped as 3-3-4 digits
     */
    public String formateado() {
        return valor.substring(0, 3) + "-" + valor.substring(3, 6) + "-" + valor.substring(6);
    }

    @Override
    public String toString() {
        return valor;
    }
}
