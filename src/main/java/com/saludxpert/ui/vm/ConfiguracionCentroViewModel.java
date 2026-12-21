package com.saludxpert.ui.vm;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.ConfiguracionCentro;
import com.saludxpert.dominio.Disponibilidad;
import com.saludxpert.dominio.TramoHorario;
import com.saludxpert.dominio.ValidacionException;
import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Logic of first-run wizard step 2: configure the center (name, time zone,
 * booking rules and weekly schedule). It only converts input into domain types;
 * the rules for each value live in {@link ConfiguracionCentro},
 * {@link TramoHorario} and {@code HorarioServicio}.
 *
 * <p>The form edits a single shift per day. If the current schedule has more
 * than one shift on a day, the first one is shown and editable while the others
 * are kept as-is on save (they are edited later from the administrator's center
 * configuration screen).
 */
public final class ConfiguracionCentroViewModel {

    /**
     * What it needs from {@code HorarioServicio}: save the schedule and the
     * configuration with the administrator session.
     */
    @FunctionalInterface
    public interface GuardadoCentro {
        /**
         * @param configuracion new center rules
         * @param horario       new weekly schedule
         */
        void guardar(ConfiguracionCentro configuracion, List<TramoHorario> horario);
    }

    /** One weekday in the form: whether the center attends and the first shift, written as HH:mm. */
    public static final class DiaEditable {

        private final DayOfWeek dia;
        private final BooleanProperty atiende = new SimpleBooleanProperty(false);
        private final StringProperty desde = new SimpleStringProperty(DESDE_PREDETERMINADO);
        private final StringProperty hasta = new SimpleStringProperty(HASTA_PREDETERMINADO);
        private final List<TramoHorario> adicionales = new ArrayList<>();

        DiaEditable(final DayOfWeek dia, final List<TramoHorario> tramosDelDia) {
            this.dia = dia;
            final List<TramoHorario> ordenados = new ArrayList<>(tramosDelDia);
            ordenados.sort(Comparator.comparing(TramoHorario::desde));
            if (!ordenados.isEmpty()) {
                atiende.set(true);
                desde.set(ordenados.get(0).desde().toString());
                hasta.set(ordenados.get(0).hasta().toString());
                adicionales.addAll(ordenados.subList(1, ordenados.size()));
            }
        }

        /** @return the weekday */
        public DayOfWeek dia() {
            return dia;
        }

        /**
         * Display name of the day ("Lunes").
         *
         * @return the capitalized Spanish name
         */
        public String nombre() {
            final String minuscula = Disponibilidad.nombre(dia);
            return minuscula.substring(0, 1).toUpperCase(Locale.forLanguageTag("es")) + minuscula.substring(1);
        }

        /** @return whether the center attends that day */
        public BooleanProperty atiende() {
            return atiende;
        }

        /** @return start time of the first shift, as text */
        public StringProperty desde() {
            return desde;
        }

        /** @return end time of the first shift, as text */
        public StringProperty hasta() {
            return hasta;
        }
    }

    /** Default start time offered for a day. */
    public static final String DESDE_PREDETERMINADO = "08:00";
    /** Default end time offered for a day. */
    public static final String HASTA_PREDETERMINADO = "17:00";

    private static final Logger LOG = LoggerFactory.getLogger(ConfiguracionCentroViewModel.class);
    private static final Pattern HORA = Pattern.compile("^(\\d{1,2}):(\\d{2})$");

    private final GuardadoCentro guardado;
    private final StringProperty nombre = new SimpleStringProperty("");
    private final ObjectProperty<String> zonaHoraria = new SimpleObjectProperty<>();
    private final StringProperty duracionFranja = new SimpleStringProperty("");
    private final StringProperty antelacionMinima = new SimpleStringProperty("");
    private final StringProperty diasMaxAnticipacion = new SimpleStringProperty("");
    private final StringProperty horasLimiteCancelacion = new SimpleStringProperty("");
    private final StringProperty maxCitasPendientes = new SimpleStringProperty("");
    private final List<DiaEditable> dias = new ArrayList<>();

    /**
     * @param configuracion current center configuration (on first run, the one seeded in {@code V2})
     * @param horario       current weekly schedule of the center
     * @param guardado      how changes are persisted
     */
    public ConfiguracionCentroViewModel(final ConfiguracionCentro configuracion, final List<TramoHorario> horario,
            final GuardadoCentro guardado) {
        this.guardado = guardado;
        nombre.set(configuracion.nombre());
        zonaHoraria.set(configuracion.zonaHoraria().getId());
        duracionFranja.set(String.valueOf(configuracion.duracionFranjaMin()));
        antelacionMinima.set(String.valueOf(configuracion.antelacionMinimaMin()));
        diasMaxAnticipacion.set(String.valueOf(configuracion.diasMaxAnticipacion()));
        horasLimiteCancelacion.set(String.valueOf(configuracion.horasLimiteCancelacion()));
        maxCitasPendientes.set(String.valueOf(configuracion.maxCitasPendientes()));
        for (final DayOfWeek dia : DayOfWeek.values()) {
            dias.add(new DiaEditable(dia, horario.stream().filter(t -> t.dia() == dia).toList()));
        }
    }

