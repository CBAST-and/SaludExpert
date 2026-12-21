package com.saludxpert.ui.vm;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.CitaDetalle;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import java.time.LocalDate;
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
 * of one day and cancel one with a reason. State and deadline rules are applied
 * by {@code CitaServicio}.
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
    }

    private static final Logger LOG = LoggerFactory.getLogger(CitasDelDiaViewModel.class);

    private final Sesion sesion;
    private final CitasDelDia citas;
    private final ObjectProperty<LocalDate> fecha = new SimpleObjectProperty<>();
    private final ObservableList<CitaDetalle> lista = FXCollections.observableArrayList();
    private final StringProperty motivoCancelacion = new SimpleStringProperty("");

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
}
