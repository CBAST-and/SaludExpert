package com.saludxpert.ui.vm;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.CitasPorDia;
import com.saludxpert.dominio.CitasPorDoctor;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import java.time.LocalDate;
import java.util.List;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Logic of the administrator's "reports" screen: a date range and the
 * appointment counts per doctor and per day. The range rules are applied by
 * {@code ReporteServicio}.
 */
public final class ReportesViewModel {

    /** What it needs from {@code ReporteServicio}. */
    public interface Reportes {
        /**
         * @param sesion administrator session
         * @param desde  first day (inclusive)
         * @param hasta  last day (inclusive)
         * @return appointments per doctor
         */
        List<CitasPorDoctor> porDoctor(Sesion sesion, LocalDate desde, LocalDate hasta);

        /**
         * @param sesion administrator session
         * @param desde  first day (inclusive)
         * @param hasta  last day (inclusive)
         * @return appointments per day
         */
        List<CitasPorDia> porDia(Sesion sesion, LocalDate desde, LocalDate hasta);
    }

    private static final Logger LOG = LoggerFactory.getLogger(ReportesViewModel.class);

    private final Sesion sesion;
    private final Reportes reportes;
    private final ObjectProperty<LocalDate> desde = new SimpleObjectProperty<>();
    private final ObjectProperty<LocalDate> hasta = new SimpleObjectProperty<>();
    private final ObservableList<CitasPorDoctor> porDoctor = FXCollections.observableArrayList();
    private final ObservableList<CitasPorDia> porDia = FXCollections.observableArrayList();

    /**
     * @param sesion   administrator session
     * @param reportes report operations
     */
    public ReportesViewModel(final Sesion sesion, final Reportes reportes) {
        this.sesion = sesion;
        this.reportes = reportes;
    }

    /** @return first day of the range */
    public ObjectProperty<LocalDate> desde() {
        return desde;
    }

    /** @return last day of the range */
    public ObjectProperty<LocalDate> hasta() {
        return hasta;
    }

    /** @return appointments per doctor (fill with {@link #cargar()}) */
    public ObservableList<CitasPorDoctor> porDoctor() {
        return porDoctor;
    }

    /** @return appointments per day (fill with {@link #cargar()}) */
    public ObservableList<CitasPorDia> porDia() {
        return porDia;
    }

    /**
     * Loads both reports of the selected range.
     *
     * @return the number of doctors with appointments, or a user-facing failure message
     */
    public Resultado<Integer> cargar() {
        porDoctor.clear();
        porDia.clear();
        if (desde.get() == null || hasta.get() == null) {
            return Resultado.fallo("Indica las dos fechas del reporte.");
        }
        try {
            final List<CitasPorDoctor> doctores = reportes.porDoctor(sesion, desde.get(), hasta.get());
            final List<CitasPorDia> dias = reportes.porDia(sesion, desde.get(), hasta.get());
            porDoctor.setAll(doctores);
            porDia.setAll(dias);
            return Resultado.exito(doctores.size());
        } catch (ValidacionException | AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (DbException e) {
            LOG.error("Error de base de datos al cargar los reportes", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al cargar los reportes", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }
}
