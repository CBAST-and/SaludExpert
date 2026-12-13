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
 * Lógica del paso 2 del asistente de primer arranque: configurar el centro (nombre, zona horaria, reglas de
 * agendamiento y horario semanal). Solo convierte lo escrito en tipos del dominio; las reglas de cada valor viven en
 * {@link ConfiguracionCentro}, {@link TramoHorario} y {@code HorarioServicio}.
 *
 * <p>El formulario edita un solo tramo por día. Si el horario actual tiene más de un tramo en un día, el primero se
 * muestra y se puede editar, y los demás se conservan tal cual al guardar (se editan después, en la pantalla de
 * configuración del administrador).
 */
public final class ConfiguracionCentroViewModel {

    /** Lo que hace falta de {@code HorarioServicio}: guardar el horario y la configuración con la sesión del administrador. */
    @FunctionalInterface
    public interface GuardadoCentro {
        void guardar(ConfiguracionCentro configuracion, List<TramoHorario> horario);
    }

    /** Un día de la semana en el formulario: si el centro atiende y el primer tramo, escrito como HH:mm. */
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

        public DayOfWeek dia() {
            return dia;
        }

        /** Nombre del día para mostrar ("Lunes"). */
        public String nombre() {
            final String minuscula = Disponibilidad.nombre(dia);
            return minuscula.substring(0, 1).toUpperCase(Locale.forLanguageTag("es")) + minuscula.substring(1);
        }

        public BooleanProperty atiende() {
            return atiende;
        }

        public StringProperty desde() {
            return desde;
        }

        public StringProperty hasta() {
            return hasta;
        }
    }

    public static final String DESDE_PREDETERMINADO = "08:00";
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
     * @param configuracion configuración actual del centro (al primer arranque, la sembrada en {@code V2})
     * @param horario       horario semanal actual del centro
     * @param guardado      cómo se guardan los cambios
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

    /** Zonas horarias que se ofrecen en el selector (formato Región/Ciudad), ordenadas. */
    public static List<String> zonasHorarias() {
        return ZoneId.getAvailableZoneIds().stream()
                .filter(id -> id.contains("/") && !id.startsWith("Etc/") && !id.startsWith("SystemV/"))
                .sorted()
                .toList();
    }

    public StringProperty nombre() {
        return nombre;
    }

    public ObjectProperty<String> zonaHoraria() {
        return zonaHoraria;
    }

    public StringProperty duracionFranja() {
        return duracionFranja;
    }

    public StringProperty antelacionMinima() {
        return antelacionMinima;
    }

    public StringProperty diasMaxAnticipacion() {
        return diasMaxAnticipacion;
    }

    public StringProperty horasLimiteCancelacion() {
        return horasLimiteCancelacion;
    }

    public StringProperty maxCitasPendientes() {
        return maxCitasPendientes;
    }

    /** Los siete días, de lunes a domingo. */
    public List<DiaEditable> dias() {
        return List.copyOf(dias);
    }

    /** Intenta guardar. Se ejecuta en un hilo de fondo: no toca la interfaz. */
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

    private static LocalTime hora(final StringProperty propiedad, final String nombreDia) {
        final String texto = propiedad.get() == null ? "" : propiedad.get().trim();
        final Matcher m = HORA.matcher(texto);
        if (m.matches()) {
            try {
                return LocalTime.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)));
            } catch (DateTimeException e) {
                // Hora o minutos fuera de rango (por ejemplo 24:00 o 08:75): se informa abajo.
            }
        }
        throw new ValidacionException("Horario del " + nombreDia
                + ": escribe las horas como HH:mm, por ejemplo 08:00 o 17:30.");
    }

    private static int entero(final StringProperty propiedad, final String campo) {
        final String texto = propiedad.get() == null ? "" : propiedad.get().trim();
        try {
            return Integer.parseInt(texto);
        } catch (NumberFormatException e) {
            throw new ValidacionException(campo + " debe ser un número entero.");
        }
    }
}
