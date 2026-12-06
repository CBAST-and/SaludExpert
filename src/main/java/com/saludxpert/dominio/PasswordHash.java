package com.saludxpert.dominio;

import java.util.regex.Pattern;

/**
 * Hash de una contraseña en formato PHC de Argon2id
 * ({@code $argon2id$v=19$m=65536,t=3,p=1$<sal>$<hash>}). El tipo existe para que una contraseña en
 * texto plano nunca pueda llegar a la base de datos por error, y para que el hash no aparezca en
 * logs: {@link #toString()} no lo muestra.
 */
public record PasswordHash(String valor) {

    private static final Pattern ARGON2ID = Pattern.compile(
            "^\\$argon2id\\$v=19\\$m=\\d{1,7},t=\\d{1,3},p=\\d{1,3}\\$[A-Za-z0-9+/]{11,86}\\$[A-Za-z0-9+/]{22,172}$");

    public PasswordHash {
        if (valor == null || !ARGON2ID.matcher(valor).matches()) {
            throw new ValidacionException("El valor guardado como contraseña no es un hash Argon2id válido.");
        }
    }

    @Override
    public String toString() {
        return "PasswordHash[****]";
    }
}
