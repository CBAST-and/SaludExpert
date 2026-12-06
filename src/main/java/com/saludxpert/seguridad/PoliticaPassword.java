package com.saludxpert.seguridad;

import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.ValidacionException;
import java.util.Locale;
import java.util.Set;

/**
 * Reglas para contraseñas nuevas. La v1 solo exigía que no estuviera vacía.
 * Para cambiar una regla basta con editar esta clase.
 */
public final class PoliticaPassword {

    public static final int LONGITUD_MINIMA = 10;
    /** Tope razonable: Argon2 no tiene el límite de 72 bytes de BCrypt, pero una clave enorme solo sirve para abusar. */
    public static final int LONGITUD_MAXIMA = 128;

    private static final Set<String> COMUNES = Set.of(
            "1234567890", "contraseña1", "contrasena1", "contraseña123", "contrasena123", "password123",
            "password1234", "qwerty12345", "saludxpert1", "saludxpert123", "admin12345", "administrador1",
            "abc1234567", "1q2w3e4r5t", "iloveyou123", "bienvenido1", "bienvenida1", "123456789a",
            "a123456789", "pass123456", "clave12345", "12345678910");

    private PoliticaPassword() {
    }

    /** @throws ValidacionException con un mensaje que explica qué falta */
    public static void validar(final String password, final Correo correo) {
        if (password == null || password.isBlank()) {
            throw new ValidacionException("La contraseña es obligatoria.");
        }
        if (password.codePointCount(0, password.length()) < LONGITUD_MINIMA) {
            throw new ValidacionException("La contraseña debe tener al menos " + LONGITUD_MINIMA + " caracteres.");
        }
        if (password.codePointCount(0, password.length()) > LONGITUD_MAXIMA) {
            throw new ValidacionException("La contraseña es demasiado larga (máximo " + LONGITUD_MAXIMA + " caracteres).");
        }
        if (password.chars().noneMatch(Character::isLetter) || password.chars().noneMatch(Character::isDigit)) {
            throw new ValidacionException("La contraseña debe combinar letras y números.");
        }
        final String minusculas = password.toLowerCase(Locale.ROOT);
        if (COMUNES.contains(minusculas)) {
            throw new ValidacionException("Esa contraseña es demasiado común. Elige otra.");
        }
        if (correo != null) {
            final String usuario = correo.valor().substring(0, correo.valor().indexOf('@'));
            if (usuario.length() >= 4 && minusculas.contains(usuario)) {
                throw new ValidacionException("La contraseña no puede contener tu correo.");
            }
        }
    }
}
