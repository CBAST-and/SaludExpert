package com.saludxpert.dominio;

/**
 * Text normalization and validation. One implementation for the whole domain, so
 * registration and profile editing apply exactly the same rules.
 */
final class Texto {

    private Texto() {
    }

    /**
     * Required text: trimmed, non-empty and within the maximum length.
     *
     * @param valor  raw text
     * @param campo  field name used in the error message
     * @param maximo maximum allowed length
     * @return the trimmed text
     * @throws ValidacionException if it is null, blank or too long
     */
    static String requerido(final String valor, final String campo, final int maximo) {
        if (valor == null || valor.isBlank()) {
            throw new ValidacionException(campo + " es obligatorio.");
        }
        final String limpio = valor.trim();
        validarLargo(limpio, campo, maximo);
        return limpio;
    }

    /**
     * Optional text: empty becomes null.
     *
     * @param valor  raw text
     * @param campo  field name used in the error message
     * @param maximo maximum allowed length
     * @return the trimmed text, or null if it was null or blank
     * @throws ValidacionException if it is too long
     */
    static String opcional(final String valor, final String campo, final int maximo) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        final String limpio = valor.trim();
        validarLargo(limpio, campo, maximo);
        return limpio;
    }

    private static void validarLargo(final String valor, final String campo, final int maximo) {
        if (valor.length() > maximo) {
            throw new ValidacionException(campo + " no puede tener más de " + maximo + " caracteres.");
        }
    }
}
