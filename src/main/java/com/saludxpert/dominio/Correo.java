package com.saludxpert.dominio;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Normalized email address (lowercase, no spaces). The domain must contain at
 * least one dot: "user@server" is rejected, unlike in v1.
 *
 * @param valor the normalized address
 */
public record Correo(String valor) {

    private static final Pattern FORMATO =
            Pattern.compile("^[a-z0-9._%+-]+@[a-z0-9-]+(\\.[a-z0-9-]+)+$");
    private static final int MAXIMO = 150;

    public Correo {
        if (valor == null || valor.isBlank()) {
            throw new ValidacionException("El correo es obligatorio.");
        }
        valor = valor.trim().toLowerCase(Locale.ROOT);
        if (valor.length() > MAXIMO || !FORMATO.matcher(valor).matches()) {
            throw new ValidacionException("El correo no tiene un formato válido.");
        }
    }

    /**
     * Creates an email from user input (trimmed and lowercased).
     *
     * @param texto raw address
     * @return the normalized address
     */
    public static Correo de(final String texto) {
        return new Correo(texto);
    }

    @Override
    public String toString() {
        return valor;
    }
}
