package com.saludxpert.dominio;

import java.time.LocalDate;
import java.time.Period;

/** Rules shared by staff data (doctors and receptionists). */
final class ValidacionesPersonal {

    private static final LocalDate FECHA_MINIMA = LocalDate.of(1900, 1, 1);
    private static final int EDAD_MINIMA = 18;
    private static final int EDAD_MAXIMA = 120;

    private ValidacionesPersonal() {
    }

    /**
     * Validates an optional birth date. The date is stored, not the age, so the
     * data never becomes stale; the age is derived when needed.
     *
     * @param fecha birth date, or null
     * @return the same date
     * @throws ValidacionException if it is in the future, before 1900, or does not
     *                             correspond to 18-120 years
     */
    static LocalDate fechaNacimiento(final LocalDate fecha) {
        if (fecha == null) {
            return null;
        }
        final int edad = Period.between(fecha, LocalDate.now()).getYears();
        if (fecha.isAfter(LocalDate.now()) || fecha.isBefore(FECHA_MINIMA)
                || edad < EDAD_MINIMA || edad > EDAD_MAXIMA) {
            throw new ValidacionException("La fecha de nacimiento debe corresponder a una edad entre "
                    + EDAD_MINIMA + " y " + EDAD_MAXIMA + " años.");
        }
        return fecha;
    }
}
