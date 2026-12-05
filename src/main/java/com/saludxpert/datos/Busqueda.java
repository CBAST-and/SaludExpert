package com.saludxpert.datos;

/** Prepara texto de búsqueda para usarlo en un LIKE sin que % o _ funcionen como comodines. */
final class Busqueda {

    /** Carácter de escape; en las consultas se usa con ESCAPE '|'. */
    static final char ESCAPE = '|';

    private Busqueda() {
    }

    static String contiene(final String texto) {
        final String limpio = texto == null ? "" : texto.trim();
        final String escapado = limpio
                .replace("|", "||")
                .replace("%", "|%")
                .replace("_", "|_");
        return "%" + escapado + "%";
    }
}
