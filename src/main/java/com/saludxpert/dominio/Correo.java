package com.saludxpert.dominio;

import java.util.regex.Pattern;

/**
 * Dirección de correo normalizada (minúsculas, sin espacios). El dominio debe
 * tener al menos un punto: "usuario@servidor" se rechaza, a diferencia de la v1.
 */
public record Correo(String valor) {

    private static final Pattern FORMATO =
            Pattern.compile("^[a-z0-9._%+-]+@[a-z0-9-]+(\\.[a-z0-9-]+)+$");
    private static final int MAXIMO = 150;

    public Correo {
        if (valor == null || valor.isBlank()) {
            throw new ValidacionException("El correo es obligatorio.");
        }
        valor = valor.trim().toLowerCase(java.util.Locale.ROOT);
        if (valor.length() > MAXIMO || !FORMATO.matcher(valor).matches()) {
            throw new ValidacionException("El correo no tiene un formato válido.");
        }
    }

    public static Correo de(final String texto) {
        return new Correo(texto);
    }

    @Override
    public String toString() {
        return valor;
    }
}
