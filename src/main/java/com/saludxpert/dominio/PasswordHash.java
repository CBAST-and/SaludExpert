package com.saludxpert.dominio;

import java.util.regex.Pattern;

/**
 * Hash BCrypt de una contraseña. El tipo existe para que una contraseña en texto
 * plano nunca pueda llegar a la base de datos por error, y para que el hash no
 * aparezca en logs: {@link #toString()} no lo muestra.
 *
 * <p>Solo se admite la revisión {@code $2a$}, que es la que genera y sabe verificar
 * jBCrypt (la misma biblioteca de la v1, así que los hashes antiguos siguen siendo
 * válidos). Un hash {@code $2b$} o {@code $2y$} dejaría la cuenta sin poder iniciar sesión.
 */
public record PasswordHash(String valor) {

    private static final Pattern BCRYPT = Pattern.compile("^\\$2a\\$\\d{2}\\$[./A-Za-z0-9]{53}$");

    public PasswordHash {
        if (valor == null || !BCRYPT.matcher(valor).matches()) {
            throw new ValidacionException("El valor guardado como contraseña no es un hash BCrypt válido.");
        }
    }

    @Override
    public String toString() {
        return "PasswordHash[****]";
    }
}
