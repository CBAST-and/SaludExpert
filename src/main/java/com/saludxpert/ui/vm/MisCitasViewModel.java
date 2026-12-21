package com.saludxpert.ui.vm;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.Cita;
import com.saludxpert.dominio.CitaDetalle;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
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
 * Logic of the patient's "my appointments" screen: list own appointments,
 * cancel or move one of them. The deadline and state rules are applied by
 * {@code CitaServicio}.
 */
public final class MisCitasViewModel {

    /** What it needs from {@code CitaServicio}. */
    public interface CitasPropias {
        /**
         * @param sesion patient session
         * @return the patient's own appointments, newest first
         */
        List<CitaDetalle> listar(Sesion sesion);

        /**
         * @param sesion patient session
         * @param citaId appointment to cancel
         * @param motivo optional reason
         */
        void cancelar(Sesion sesion, long citaId, String motivo);

        /**
         * @param sesion   patient session
         * @param doctorId doctor whose free slots are requested
         * @param fecha    day
         * @return bookable slot start times
         */
        List<LocalTime> franjas(Sesion sesion, long doctorId, LocalDate fecha);

        /**
         * @param sesion     patient session
         * @param citaId     appointment to move
         * @param nuevaFecha new date
         * @param nuevaHora  new slot start
         * @return the updated appointment
         */
        Cita reprogramar(Sesion sesion, long citaId, LocalDate nuevaFecha, LocalTime nuevaHora);
    }

    private static final Logger LOG = LoggerFactory.getLogger(MisCitasViewModel.class);
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final Sesion sesion;
    private final CitasPropias citas;
    private final ObservableList<CitaDetalle> lista = FXCollections.observableArrayList();
    private final ObservableList<LocalTime> franjas = FXCollections.observableArrayList();
    private final StringProperty motivoCancelacion = new SimpleStringProperty("");
    private final ObjectProperty<LocalDate> fechaNueva = new SimpleObjectProperty<>();
    private final ObjectProperty<LocalTime> horaNueva = new SimpleObjectProperty<>();

    /**
     * @param sesion patient session
     * @param citas  appointment operations
     */
    public MisCitasViewModel(final Sesion sesion, final CitasPropias citas) {
        this.sesion = sesion;
        this.citas = citas;
    }

    /** @return the loaded appointments (fill it with {@link #cargar()}) */
    public ObservableList<CitaDetalle> citas() {
        return lista;
    }

    /** @return the optional cancellation reason typed by the patient */
    public StringProperty motivoCancelacion() {
        return motivoCancelacion;
    }

    /** @return free slots for the new date (fill them with {@link #cargarFranjas}) */
    public ObservableList<LocalTime> franjas() {
        return franjas;
    }

    /** @return the date the selected appointment would move to */
    public ObjectProperty<LocalDate> fechaNueva() {
        return fechaNueva;
    }

    /** @return the slot the selected appointment would move to */
    public ObjectProperty<LocalTime> horaNueva() {
        return horaNueva;
    }

    /**
     * Reloads the patient's appointments.
     *
     * @return the loaded list, or a user-facing failure message
     */
    public Resultado<List<CitaDetalle>> cargar() {
        try {
            final List<CitaDetalle> todas = citas.listar(sesion);
            lista.setAll(todas);
            return Resultado.exito(todas);
        } catch (DbException e) {
            LOG.error("Error de base de datos al cargar las citas", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al cargar las citas", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }

    /**
     * Cancels the given appointment.
     *
     * @param cita appointment to cancel
     * @return a success message, or a user-facing failure message
     */
    public Resultado<String> cancelar(final CitaDetalle cita) {
        try {
            citas.cancelar(sesion, cita.cita().id(), motivoCancelacion.get());
            motivoCancelacion.set("");
            return Resultado.exito("Cita cancelada.");
        } catch (ValidacionException | AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (DbException e) {
            LOG.error("Error de base de datos al cancelar la cita", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al cancelar la cita", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }

    /**
     * Loads the free slots of the appointment's doctor on {@link #fechaNueva()}.
     *
     * @param cita appointment that would be moved
     * @return the loaded slots, or a user-facing failure message
     */
    public Resultado<List<LocalTime>> cargarFranjas(final CitaDetalle cita) {
        horaNueva.set(null);
        franjas.clear();
        if (cita == null) {
            return Resultado.fallo("Selecciona una cita.");
        }
        if (fechaNueva.get() == null) {
            return Resultado.fallo("Selecciona una fecha.");
        }
        try {
            final List<LocalTime> libres = citas.franjas(sesion, cita.cita().doctorId(), fechaNueva.get());
            franjas.setAll(libres);
            return Resultado.exito(libres);
        } catch (ValidacionException | AccesoDenegadoException e) {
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
     * Moves the given appointment to {@link #fechaNueva()} at {@link #horaNueva()}.
     *
     * @param cita appointment to move
     * @return a success message, or a user-facing failure message
     */
    public Resultado<String> reprogramar(final CitaDetalle cita) {
        if (cita == null) {
            return Resultado.fallo("Selecciona una cita.");
        }
        if (fechaNueva.get() == null) {
            return Resultado.fallo("Selecciona una fecha.");
        }
        if (horaNueva.get() == null) {
            return Resultado.fallo("Selecciona una hora.");
        }
        try {
            final Cita movida = citas.reprogramar(sesion, cita.cita().id(), fechaNueva.get(), horaNueva.get());
            horaNueva.set(null);
            franjas.clear();
            return Resultado.exito("Cita movida al " + FECHA.format(movida.fecha()) + " a las "
                    + HORA.format(movida.hora()) + ".");
        } catch (ValidacionException | AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (DbException e) {
            LOG.error("Error de base de datos al mover la cita", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al mover la cita", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }
}
