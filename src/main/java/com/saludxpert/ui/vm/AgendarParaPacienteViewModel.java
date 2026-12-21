package com.saludxpert.ui.vm;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.Cita;
import com.saludxpert.dominio.Especialidad;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import com.saludxpert.servicios.DatosBasicos;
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
 * Logic of reception's "book for a patient" screen: find the patient, then
 * choose specialty, doctor, date and slot and confirm. Reception has no pending
 * limit; every other rule is applied by the services.
 */
public final class AgendarParaPacienteViewModel {

    /** What it needs from {@code PacienteServicio}. */
    public interface Pacientes {
        /**
         * @param sesion reception session
         * @param texto  search text
         * @return matching patients as basic data
         */
        List<DatosBasicos> buscar(Sesion sesion, String texto);
    }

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
         * @return active doctors of that specialty
         */
        List<DoctorPublico> doctoresDeEspecialidad(Sesion sesion, long especialidadId);
    }

    /** What it needs from {@code CitaServicio}. */
    public interface Reserva {
        /**
         * @param sesion   reception session
         * @param doctorId doctor
         * @param fecha    day
         * @return bookable slot start times
         */
        List<LocalTime> franjas(Sesion sesion, long doctorId, LocalDate fecha);

        /**
         * @param sesion     reception session
         * @param pacienteId patient the appointment is for
         * @param doctorId   doctor
         * @param fecha      day
         * @param hora       slot start
         * @param motivo     reason for the visit
         * @return the booked appointment
         */
        Cita agendar(Sesion sesion, long pacienteId, long doctorId, LocalDate fecha, LocalTime hora, String motivo);
    }

    private static final Logger LOG = LoggerFactory.getLogger(AgendarParaPacienteViewModel.class);

    private final Sesion sesion;
    private final Pacientes pacientes;
    private final Directorio directorio;
    private final Reserva reserva;
    private final StringProperty textoPaciente = new SimpleStringProperty("");
    private final ObservableList<DatosBasicos> resultados = FXCollections.observableArrayList();
    private final ObjectProperty<DatosBasicos> paciente = new SimpleObjectProperty<>();
    private final ObservableList<Especialidad> especialidades = FXCollections.observableArrayList();
    private final ObservableList<DoctorPublico> doctores = FXCollections.observableArrayList();
    private final ObservableList<LocalTime> franjas = FXCollections.observableArrayList();
    private final ObjectProperty<Especialidad> especialidad = new SimpleObjectProperty<>();
    private final ObjectProperty<DoctorPublico> doctor = new SimpleObjectProperty<>();
    private final ObjectProperty<LocalDate> fecha = new SimpleObjectProperty<>();
    private final ObjectProperty<LocalTime> hora = new SimpleObjectProperty<>();
    private final StringProperty motivo = new SimpleStringProperty("");

    /**
     * @param sesion     reception session
     * @param pacientes  patient search
     * @param directorio specialty/doctor directory
     * @param reserva    booking operations
     */
    public AgendarParaPacienteViewModel(final Sesion sesion, final Pacientes pacientes, final Directorio directorio,
            final Reserva reserva) {
        this.sesion = sesion;
        this.pacientes = pacientes;
        this.directorio = directorio;
        this.reserva = reserva;
    }

    /** @return the patient search text */
    public StringProperty textoPaciente() {
        return textoPaciente;
    }

    /** @return patients matching the search text */
    public ObservableList<DatosBasicos> resultados() {
        return resultados;
    }

    /** @return the patient the appointment is for */
    public ObjectProperty<DatosBasicos> paciente() {
        return paciente;
    }

    /** @return every specialty */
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
     * Searches patients with the current text.
     *
     * @return the loaded list, or a user-facing failure message
     */
    public Resultado<List<DatosBasicos>> buscarPaciente() {
        paciente.set(null);
        try {
            final List<DatosBasicos> encontrados = pacientes.buscar(sesion, textoPaciente.get());
            resultados.setAll(encontrados);
            return Resultado.exito(encontrados);
        } catch (ValidacionException | AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (RuntimeException e) {
            return inesperado("buscar pacientes", e);
        }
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
        } catch (RuntimeException e) {
            return inesperado("cargar las especialidades", e);
        }
    }

    /**
     * Loads the doctors of the selected specialty, clearing the previous
     * doctor and slots.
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
        } catch (RuntimeException e) {
            return inesperado("cargar los doctores", e);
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
        } catch (RuntimeException e) {
            return inesperado("cargar las franjas", e);
        }
    }

    /**
     * Books the appointment for the selected patient.
     *
     * @return the booked appointment, or a user-facing failure message
     */
    public Resultado<Cita> agendar() {
        if (paciente.get() == null) {
            return Resultado.fallo("Selecciona un paciente.");
        }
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
            final Cita cita = reserva.agendar(sesion, paciente.get().id(), doctor.get().id(), fecha.get(), hora.get(),
                    motivo.get());
            motivo.set("");
            hora.set(null);
            return Resultado.exito(cita);
        } catch (ValidacionException e) {
            return Resultado.fallo(e.getMessage());
        } catch (RuntimeException e) {
            return inesperado("agendar la cita", e);
        }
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
