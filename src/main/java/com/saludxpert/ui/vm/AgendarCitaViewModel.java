package com.saludxpert.ui.vm;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.Cita;
import com.saludxpert.dominio.Especialidad;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.Sesion;
import com.saludxpert.servicios.DoctorPublico;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Logic of the patient's "book an appointment" screen: choose specialty, doctor,
 * date and slot, then confirm. It only converts input into domain types; every
 * rule (active doctor, schedule, lead time, pending limit) is applied by the
 * services.
 */
public final class AgendarCitaViewModel {

    /** What it needs from {@code DirectorioServicio}. */
    public interface Directorio {
        /**
         * @param sesion caller session
         * @return every specialty
         */
        List<Especialidad> especialidades(Sesion sesion);

        /**
         * @param sesion         caller session
         * @param especialidadId specialty filter
         * @return active doctors of that specialty, as public data
         */
        List<DoctorPublico> doctoresDeEspecialidad(Sesion sesion, long especialidadId);
    }

    /** What it needs from {@code CitaServicio}. */
    public interface Reserva {
        /**
         * @param sesion   caller session
         * @param doctorId doctor
         * @param fecha    day
         * @return bookable slot start times
         */
        List<LocalTime> franjas(Sesion sesion, long doctorId, LocalDate fecha);

        /**
         * @param sesion   patient session
         * @param doctorId doctor
         * @param fecha    day
         * @param hora     slot start
         * @param motivo   reason for the visit
         * @return the booked appointment
         */
        Cita agendar(Sesion sesion, long doctorId, LocalDate fecha, LocalTime hora, String motivo);
    }

    private static final Logger LOG = LoggerFactory.getLogger(AgendarCitaViewModel.class);

    private final Sesion sesion;
    private final Directorio directorio;
    private final Reserva reserva;
    private final ObservableList<Especialidad> especialidades = FXCollections.observableArrayList();
    private final ObservableList<DoctorPublico> doctores = FXCollections.observableArrayList();
    private final ObservableList<LocalTime> franjas = FXCollections.observableArrayList();
    private final ObjectProperty<Especialidad> especialidad = new SimpleObjectProperty<>();
    private final ObjectProperty<DoctorPublico> doctor = new SimpleObjectProperty<>();
    private final ObjectProperty<LocalDate> fecha = new SimpleObjectProperty<>();
    private final ObjectProperty<LocalTime> hora = new SimpleObjectProperty<>();
    private final StringProperty motivo = new SimpleStringProperty("");

    /**
     * @param sesion     patient session
     * @param directorio directory operations
     * @param reserva    booking operations
     */
    public AgendarCitaViewModel(final Sesion sesion, final Directorio directorio, final Reserva reserva) {
        this.sesion = sesion;
        this.directorio = directorio;
        this.reserva = reserva;
    }

    /** @return every specialty (fill it with {@link #cargarEspecialidades()}) */
    public ObservableList<Especialidad> especialidades() {
        return especialidades;
    }

    /** @return doctors of the selected specialty */
    public ObservableList<DoctorPublico> doctores() {
        return doctores;
    }

    /** @return free slots of the selected doctor and date */
    public ObservableList<LocalTime> franjas() {
        return franjas;
    }

    /** @return selected specialty */
    public ObjectProperty<Especialidad> especialidad() {
        return especialidad;
    }

    /** @return selected doctor */
    public ObjectProperty<DoctorPublico> doctor() {
        return doctor;
    }

    /** @return selected date */
    public ObjectProperty<LocalDate> fecha() {
        return fecha;
    }

    /** @return selected slot */
    public ObjectProperty<LocalTime> hora() {
        return hora;
    }

    /** @return reason typed for the visit */
    public StringProperty motivo() {
        return motivo;
    }

    /**
     * Loads every specialty.
     *
     * @return the loaded list, or a user-facing failure message
     */
    public Resultado<List<Especialidad>> cargarEspecialidades() {
        try {
            final List<Especialidad> lista = directorio.especialidades(sesion);
            especialidades.setAll(lista);
            return Resultado.exito(lista);
        } catch (DbException e) {
            LOG.error("Error de base de datos al cargar las especialidades", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al cargar las especialidades", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }

    /**
     * Loads the doctors of the selected specialty, clearing the previous
     * selection of doctor, slots.
     *
     * @return the loaded list, or a user-facing failure message
     */
    public Resultado<List<DoctorPublico>> cargarDoctores() {
        final Especialidad elegida = especialidad.get();
        doctor.set(null);
        franjas.clear();
        if (elegida == null) {
            doctores.clear();
            return Resultado.fallo("Selecciona una especialidad.");
        }
        try {
            final List<DoctorPublico> lista = directorio.doctoresDeEspecialidad(sesion, elegida.id());
            doctores.setAll(lista);
            return Resultado.exito(lista);
        } catch (DbException e) {
            LOG.error("Error de base de datos al cargar los doctores", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al cargar los doctores", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }

    /**
     * Loads the free slots for the selected doctor and date.
     *
     * @return the loaded list, or a user-facing failure message
     */
    public Resultado<List<LocalTime>> cargarFranjas() {
        hora.set(null);
        franjas.clear();
        if (doctor.get() == null) {
            return Resultado.fallo("Selecciona un doctor.");
        }
        if (fecha.get() == null) {
            return Resultado.fallo("Selecciona una fecha.");
        }
        try {
            final List<LocalTime> lista = reserva.franjas(sesion, doctor.get().id(), fecha.get());
            franjas.setAll(lista);
            return Resultado.exito(lista);
        } catch (ValidacionException e) {
            return Resultado.fallo(e.getMessage());
        } catch (DbException e) {
            LOG.error("Error de base de datos al cargar las franjas", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al cargar las franjas", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }

    /**
     * Books the appointment with the current selection.
     *
     * @return the booked appointment, or a user-facing failure message
     */
    public Resultado<Cita> agendar() {
        if (doctor.get() == null) {
            return Resultado.fallo("Selecciona un doctor.");
        }
        if (fecha.get() == null) {
            return Resultado.fallo("Selecciona una fecha.");
        }
        if (hora.get() == null) {
            return Resultado.fallo("Selecciona una hora.");
        }
        try {
            final Cita cita = reserva.agendar(sesion, doctor.get().id(), fecha.get(), hora.get(), motivo.get());
            motivo.set("");
            hora.set(null);
            return Resultado.exito(cita);
        } catch (ValidacionException e) {
            return Resultado.fallo(e.getMessage());
        } catch (DbException e) {
            LOG.error("Error de base de datos al agendar la cita", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al agendar la cita", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }
}
