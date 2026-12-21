package com.saludxpert.ui.vm;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.CitaDetalle;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import java.util.List;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Logic of the patient's "my appointments" screen: list own appointments and
 * cancel one of them. The deadline and state rules are applied by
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
    }

    private static final Logger LOG = LoggerFactory.getLogger(MisCitasViewModel.class);

    private final Sesion sesion;
    private final CitasPropias citas;
    private final ObservableList<CitaDetalle> lista = FXCollections.observableArrayList();
    private final StringProperty motivoCancelacion = new SimpleStringProperty("");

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
}
