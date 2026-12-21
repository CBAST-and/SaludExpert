package com.saludxpert.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Rules for a patient's health data, shared by registration and profile editing
 * so both apply exactly the same limits.
 */
final class ValidacionesPaciente {

    /** Maximum length of the free-text health fields. */
    static final int TEXTO_LARGO = 5000;

    private static final int ESTATURA_MIN_CM = 30;
    private static final int ESTATURA_MAX_CM = 260;
    private static final BigDecimal PESO_MIN_LB = BigDecimal.ONE;
    private static final BigDecimal PESO_MAX_LB = BigDecimal.valueOf(700);

    private ValidacionesPaciente() {
    }

    /**
     * Validates an optional height.
     *
     * @param cm height in centimeters, or null
     * @return the same value
     * @throws ValidacionException if it is outside 30-260
     */
    static Integer estatura(final Integer cm) {
        if (cm != null && (cm < ESTATURA_MIN_CM || cm > ESTATURA_MAX_CM)) {
            throw new ValidacionException("La estatura debe estar entre " + ESTATURA_MIN_CM + " y "
                    + ESTATURA_MAX_CM + " cm.");
        }
        return cm;
    }

    /**
     * Validates an optional weight and rounds it to two decimals.
     *
     * @param lb weight in pounds, or null
     * @return the rounded weight, or null
     * @throws ValidacionException if it is outside 1-700 pounds
     */
    static BigDecimal peso(final BigDecimal lb) {
        if (lb == null) {
            return null;
        }
        final BigDecimal redondeado = lb.setScale(2, RoundingMode.HALF_UP);
        if (redondeado.compareTo(PESO_MIN_LB) < 0 || redondeado.compareTo(PESO_MAX_LB) > 0) {
            throw new ValidacionException("El peso debe estar entre 1 y 700 libras.");
        }
        return redondeado;
    }
}
