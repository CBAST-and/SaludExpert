package com.saludxpert.seguridad;

import java.security.SecureRandom;

/**
 * Generates random temporary passwords. Replaces v1, where each receptionist's
 * initial password was her phone number.
 */
public final class GeneradorPassword {

    /** Length of generated passwords. */
    public static final int LONGITUD = 12;

    // Without characters that are easy to misread (0/O, 1/l/I).
    private static final String MAYUSCULAS = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String MINUSCULAS = "abcdefghijkmnopqrstuvwxyz";
    private static final String DIGITOS = "23456789";
    private static final String TODOS = MAYUSCULAS + MINUSCULAS + DIGITOS;

    private static final SecureRandom ALEATORIO = new SecureRandom();

    private GeneradorPassword() {
    }

    /**
     * Generates a temporary password.
     *
     * @return a password of {@value #LONGITUD} characters containing at least one
     *         uppercase letter, one lowercase letter and one digit
     */
    public static String temporal() {
        final char[] caracteres = new char[LONGITUD];
        caracteres[0] = tomar(MAYUSCULAS);
        caracteres[1] = tomar(MINUSCULAS);
        caracteres[2] = tomar(DIGITOS);
        for (int i = 3; i < LONGITUD; i++) {
            caracteres[i] = tomar(TODOS);
        }
        // Fisher-Yates: the guaranteed character classes end up in random positions.
        for (int i = LONGITUD - 1; i > 0; i--) {
            final int j = ALEATORIO.nextInt(i + 1);
            final char tmp = caracteres[i];
            caracteres[i] = caracteres[j];
            caracteres[j] = tmp;
        }
        return new String(caracteres);
    }

    private static char tomar(final String alfabeto) {
        return alfabeto.charAt(ALEATORIO.nextInt(alfabeto.length()));
    }
}
