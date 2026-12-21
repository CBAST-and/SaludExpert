package com.saludxpert.dominio;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Computes which slots can be booked. Pure logic (no database, no clock of its
 * own): everything it needs arrives in an {@link Entrada}, which makes it
 * exactly testable.
 *
 * <p>A slot is bookable if it falls inside the doctor's effective schedule that
 * day, is not taken, the center is not closed, and the date respects the minimum
 * lead time and the maximum days ahead. The effective schedule is the center's
 * schedule or, if the doctor has their own, the common part of both. Slots are
 * generated from the start of each shift every {@code duracionFranjaMin} minutes,
 * and a slot is only offered if the whole appointment fits before the shift ends.
 */
public final class Disponibilidad {

    private static final Locale ES = Locale.forLanguageTag("es");

    private Disponibilidad() {
    }

    /**
     * Everything that influences a doctor's availability on one day.
     *
     * @param fecha                  the day being checked
     * @param configuracion          center scheduling rules (slot length, lead time...)
     * @param horarioCentro          center shifts for the WHOLE week
     * @param doctorTieneHorarioPropio if false, the doctor works the center schedule
     * @param horarioDoctor          doctor's own shifts for the WHOLE week (empty if none)
     * @param motivoCierre           reason if the center is closed that day; null if open
     * @param horasOcupadas          hours of that day with an active appointment for the doctor
     * @param ahora                  current date and time in the center's time zone
     */
    public record Entrada(
            LocalDate fecha,
            ConfiguracionCentro configuracion,
            List<TramoHorario> horarioCentro,
            boolean doctorTieneHorarioPropio,
            List<TramoHorario> horarioDoctor,
            String motivoCierre,
            Set<LocalTime> horasOcupadas,
            LocalDateTime ahora) {

        public Entrada {
            // Defensive copies: the entry stays immutable even if callers reuse their collections.
            horarioCentro = List.copyOf(horarioCentro);
            horarioDoctor = List.copyOf(horarioDoctor);
            horasOcupadas = Set.copyOf(horasOcupadas);
        }
    }

    /**
     * Shifts in which the doctor can attend that weekday, sorted.
     *
     * @param e availability input
     * @return the doctor's shifts for the day, intersected with the center's
     */
    public static List<TramoHorario> tramosEfectivos(final Entrada e) {
        final DayOfWeek dia = e.fecha().getDayOfWeek();
        final List<TramoHorario> centro = delDia(e.horarioCentro(), dia);
        if (!e.doctorTieneHorarioPropio()) {
            return centro;
        }
        final List<TramoHorario> doctor = delDia(e.horarioDoctor(), dia);
        final List<TramoHorario> comunes = new ArrayList<>();
        for (final TramoHorario c : centro) {
            for (final TramoHorario d : doctor) {
                c.interseccion(d).ifPresent(comunes::add);
            }
        }
        comunes.sort(Comparator.comparing(TramoHorario::desde));
        return comunes;
    }

    /**
     * The slots the schedule allows that day, taken or not, ignoring lead time.
     *
     * @param e availability input
     * @return slot start times, distinct and sorted
     */
    public static List<LocalTime> franjasDelHorario(final Entrada e) {
        final long paso = e.configuracion().duracionFranjaMin();
        final List<LocalTime> franjas = new ArrayList<>();
        for (final TramoHorario tramo : tramosEfectivos(e)) {
            LocalTime inicio = tramo.desde();
            // A slot is offered only if the whole appointment fits in the shift.
            while (!inicio.plusMinutes(paso).isAfter(tramo.hasta()) && inicio.plusMinutes(paso).isAfter(inicio)) {
                franjas.add(inicio);
                inicio = inicio.plusMinutes(paso);
            }
        }
        return franjas.stream().distinct().sorted().toList();
    }

    /**
     * The slots that can be booked right now.
     *
     * @param e availability input
     * @return bookable slot start times (empty if the date itself is rejected)
     */
    public static List<LocalTime> franjasLibres(final Entrada e) {
        if (motivoDeFecha(e).isPresent()) {
            return List.of();
        }
        return franjasDelHorario(e).stream()
                .filter(hora -> !e.horasOcupadas().contains(hora))
                .filter(hora -> !muyPronto(e, hora))
                .toList();
    }

