package com.saludxpert.datos;

/** Prepares search text for a LIKE clause so that % or _ do not act as wildcards. */
final class Busqueda {

    /** Escape character; queries use it with ESCAPE '|'. */
    static final char ESCAPE = '|';

    private Busqueda() {
    }

    /**
     * Builds a "contains" pattern, escaping the LIKE metacharacters.
     *
     * @param texto raw search text (null is treated as empty)
     * @return the pattern {@code %escaped%}
     */
    static String contiene(final String texto) {
        final String limpio = texto == null ? "" : texto.trim();
        final String escapado = limpio
                .replace("|", "||")
                .replace("%", "|%")
                .replace("_", "|_");
        return "%" + escapado + "%";
    }
}