    /**
     * Time zones offered in the selector (Region/City format), sorted.
     *
     * @return the IANA zone ids
     */
    public static List<String> zonasHorarias() {
        return ZoneId.getAvailableZoneIds().stream()
                .filter(id -> id.contains("/") && !id.startsWith("Etc/") && !id.startsWith("SystemV/"))
                .sorted()
                .toList();
    }

    /** @return the center name field property */
    public StringProperty nombre() {
        return nombre;
    }

    /** @return the time-zone selector property */
    public ObjectProperty<String> zonaHoraria() {
        return zonaHoraria;
    }

    /** @return the slot-length field property (minutes) */
    public StringProperty duracionFranja() {
        return duracionFranja;
    }

    /** @return the minimum lead-time field property (minutes) */
    public StringProperty antelacionMinima() {
        return antelacionMinima;
    }

    /** @return the maximum days-ahead field property */
    public StringProperty diasMaxAnticipacion() {
        return diasMaxAnticipacion;
    }

    /** @return the cancellation deadline field property (hours) */
    public StringProperty horasLimiteCancelacion() {
        return horasLimiteCancelacion;
    }

    /** @return the pending-appointments-per-patient field property */
    public StringProperty maxCitasPendientes() {
        return maxCitasPendientes;
    }

    /** @return the seven days, Monday to Sunday */
    public List<DiaEditable> dias() {
        return List.copyOf(dias);
    }

    /**
     * Tries to save. Meant to run on a background thread: it does not touch the
     * interface.
     *
     * @return the saved configuration on success, or a user-facing failure message
     */
    public Resultado<ConfiguracionCentro> guardar() {
        try {
            final List<TramoHorario> horario = construirHorario();
            final ConfiguracionCentro configuracion = construirConfiguracion();
            guardado.guardar(configuracion, horario);
            return Resultado.exito(configuracion);
        } catch (ValidacionException e) {
            return Resultado.fallo(e.getMessage());
        } catch (DbException e) {
            LOG.error("Error de base de datos al configurar el centro", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al configurar el centro", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }

    /** Converts the text fields into a validated {@link ConfiguracionCentro}. */
    private ConfiguracionCentro construirConfiguracion() {
        return new ConfiguracionCentro(
                nombre.get(),
                entero(duracionFranja, "La duración de la franja (minutos)"),
                entero(antelacionMinima, "La antelación mínima (minutos)"),
                entero(diasMaxAnticipacion, "Los días máximos de anticipación"),
                entero(horasLimiteCancelacion, "Las horas límite para cancelar"),
                entero(maxCitasPendientes, "El máximo de citas pendientes por paciente"),
                ConfiguracionCentro.zona(zonaHoraria.get()));
    }

    /** Converts the day rows into shifts, re-adding the extra shifts kept from the original schedule. */
    private List<TramoHorario> construirHorario() {
        final List<TramoHorario> tramos = new ArrayList<>();
        for (final DiaEditable d : dias) {
            if (!d.atiende().get()) {
                continue;
            }
            final String nombreDia = Disponibilidad.nombre(d.dia());
            final LocalTime desde = hora(d.desde(), nombreDia);
            final LocalTime hasta = hora(d.hasta(), nombreDia);
            try {
                tramos.add(new TramoHorario(d.dia(), desde, hasta));
            } catch (ValidacionException e) {
                throw new ValidacionException("Horario del " + nombreDia + ": " + e.getMessage());
            }
            tramos.addAll(d.adicionales);
        }
        return tramos;
    }

    /** Parses HH:mm text, with a user-facing error naming the day. */
    private static LocalTime hora(final StringProperty propiedad, final String nombreDia) {
        final String texto = propiedad.get() == null ? "" : propiedad.get().trim();
        final Matcher m = HORA.matcher(texto);
        if (m.matches()) {
            try {
                return LocalTime.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)));
            } catch (DateTimeException e) {
                // Out-of-range hour or minutes (for example 24:00 or 08:75) is reported below.
            }
        }
        throw new ValidacionException("Horario del " + nombreDia
                + ": escribe las horas como HH:mm, por ejemplo 08:00 o 17:30.");
    }

    /** Parses an integer field, with a user-facing error naming the field. */
    private static int entero(final StringProperty propiedad, final String campo) {
        final String texto = propiedad.get() == null ? "" : propiedad.get().trim();
        try {
            return Integer.parseInt(texto);
        } catch (NumberFormatException e) {
            throw new ValidacionException(campo + " debe ser un número entero.");
        }
    }
}
