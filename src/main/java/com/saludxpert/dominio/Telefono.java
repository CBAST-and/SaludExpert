package com.saludxpert.dominio;

/** Teléfono de 10 dígitos (formato dominicano). Se acepta con guiones, espacios o paréntesis. */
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

    public static Telefono de(final String texto) {
        return new Telefono(texto);
    }

    /** Formato de pantalla: 809-555-1234. */
    public String formateado() {
        return valor.substring(0, 3) + "-" + valor.substring(3, 6) + "-" + valor.substring(6);
    }

    @Override
    public String toString() {
        return valor;
    }
}
