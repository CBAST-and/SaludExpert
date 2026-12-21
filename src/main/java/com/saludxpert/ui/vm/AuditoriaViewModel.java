package com.saludxpert.ui.vm;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.RegistroAuditoria;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import java.util.List;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Logic of the administrator's audit screen: show the most recent audit lines.
 * Only the administrator may see them (enforced by {@code AuditoriaServicio}).
 */
public final class AuditoriaViewModel {

    /** Maximum number of lines shown. */
    public static final int LIMITE = 100;

    /** What it needs from {@code AuditoriaServicio}. */
    @FunctionalInterface
    public interface Auditoria {
        /**
         * @param sesion administrator session
         * @param limite maximum number of lines
         * @return the most recent lines, newest first
         */
        List<RegistroAuditoria> recientes(Sesion sesion, int limite);
    }

    private static final Logger LOG = LoggerFactory.getLogger(AuditoriaViewModel.class);

    private final Sesion sesion;
    private final Auditoria auditoria;
    private final ObservableList<RegistroAuditoria> registros = FXCollections.observableArrayList();

    /**
     * @param sesion    administrator session
     * @param auditoria audit operations
     */
    public AuditoriaViewModel(final Sesion sesion, final Auditoria auditoria) {
        this.sesion = sesion;
        this.auditoria = auditoria;
    }

    /** @return the loaded audit lines (fill with {@link #cargar()}) */
    public ObservableList<RegistroAuditoria> registros() {
        return registros;
    }

    /**
     * Reloads the most recent lines.
     *
     * @return the loaded list, or a user-facing failure message
     */
    public Resultado<List<RegistroAuditoria>> cargar() {
        try {
            final List<RegistroAuditoria> lineas = auditoria.recientes(sesion, LIMITE);
            registros.setAll(lineas);
            return Resultado.exito(lineas);
        } catch (AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (DbException e) {
            LOG.error("Error de base de datos al cargar la auditoría", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al cargar la auditoría", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }
}
