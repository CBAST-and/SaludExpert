package com.saludxpert.dominio;

import java.util.regex.Pattern;

/**
 * A password hash in Argon2id PHC format
 * ({@code $argon2id$v=19$m=65536,t=3,p=1$<salt>$<hash>}). The type exists so a
 * plain-text password can never reach the database by mistake, and so the hash
 * never appears in logs: {@link #toString()} does not reveal it.
 *
 * @param valor the PHC-encoded Argon2id hash
 */
public record PasswordHash(String valor) {

    private static final Pattern ARGON2ID = Pattern.compile(
            "^\\$argon2id\\$v=19\\$m=\\d{1,7},t=\\d{1,3},p=\\d{1,3}\\$[A-Za-z0-9+/]{11,86}\\$[A-Za-z0-9+/]{22,172}$");

    public PasswordHash {
        if (valor == null || !ARGON2ID.matcher(valor).matches()) {
            throw new ValidacionException("El valor guardado como contraseña no es un hash Argon2id válido.");
        }
    }

    /** @return a masked representation; the hash is never printed */
    @Override
    public String toString() {
        return "PasswordHash[****]";
    }
}
