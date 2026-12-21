package com.saludxpert.ui.vm;

import java.math.BigDecimal;
import javafx.beans.property.StringProperty;

/** Converts text typed in a form into the types the domain expects. */
final class Campos {

    private Campos() {
    }

    /**
     * @param propiedad text property bound to a field
     * @return the trimmed text, never null
     */
    static String texto(final StringProperty propiedad) {
        return propiedad.get() == null ? "" : propiedad.get().trim();
    }

    /**
     * @param texto   trimmed field text (empty means "not filled")
     * @param mensaje user-facing message if it is not an integer
     * @return the parsed integer, or null when empty
     * @throws com.saludxpert.dominio.ValidacionException if the text is not an integer
     */
    static Integer entero(final String texto, final String mensaje) {
        if (texto.isEmpty()) {
            return null;
        }
        try {
            return Integer.valueOf(texto);
        } catch (NumberFormatException e) {
            throw new com.saludxpert.dominio.ValidacionException(mensaje);
        }
    }

    /**
     * Parses a decimal accepting both "150.5" and the local decimal comma "150,5".
     *
     * @param texto   trimmed field text (empty means "not filled")
     * @param mensaje user-facing message if it is not a number
     * @return the parsed decimal, or null when empty
     * @throws com.saludxpert.dominio.ValidacionException if the text is not a number
     */
    static BigDecimal decimal(final String texto, final String mensaje) {
        if (texto.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(texto.replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new com.saludxpert.dominio.ValidacionException(mensaje);
        }
    }
}
