package com.saludxpert.dominio;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.Objects;
import java.util.Optional;

/**
 * Un tramo de atención de un día de la semana, de {@code desde} (incluida) a {@code hasta} (excluida),
 * con precisión de minutos. Un día puede tener varios tramos (por ejemplo, mañana y tarde).
 * El día termina a más tardar a las 23:59.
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

    public boolean solapaCon(final TramoHorario otro) {
        return dia == otro.dia && desde.isBefore(otro.hasta) && otro.desde.isBefore(hasta);
    }

    public boolean contiene(final TramoHorario otro) {
        return dia == otro.dia && !otro.desde.isBefore(desde) && !otro.hasta.isAfter(hasta);
    }

    /** La parte común de dos tramos del mismo día, si la hay. */
    public Optional<TramoHorario> interseccion(final TramoHorario otro) {
        if (dia != otro.dia) {
            return Optional.empty();
        }
        final LocalTime inicio = desde.isAfter(otro.desde) ? desde : otro.desde;
        final LocalTime fin = hasta.isBefore(otro.hasta) ? hasta : otro.hasta;
        return inicio.isBefore(fin) ? Optional.of(new TramoHorario(dia, inicio, fin)) : Optional.empty();
    }

    public long minutos() {
        return Duration.between(desde, hasta).toMinutes();
    }
}