    /**
     * Why that hour cannot be booked; empty if it can. The message is ready to
     * be shown to the user.
     *
     * @param e              availability input
     * @param horaSolicitada requested slot start (truncated to minutes)
     * @return a user-facing reason, or empty if the slot is bookable
     */
    public static Optional<String> motivoDeRechazo(final Entrada e, final LocalTime horaSolicitada) {
        final Optional<String> fecha = motivoDeFecha(e);
        if (fecha.isPresent()) {
            return fecha;
        }
        final LocalTime hora = horaSolicitada.truncatedTo(ChronoUnit.MINUTES);
        if (!franjasDelHorario(e).contains(hora)) {
            return Optional.of("Esa hora no corresponde a una franja de atención (cada "
                    + e.configuracion().duracionFranjaMin() + " minutos dentro del horario).");
        }
        if (e.horasOcupadas().contains(hora)) {
            return Optional.of("Esa franja ya está ocupada.");
        }
        if (muyPronto(e, hora)) {
            final LocalDateTime cuando = LocalDateTime.of(e.fecha(), hora);
            if (!cuando.isAfter(e.ahora())) {
                return Optional.of("Esa hora ya pasó.");
            }
            return Optional.of("Debes agendar con al menos " + formatoMinutos(e.configuracion().antelacionMinimaMin())
                    + " de anticipación.");
        }
        return Optional.empty();
    }

    /** Why the date cannot be booked at all (past, too far ahead, closed, no schedule); empty if it can. */
    private static Optional<String> motivoDeFecha(final Entrada e) {
        final LocalDate hoy = e.ahora().toLocalDate();
        final int maxDias = e.configuracion().diasMaxAnticipacion();
        if (e.fecha().isBefore(hoy)) {
            return Optional.of("No se pueden agendar citas en fechas pasadas.");
        }
        if (e.fecha().isAfter(hoy.plusDays(maxDias))) {
            return Optional.of("Solo se puede agendar con hasta " + maxDias + " días de anticipación.");
        }
        if (e.motivoCierre() != null) {
            return Optional.of("El centro está cerrado ese día (" + e.motivoCierre() + ").");
        }
        final DayOfWeek dia = e.fecha().getDayOfWeek();
        if (delDia(e.horarioCentro(), dia).isEmpty()) {
            return Optional.of("El centro no atiende los " + plural(nombre(dia)) + ".");
        }
        if (e.doctorTieneHorarioPropio() && delDia(e.horarioDoctor(), dia).isEmpty()) {
            return Optional.of("El doctor no atiende los " + plural(nombre(dia)) + ".");
        }
        if (tramosEfectivos(e).isEmpty()) {
            return Optional.of("El doctor no tiene horario de atención ese día dentro del horario del centro.");
        }
        return Optional.empty();
    }

    /** Whether the slot starts before the minimum lead time. */
    private static boolean muyPronto(final Entrada e, final LocalTime hora) {
        final LocalDateTime minimo = e.ahora().plusMinutes(e.configuracion().antelacionMinimaMin());
        return LocalDateTime.of(e.fecha(), hora).isBefore(minimo);
    }

    private static List<TramoHorario> delDia(final List<TramoHorario> tramos, final DayOfWeek dia) {
        return tramos.stream().filter(t -> t.dia() == dia).toList();
    }

    /**
     * Spanish name of a weekday ("lunes"), used in user-facing messages.
     *
     * @param dia weekday
     * @return the full name in Spanish
     */
    public static String nombre(final DayOfWeek dia) {
        return dia.getDisplayName(TextStyle.FULL, ES);
    }

    /** Spanish plural of a weekday name ("lunes" stays "lunes"). */
    private static String plural(final String nombreDia) {
        return nombreDia.endsWith("s") ? nombreDia : nombreDia + "s";
    }

    private static String formatoMinutos(final int minutos) {
        if (minutos > 0 && minutos % 60 == 0) {
            final int horas = minutos / 60;
            return horas + (horas == 1 ? " hora" : " horas");
        }
        return minutos + " minutos";
    }
}
