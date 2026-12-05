package com.saludxpert.dominio;

import java.util.regex.Pattern;

/**
 * Hash BCrypt de una contraseña. El tipo existe para que una contraseña en texto
 * plano nunca pueda llegar a la base de datos por error, y para que el hash no
 * aparezca en logs: {@link #toString()} no lo muestra.
 */
public record PasswordHash(String valor) {

    private static final Pattern BCRYPT = Pattern.compile("^\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}$");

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
