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
 * Cálculo de qué franjas se pueden reservar. Es lógica pura (sin base de datos ni reloj propio):
 * recibe todo lo necesario en una {@link Entrada} y por eso se puede probar con exactitud.
 *
 * <p>Una franja es reservable si cae dentro del horario efectivo del doctor ese día, no está ocupada,
 * el centro no está cerrado, y la fecha respeta la antelación mínima y los días máximos de anticipación.
 * El horario efectivo es el del centro, o, si el doctor tiene horario propio, la parte común de ambos.
 * Las franjas se generan desde el inicio de cada tramo, cada {@code duracionFranjaMin} minutos, y solo
 * se ofrece una franja si la cita completa cabe antes del fin del tramo.
 */
public final class Disponibilidad {

    private static final Locale ES = Locale.forLanguageTag("es");

    private Disponibilidad() {
    }

    /**
     * Todo lo que influye en la disponibilidad de un doctor un día concreto.
     *
     * @param horarioCentro            tramos del centro de TODA la semana
     * @param doctorTieneHorarioPropio si es false, el doctor atiende en el horario del centro
     * @param horarioDoctor            tramos propios del doctor de TODA la semana (vacío si no tiene)
     * @param motivoCierre             motivo si el centro está cerrado ese día; null si está abierto
     * @param horasOcupadas            horas de ese día con una cita activa del doctor
     * @param ahora                    fecha y hora actuales en la zona horaria del centro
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
    }

    /** Tramos en que el doctor puede atender ese día de la semana, ordenados. */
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

    /** Las franjas que el horario permite ese día, ocupadas o no, sin mirar la antelación. */
    public static List<LocalTime> franjasDelHorario(final Entrada e) {
        final long paso = e.configuracion().duracionFranjaMin();
        final List<LocalTime> franjas = new ArrayList<>();
        for (final TramoHorario tramo : tramosEfectivos(e)) {
            LocalTime inicio = tramo.desde();
            while (!inicio.plusMinutes(paso).isAfter(tramo.hasta()) && inicio.plusMinutes(paso).isAfter(inicio)) {
                franjas.add(inicio);
                inicio = inicio.plusMinutes(paso);
            }
        }
        return franjas.stream().distinct().sorted().toList();
    }

    /** Las franjas que se pueden reservar ahora mismo. */
    public static List<LocalTime> franjasLibres(final Entrada e) {
        if (motivoDeFecha(e).isPresent()) {
            return List.of();
        }
        return franjasDelHorario(e).stream()
                .filter(hora -> !e.horasOcupadas().contains(hora))
                .filter(hora -> !muyPronto(e, hora))
                .toList();
    }

    /** Por qué no se puede reservar esa hora; vacío si se puede. El mensaje está listo para mostrarse. */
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

    private static boolean muyPronto(final Entrada e, final LocalTime hora) {
        final LocalDateTime minimo = e.ahora().plusMinutes(e.configuracion().antelacionMinimaMin());
        return LocalDateTime.of(e.fecha(), hora).isBefore(minimo);
    }

    private static List<TramoHorario> delDia(final List<TramoHorario> tramos, final DayOfWeek dia) {
        return tramos.stream().filter(t -> t.dia() == dia).toList();
    }

    /** Nombre del día en español ("lunes"). */
    public static String nombre(final DayOfWeek dia) {
        return dia.getDisplayName(TextStyle.FULL, ES);
    }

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
