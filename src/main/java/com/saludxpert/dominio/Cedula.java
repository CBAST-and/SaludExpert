package com.saludxpert.dominio;

/**
 * Cédula dominicana: 11 dígitos. Se acepta con guiones o espacios y se guarda
 * sin ellos. Si hay que admitir otros documentos, el cambio va solo aquí.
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

    public static Cedula de(final String texto) {
        return new Cedula(texto);
    }

    /** Formato de pantalla: 001-1234567-8. */
    public String formateada() {
        return valor.substring(0, 3) + "-" + valor.substring(3, 10) + "-" + valor.substring(10);
    }

    @Override
    public String toString() {
        return valor;
    }
}
