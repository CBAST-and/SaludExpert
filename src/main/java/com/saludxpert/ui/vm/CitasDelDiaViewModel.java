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
 * Logic of reception's "appointments of the day" screen: list every appointment
 * of one day, cancel one with a reason or move it to another slot. State and
 * deadline rules are applied by {@code CitaServicio}.
 */
public final class CitasDelDiaViewModel {

    /** What it needs from {@code CitaServicio}. */
    public interface CitasDelDia {
        /**
         * @param sesion reception session
         * @param fecha  day
         * @return every appointment of that day
         */
        List<CitaDetalle> delDia(Sesion sesion, LocalDate fecha);

        /**
         * @param sesion reception session
         * @param citaId appointment to cancel
         * @param motivo cancellation reason (required for staff)
         */
        void cancelar(Sesion sesion, long citaId, String motivo);

        /**
         * @param sesion   reception session
         * @param doctorId doctor whose free slots are requested
         * @param fecha    day
         * @return bookable slot start times
         */
        List<LocalTime> franjas(Sesion sesion, long doctorId, LocalDate fecha);

        /**
         * @param sesion     reception session
         * @param citaId     appointment to move
         * @param nuevaFecha new date
         * @param nuevaHora  new slot start
         * @return the updated appointment
         */
        Cita reprogramar(Sesion sesion, long citaId, LocalDate nuevaFecha, LocalTime nuevaHora);
    }

    private static final Logger LOG = LoggerFactory.getLogger(CitasDelDiaViewModel.class);
    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final Sesion sesion;
    private final CitasDelDia citas;
    private final ObjectProperty<LocalDate> fecha = new SimpleObjectProperty<>();
    private final ObservableList<CitaDetalle> lista = FXCollections.observableArrayList();
    private final ObservableList<LocalTime> franjas = FXCollections.observableArrayList();
    private final StringProperty motivoCancelacion = new SimpleStringProperty("");
    private final ObjectProperty<LocalDate> fechaNueva = new SimpleObjectProperty<>();
    private final ObjectProperty<LocalTime> horaNueva = new SimpleObjectProperty<>();

    /**
     * @param sesion reception session
     * @param citas  appointment operations
     */
    public CitasDelDiaViewModel(final Sesion sesion, final CitasDelDia citas) {
        this.sesion = sesion;
        this.citas = citas;
    }

    /** @return the day shown (null until the view chooses one) */
    public ObjectProperty<LocalDate> fecha() {
        return fecha;
    }

    /** @return the appointments of that day (fill with {@link #cargar()}) */
    public ObservableList<CitaDetalle> citas() {
        return lista;
    }

    /** @return the reason typed for a cancellation */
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
     * Loads the appointments of the selected day.
     *
     * @return the loaded list, or a user-facing failure message
     */
    public Resultado<List<CitaDetalle>> cargar() {
        if (fecha.get() == null) {
            return Resultado.fallo("Selecciona una fecha.");
        }
        try {
            final List<CitaDetalle> todas = citas.delDia(sesion, fecha.get());
            lista.setAll(todas);
            return Resultado.exito(todas);
        } catch (DbException e) {
            LOG.error("Error de base de datos al cargar las citas del día", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al cargar las citas del día", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }

    /**
     * Cancels the appointment with the reason typed in {@link #motivoCancelacion()}.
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
