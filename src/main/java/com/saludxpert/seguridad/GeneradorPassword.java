package com.saludxpert.seguridad;

import java.security.SecureRandom;

/**
 * Genera contraseñas temporales aleatorias. Reemplaza a la v1, donde la contraseña
 * inicial de cada recepcionista era su número de teléfono.
 */
public final class GeneradorPassword {

    public static final int LONGITUD = 12;

    // Sin caracteres que se confunden al leerlos (0/O, 1/l/I).
    private static final String MAYUSCULAS = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String MINUSCULAS = "abcdefghijkmnopqrstuvwxyz";
    private static final String DIGITOS = "23456789";
    private static final String TODOS = MAYUSCULAS + MINUSCULAS + DIGITOS;

    private static final SecureRandom ALEATORIO = new SecureRandom();

    private GeneradorPassword() {
    }

    /** Contraseña de {@value #LONGITUD} caracteres con mayúscula, minúscula y número. */
    public static String temporal() {
        final char[] caracteres = new char[LONGITUD];
        caracteres[0] = tomar(MAYUSCULAS);
        caracteres[1] = tomar(MINUSCULAS);
        caracteres[2] = tomar(DIGITOS);
        for (int i = 3; i < LONGITUD; i++) {
            caracteres[i] = tomar(TODOS);
        }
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
