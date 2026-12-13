package com.saludxpert.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Reglas de los datos de salud de un paciente, compartidas por el registro y la edición del perfil. */
final class ValidacionesPaciente {

    static final int TEXTO_LARGO = 5000;

    private static final int ESTATURA_MIN_CM = 30;
    private static final int ESTATURA_MAX_CM = 260;
    private static final BigDecimal PESO_MIN_LB = BigDecimal.ONE;
    private static final BigDecimal PESO_MAX_LB = BigDecimal.valueOf(700);

    private ValidacionesPaciente() {
    }

    static Integer estatura(final Integer cm) {
        if (cm != null && (cm < ESTATURA_MIN_CM || cm > ESTATURA_MAX_CM)) {
            throw new ValidacionException("La estatura debe estar entre " + ESTATURA_MIN_CM + " y "
                    + ESTATURA_MAX_CM + " cm.");
        }
        return cm;
    }

    /** Devuelve el peso con dos decimales. */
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
