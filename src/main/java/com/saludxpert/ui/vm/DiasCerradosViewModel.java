package com.saludxpert.ui.vm;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.DiaCerrado;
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
 * Logic of the administrator's closed-days screen: list holidays and closures
 * in a date range, close a day and reopen one. The service reports how many
 * active appointments already exist on a day about to be closed, so reception
 * can warn those patients.
 */
public final class DiasCerradosViewModel {

    /** What it needs from {@code HorarioServicio}. */
    public interface DiasCerrados {
        /**
         * @param sesion administrator session
         * @param desde  first day (inclusive)
         * @param hasta  last day (inclusive)
         * @return closed days in that range
         */
        List<DiaCerrado> listar(Sesion sesion, LocalDate desde, LocalDate hasta);

        /**
         * @param sesion administrator session
         * @param fecha  day to close (not in the past)
         * @param motivo reason
         * @return how many active appointments already existed that day
         */
        int cerrar(Sesion sesion, LocalDate fecha, String motivo);

        /**
         * @param sesion administrator session
         * @param fecha  day to reopen
         */
        void reabrir(Sesion sesion, LocalDate fecha);
    }

    private static final Logger LOG = LoggerFactory.getLogger(DiasCerradosViewModel.class);

    private final Sesion sesion;
    private final DiasCerrados dias;
    private final ObjectProperty<LocalDate> desde = new SimpleObjectProperty<>();
    private final ObjectProperty<LocalDate> hasta = new SimpleObjectProperty<>();
    private final ObjectProperty<DiaCerrado> seleccionado = new SimpleObjectProperty<>();
    private final ObjectProperty<LocalDate> fechaNueva = new SimpleObjectProperty<>();
    private final StringProperty motivo = new SimpleStringProperty("");
    private final ObservableList<DiaCerrado> lista = FXCollections.observableArrayList();

    /**
     * @param sesion administrator session
     * @param dias   closed-day operations
     */
    public DiasCerradosViewModel(final Sesion sesion, final DiasCerrados dias) {
        this.sesion = sesion;
        this.dias = dias;
    }

    /** @return first day of the range being listed */
    public ObjectProperty<LocalDate> desde() {
        return desde;
    }

    /** @return last day of the range being listed */
    public ObjectProperty<LocalDate> hasta() {
        return hasta;
    }

    /** @return the selected closed day */
    public ObjectProperty<DiaCerrado> seleccionado() {
        return seleccionado;
    }

    /** @return date of the day to close */
    public ObjectProperty<LocalDate> fechaNueva() {
        return fechaNueva;
    }

    /** @return reason for the closure */
    public StringProperty motivo() {
        return motivo;
    }

    /** @return the closed days listed in the range */
    public ObservableList<DiaCerrado> lista() {
        return lista;
    }

    /**
     * Loads the closed days of the selected range.
     *
     * @return the loaded list, or a user-facing failure message
     */
    public Resultado<List<DiaCerrado>> cargar() {
        if (desde.get() == null || hasta.get() == null) {
            return Resultado.fallo("Selecciona el rango de fechas.");
        }
        if (hasta.get().isBefore(desde.get())) {
            return Resultado.fallo("La fecha final no puede ser anterior a la inicial.");
        }
        try {
            final List<DiaCerrado> encontrados = dias.listar(sesion, desde.get(), hasta.get());
            lista.setAll(encontrados);
            return Resultado.exito(encontrados);
        } catch (DbException e) {
            LOG.error("Error de base de datos al listar los días cerrados", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al listar los días cerrados", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }

    /**
     * Closes the day in {@link #fechaNueva()} with the reason in {@link #motivo()}.
     *
     * @return a success message (warning about existing appointments if any),
     *         or a user-facing failure message
     */
    public Resultado<String> cerrar() {
        if (fechaNueva.get() == null) {
            return Resultado.fallo("Selecciona el día que quieres cerrar.");
        }
        try {
            final int activas = dias.cerrar(sesion, fechaNueva.get(), motivo.get());
            motivo.set("");
            fechaNueva.set(null);
            return Resultado.exito(activas == 0
                    ? "Día cerrado."
                    : "Día cerrado. Ya había " + activas + (activas == 1 ? " cita activa" : " citas activas")
                            + " ese día: avisa a " + (activas == 1 ? "ese paciente" : "esos pacientes") + ".");
        } catch (ValidacionException | AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (DbException e) {
            LOG.error("Error de base de datos al cerrar el día", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al cerrar el día", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }

    /**
     * Reopens the selected day.
     *
     * @return a success message, or a user-facing failure message
     */
    public Resultado<String> reabrir() {
        final DiaCerrado actual = seleccionado.get();
        if (actual == null) {
            return Resultado.fallo("Selecciona el día que quieres reabrir.");
        }
        try {
            dias.reabrir(sesion, actual.fecha());
            seleccionado.set(null);
            return Resultado.exito("Día reabierto.");
        } catch (ValidacionException | AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (DbException e) {
            LOG.error("Error de base de datos al reabrir el día", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al reabrir el día", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }
}
