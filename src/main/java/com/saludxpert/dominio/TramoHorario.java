package com.saludxpert.dominio;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;

/**
 * One care shift of a weekday, from {@code desde} (inclusive) to {@code hasta}
 * (exclusive), with minute precision. A day may have several shifts (for
 * example, morning and afternoon). The day ends at 23:59 at the latest.
 *
 * @param dia   weekday of the shift
 * @param desde start time (inclusive)
 * @param hasta end time (exclusive), strictly after {@code desde}
 */
public record TramoHorario(DayOfWeek dia, LocalTime desde, LocalTime hasta) {

    public TramoHorario {
        Objects.requireNonNull(dia, "dia");
        Objects.requireNonNull(desde, "desde");
        Objects.requireNonNull(hasta, "hasta");
        desde = desde.truncatedTo(ChronoUnit.MINUTES);
        hasta = hasta.truncatedTo(ChronoUnit.MINUTES);
        if (!desde.isBefore(hasta)) {
            throw new ValidacionException("La hora de inicio debe ser anterior a la hora de fin.");
        }
    }

    /**
     * Whether two shifts of the same day overlap in time.
     *
     * @param otro other shift
     * @return true if they share at least one minute
     */
    public boolean solapaCon(final TramoHorario otro) {
        return dia == otro.dia && desde.isBefore(otro.hasta) && otro.desde.isBefore(hasta);
    }

    /**
     * Whether this shift fully contains another one.
     *
     * @param otro other shift
     * @return true if {@code otro} lies within this shift on the same day
     */
    public boolean contiene(final TramoHorario otro) {
        return dia == otro.dia && !otro.desde.isBefore(desde) && !otro.hasta.isAfter(hasta);
    }

    /**
     * The common part of two shifts of the same day, if any.
     *
     * @param otro other shift
     * @return the intersection, or empty if they are on different days or do not overlap
     */
    public Optional<TramoHorario> interseccion(final TramoHorario otro) {
        if (dia != otro.dia) {
            return Optional.empty();
        }
        final LocalTime inicio = desde.isAfter(otro.desde) ? desde : otro.desde;
        final LocalTime fin = hasta.isBefore(otro.hasta) ? hasta : otro.hasta;
        return inicio.isBefore(fin) ? Optional.of(new TramoHorario(dia, inicio, fin)) : Optional.empty();
    }

    /** @return length of the shift in minutes */
    public long minutos() {
        return Duration.between(desde, hasta).toMinutes();
    }
}
