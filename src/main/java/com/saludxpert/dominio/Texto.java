package com.saludxpert.dominio;

/** Normalización y validación de campos de texto. Una sola implementación para todo el dominio. */
final class Texto {

    private Texto() {
    }

    /** Texto obligatorio: se recorta y no puede quedar vacío ni exceder el máximo. */
    static String requerido(final String valor, final String campo, final int maximo) {
        if (valor == null || valor.isBlank()) {
            throw new ValidacionException(campo + " es obligatorio.");
        }
        final String limpio = valor.trim();
        validarLargo(limpio, campo, maximo);
        return limpio;
    }

    /** Texto opcional: vacío se convierte en null. */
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
