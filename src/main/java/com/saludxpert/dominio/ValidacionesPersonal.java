package com.saludxpert.dominio;

import java.time.LocalDate;
import java.time.Period;

/** Reglas compartidas de los datos del personal (doctores y recepcionistas). */
final class ValidacionesPersonal {

    private static final LocalDate FECHA_MINIMA = LocalDate.of(1900, 1, 1);
    private static final int EDAD_MINIMA = 18;
    private static final int EDAD_MAXIMA = 120;

    private ValidacionesPersonal() {
    }

    /**
     * Valida la fecha de nacimiento (opcional). Se guarda la fecha, no la edad, para que el dato
     * no envejezca; la edad se calcula cuando se necesita.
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
