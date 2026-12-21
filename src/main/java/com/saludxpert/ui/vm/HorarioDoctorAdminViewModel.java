package com.saludxpert.ui.vm;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.TramoHorario;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Logic of the administrator's per-doctor schedule screen: pick a doctor, edit
 * their shift list and save it. Saving an empty list returns the doctor to the
 * center schedule. Overlap and containment rules are applied by
 * {@code HorarioServicio}; each shift itself is validated by
 * {@link TramoHorario}.
 */
public final class HorarioDoctorAdminViewModel {

    /** What it needs from {@code PersonalServicio} and {@code HorarioServicio}. */
    public interface Horarios {
        /**
         * @param sesion administrator session
         * @return every doctor, active or not
         */
        List<Doctor> doctores(Sesion sesion);

        /**
         * @param sesion   administrator session
         * @param doctorId doctor
         * @return the doctor's own shifts (empty if they use the center schedule)
         */
        List<TramoHorario> tramos(Sesion sesion, long doctorId);

        /**
         * @param sesion   administrator session
         * @param doctorId doctor
         * @param tramos   new shifts (empty returns to the center schedule)
         */
        void guardar(Sesion sesion, long doctorId, List<TramoHorario> tramos);
    }

    private static final Logger LOG = LoggerFactory.getLogger(HorarioDoctorAdminViewModel.class);
    private static final Pattern HORA = Pattern.compile("^(\\d{1,2}):(\\d{2})$");

    private final Sesion sesion;
    private final Horarios horarios;
    private final ObservableList<Doctor> doctores = FXCollections.observableArrayList();
    private final ObjectProperty<Doctor> doctor = new SimpleObjectProperty<>();
    private final ObservableList<TramoHorario> tramos = FXCollections.observableArrayList();
    private final ObjectProperty<DayOfWeek> dia = new SimpleObjectProperty<>(DayOfWeek.MONDAY);
    private final StringProperty desde = new SimpleStringProperty("08:00");
    private final StringProperty hasta = new SimpleStringProperty("12:00");

    /**
     * @param sesion  administrator session
     * @param horarios schedule operations
     */
    public HorarioDoctorAdminViewModel(final Sesion sesion, final Horarios horarios) {
        this.sesion = sesion;
        this.horarios = horarios;
    }

    /** @return every doctor to choose from */
    public ObservableList<Doctor> doctores() {
        return doctores;
    }

    /** @return the selected doctor */
    public ObjectProperty<Doctor> doctor() {
        return doctor;
    }

    /** @return the shifts being edited */
    public ObservableList<TramoHorario> tramos() {
        return tramos;
    }

    /** @return weekday of the shift being added */
    public ObjectProperty<DayOfWeek> dia() {
        return dia;
    }

    /** @return start time text (HH:mm) of the shift being added */
    public StringProperty desde() {
        return desde;
    }

    /** @return end time text (HH:mm) of the shift being added */
    public StringProperty hasta() {
        return hasta;
    }

    /**
     * Loads the doctor list (once).
     *
     * @return the loaded list, or a user-facing failure message
     */
    public Resultado<List<Doctor>> cargarDoctores() {
        try {
            final List<Doctor> todos = horarios.doctores(sesion);
            doctores.setAll(todos);
            return Resultado.exito(todos);
        } catch (AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (RuntimeException e) {
            return inesperado("cargar los doctores", e);
        }
    }

    /**
     * Loads the selected doctor's shifts into the editor.
     *
     * @return the loaded list, or a user-facing failure message
     */
    public Resultado<List<TramoHorario>> cargarTramos() {
        if (doctor.get() == null) {
            return Resultado.fallo("Selecciona un doctor.");
        }
        try {
            final List<TramoHorario> propios = horarios.tramos(sesion, doctor.get().id());
            tramos.setAll(propios);
            return Resultado.exito(propios);
        } catch (RuntimeException e) {
            return inesperado("cargar el horario del doctor", e);
        }
    }

    /**
     * Adds the shift described by the form to the list being edited.
     *
     * @return a success message, or a user-facing failure message
     */
    public Resultado<String> agregar() {
        if (dia.get() == null) {
            return Resultado.fallo("Selecciona el día.");
        }
        try {
            final TramoHorario nuevo = new TramoHorario(dia.get(), hora(desde.get()), hora(hasta.get()));
            if (tramos.stream().anyMatch(t -> t.solapaCon(nuevo))) {
                return Resultado.fallo("Ese tramo se solapa con otro del mismo día.");
            }
            tramos.add(nuevo);
            tramos.sort(java.util.Comparator.comparing(TramoHorario::dia).thenComparing(TramoHorario::desde));
            return Resultado.exito("Tramo agregado.");
        } catch (ValidacionException e) {
            return Resultado.fallo(e.getMessage());
        }
    }

    /**
     * Removes a shift from the list being edited (it is not saved until
     * {@link #guardar()}).
     *
     * @param tramo shift to remove
     */
    public void quitar(final TramoHorario tramo) {
        tramos.remove(tramo);
    }

    /**
     * Saves the edited list. An empty list returns the doctor to the center
     * schedule.
     *
     * @return a success message, or a user-facing failure message
     */
    public Resultado<String> guardar() {
        if (doctor.get() == null) {
            return Resultado.fallo("Selecciona un doctor.");
        }
        try {
            horarios.guardar(sesion, doctor.get().id(), List.copyOf(tramos));
            return Resultado.exito(tramos.isEmpty()
                    ? "Horario propio eliminado: el doctor atiende en el horario del centro."
                    : "Horario del doctor guardado.");
        } catch (ValidacionException | AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (RuntimeException e) {
            return inesperado("guardar el horario del doctor", e);
        }
    }

    /** Parses HH:mm text into a time. */
    private static LocalTime hora(final String texto) {
        final String limpio = texto == null ? "" : texto.trim();
        final Matcher m = HORA.matcher(limpio);
        if (m.matches()) {
            try {
                return LocalTime.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)));
            } catch (java.time.DateTimeException e) {
                // Out-of-range hour or minutes is reported below.
            }
        }
        throw new ValidacionException("Escribe las horas como HH:mm, por ejemplo 08:00 o 17:30.");
    }

    /** Maps a database error to a safe message and any other error to a generic one. */
    private static <T> Resultado<T> inesperado(final String que, final RuntimeException e) {
        if (e instanceof DbException) {
            LOG.error("Error de base de datos al " + que, e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        }
        LOG.error("Error inesperado al " + que, e);
        return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
    }
}
