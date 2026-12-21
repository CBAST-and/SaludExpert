package com.saludxpert.ui.vm;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.CitaDetalle;
import com.saludxpert.dominio.Consulta;
import com.saludxpert.dominio.NuevaConsulta;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import com.saludxpert.servicios.FichaPaciente;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Logic of the doctor's daily agenda: list the appointments of one day, start
 * and finish care, cancel with a reason, and open the record of a patient with
 * an appointment. Every rule (state transitions, ownership, auditing of
 * clinical reads) is applied by the services.
 */
public final class AgendaDoctorViewModel {

    /** What it needs from {@code CitaServicio} and {@code FichaPacienteServicio}. */
    public interface Agenda {
        /**
         * @param sesion doctor session
         * @param fecha  day
         * @return the doctor's appointments that day, by hour
         */
        List<CitaDetalle> delDia(Sesion sesion, LocalDate fecha);

        /**
         * @param sesion doctor session
         * @param citaId pending appointment to start
         */
        void iniciar(Sesion sesion, long citaId);

        /**
         * @param sesion doctor session
         * @param citaId in-progress appointment to finish
         */
        void finalizar(Sesion sesion, long citaId);

        /**
         * @param sesion doctor session
         * @param citaId appointment to cancel
         * @param motivo cancellation reason (required)
         */
        void cancelar(Sesion sesion, long citaId, String motivo);

        /**
         * @param sesion     doctor session
         * @param pacienteId patient whose record is requested
         * @return the record (audited by the service)
         */
        FichaPaciente ficha(Sesion sesion, long pacienteId);

        /**
         * @param sesion doctor session
         * @param citaId appointment whose consultation is requested
         * @return the recorded consultation, if any
         */
        Optional<Consulta> consulta(Sesion sesion, long citaId);

        /**
         * @param sesion doctor session
         * @param citaId in-progress appointment
         * @param datos  notes to store
         * @return the stored consultation
         */
        Consulta registrarConsulta(Sesion sesion, long citaId, NuevaConsulta datos);
    }

    private static final Logger LOG = LoggerFactory.getLogger(AgendaDoctorViewModel.class);

    private final Sesion sesion;
    private final Agenda agenda;
    private final ObjectProperty<LocalDate> fecha = new SimpleObjectProperty<>();
    private final ObservableList<CitaDetalle> citas = FXCollections.observableArrayList();
    private final StringProperty motivoCancelacion = new SimpleStringProperty("");

    /**
     * @param sesion doctor session
     * @param agenda appointment and record operations
     */
    public AgendaDoctorViewModel(final Sesion sesion, final Agenda agenda) {
        this.sesion = sesion;
        this.agenda = agenda;
    }

    /** @return the day shown (null until the view chooses one) */
    public ObjectProperty<LocalDate> fecha() {
        return fecha;
    }

    /** @return the appointments of that day (fill with {@link #cargar()}) */
    public ObservableList<CitaDetalle> citas() {
        return citas;
    }

    /** @return the reason typed for a cancellation */
    public StringProperty motivoCancelacion() {
        return motivoCancelacion;
    }

    /**
     * Loads the agenda of the selected day.
     *
     * @return the loaded list, or a user-facing failure message
     */
    public Resultado<List<CitaDetalle>> cargar() {
        if (fecha.get() == null) {
            return Resultado.fallo("Selecciona una fecha.");
        }
        try {
            final List<CitaDetalle> lista = agenda.delDia(sesion, fecha.get());
            citas.setAll(lista);
            return Resultado.exito(lista);
        } catch (DbException e) {
            LOG.error("Error de base de datos al cargar la agenda", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al cargar la agenda", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }

    /**
     * @param cita appointment to start
     * @return a success message, or a user-facing failure message
     */
    public Resultado<String> iniciar(final CitaDetalle cita) {
        return accion(() -> agenda.iniciar(sesion, cita.cita().id()), "Atención iniciada.");
    }

    /**
     * @param cita appointment to finish
     * @return a success message, or a user-facing failure message
     */
    public Resultado<String> finalizar(final CitaDetalle cita) {
        return accion(() -> agenda.finalizar(sesion, cita.cita().id()), "Atención finalizada.");
    }

    /**
     * Cancels the appointment with the reason typed in {@link #motivoCancelacion()}.
     *
     * @param cita appointment to cancel
     * @return a success message, or a user-facing failure message
     */
    public Resultado<String> cancelar(final CitaDetalle cita) {
        final Resultado<String> resultado = accion(
                () -> agenda.cancelar(sesion, cita.cita().id(), motivoCancelacion.get()), "Cita cancelada.");
        if (resultado instanceof Resultado.Exito<String>) {
            motivoCancelacion.set("");
        }
        return resultado;
    }

    /**
     * Reads the record of the patient of an appointment (the service audits it).
     *
     * @param cita appointment whose patient is consulted
     * @return the record, or a user-facing failure message
     */
    public Resultado<FichaPaciente> ficha(final CitaDetalle cita) {
        try {
            return Resultado.exito(agenda.ficha(sesion, cita.cita().pacienteId()));
        } catch (ValidacionException | AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (DbException e) {
            LOG.error("Error de base de datos al consultar la ficha", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al consultar la ficha", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }

    /**
     * Reads the consultation already recorded for an appointment.
     *
     * @param cita appointment whose consultation is consulted
     * @return the consultation (possibly none), or a user-facing failure message
     */
    public Resultado<Optional<Consulta>> consulta(final CitaDetalle cita) {
        try {
            return Resultado.exito(agenda.consulta(sesion, cita.cita().id()));
        } catch (ValidacionException | AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (DbException e) {
            LOG.error("Error de base de datos al consultar la consulta", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al consultar la consulta", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }

    /**
     * Records or corrects the consultation of an appointment being attended.
     *
     * @param cita         in-progress appointment
     * @param notas        what the doctor found and did
     * @param indicaciones prescription or instructions (optional)
     * @return a success message, or a user-facing failure message
     */
    public Resultado<String> guardarConsulta(final CitaDetalle cita, final String notas,
            final String indicaciones) {
        try {
            agenda.registrarConsulta(sesion, cita.cita().id(), new NuevaConsulta(notas, indicaciones));
            return Resultado.exito("Consulta guardada.");
        } catch (ValidacionException | AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (DbException e) {
            LOG.error("Error de base de datos al guardar la consulta", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al guardar la consulta", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }

    /** Runs a service action translating its errors to user-facing messages. */
    private static Resultado<String> accion(final Runnable llamada, final String exito) {
        try {
            llamada.run();
            return Resultado.exito(exito);
        } catch (ValidacionException | AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (DbException e) {
            LOG.error("Error de base de datos en la agenda", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado en la agenda", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }
}
