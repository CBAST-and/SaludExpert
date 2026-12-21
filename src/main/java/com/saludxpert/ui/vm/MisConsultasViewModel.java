package com.saludxpert.ui.vm;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.ConsultaDetalle;
import com.saludxpert.seguridad.Sesion;
import java.util.List;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Logic of the patient's "my consultations" screen: list the notes and
 * instructions the doctor recorded in past appointments.
 */
public final class MisConsultasViewModel {

    /** What it needs from {@code ConsultaServicio}. */
    public interface ConsultasPropias {
        /**
         * @param sesion patient session
         * @return the patient's own consultations, newest first
         */
        List<ConsultaDetalle> listar(Sesion sesion);
    }

    private static final Logger LOG = LoggerFactory.getLogger(MisConsultasViewModel.class);

    private final Sesion sesion;
    private final ConsultasPropias consultas;
    private final ObservableList<ConsultaDetalle> lista = FXCollections.observableArrayList();

    /**
     * @param sesion    patient session
     * @param consultas consultation operations
     */
    public MisConsultasViewModel(final Sesion sesion, final ConsultasPropias consultas) {
        this.sesion = sesion;
        this.consultas = consultas;
    }

    /** @return the loaded consultations (fill it with {@link #cargar()}) */
    public ObservableList<ConsultaDetalle> consultas() {
        return lista;
    }

    /**
     * Reloads the patient's consultations.
     *
     * @return the loaded list, or a user-facing failure message
     */
    public Resultado<List<ConsultaDetalle>> cargar() {
        try {
            final List<ConsultaDetalle> todas = consultas.listar(sesion);
            lista.setAll(todas);
            return Resultado.exito(todas);
        } catch (DbException e) {
            LOG.error("Error de base de datos al cargar las consultas", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al cargar las consultas", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }
}
