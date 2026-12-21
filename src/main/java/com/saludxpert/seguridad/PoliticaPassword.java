package com.saludxpert.seguridad;

import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.ValidacionException;
import java.util.Locale;
import java.util.Set;

/**
 * Rules for new passwords. v1 only required that they were not empty. To change
 * a rule, edit this class.
 */
public final class PoliticaPassword {

    /** Minimum length in code points. */
    public static final int LONGITUD_MINIMA = 10;
    /** Reasonable cap: Argon2 lacks BCrypt's 72-byte limit, but a huge key only enables abuse. */
    public static final int LONGITUD_MAXIMA = 128;

    private static final Set<String> COMUNES = Set.of(
            "1234567890", "contraseña1", "contrasena1", "contraseña123", "contrasena123", "password123",
            "password1234", "qwerty12345", "saludxpert1", "saludxpert123", "admin12345", "administrador1",
            "abc1234567", "1q2w3e4r5t", "iloveyou123", "bienvenido1", "bienvenida1", "123456789a",
            "a123456789", "pass123456", "clave12345", "12345678910");

    private PoliticaPassword() {
    }

    /**
     * Validates a new password.
     *
     * @param password plain-text password
     * @param correo   owner's email, or null to skip the email check
     * @throws ValidacionException with a message explaining what is missing
     */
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
