package com.saludxpert.ui.vm;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.Especialidad;
import com.saludxpert.dominio.NuevaEspecialidad;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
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
 * Logic of the administrator's specialty screen: list, create, edit and delete.
 * The rule that a specialty in use cannot be deleted is applied by
 * {@code EspecialidadServicio}.
 */
public final class EspecialidadesViewModel {

    /** What it needs from {@code EspecialidadServicio} (and the directory to list). */
    public interface Especialidades {
        /**
         * @param sesion administrator session
         * @return every specialty
         */
        List<Especialidad> listar(Sesion sesion);

        /**
         * @param sesion administrator session
         * @param datos  new name and description
         * @return the created specialty
         */
        Especialidad crear(Sesion sesion, NuevaEspecialidad datos);

        /**
         * @param sesion administrator session
         * @param id     specialty to update
         * @param datos  new name and description
         * @return the updated specialty
         */
        Especialidad editar(Sesion sesion, long id, NuevaEspecialidad datos);

        /**
         * @param sesion administrator session
         * @param id     specialty to delete
         */
        void eliminar(Sesion sesion, long id);
    }

    private static final Logger LOG = LoggerFactory.getLogger(EspecialidadesViewModel.class);

    private final Sesion sesion;
    private final Especialidades especialidades;
    private final ObservableList<Especialidad> lista = FXCollections.observableArrayList();
    private final ObjectProperty<Especialidad> seleccionada = new SimpleObjectProperty<>();
    private final StringProperty nombre = new SimpleStringProperty("");
    private final StringProperty descripcion = new SimpleStringProperty("");

    /**
     * @param sesion        administrator session
     * @param especialidades specialty operations
     */
    public EspecialidadesViewModel(final Sesion sesion, final Especialidades especialidades) {
        this.sesion = sesion;
        this.especialidades = especialidades;
        // Selecting a row loads it into the form; selecting nothing clears it.
        seleccionada.addListener((obs, antes, ahora) -> {
            nombre.set(ahora == null ? "" : ahora.nombre());
            descripcion.set(ahora == null ? "" : (ahora.descripcion() == null ? "" : ahora.descripcion()));
        });
    }

    /** @return the specialties (fill with {@link #cargar()}) */
    public ObservableList<Especialidad> lista() {
        return lista;
    }

    /** @return the row selected for editing, or null when creating */
    public ObjectProperty<Especialidad> seleccionada() {
        return seleccionada;
    }

    /** @return the name being edited */
    public StringProperty nombre() {
        return nombre;
    }

    /** @return the description being edited */
    public StringProperty descripcion() {
        return descripcion;
    }

    /**
     * Reloads the catalog.
     *
     * @return the loaded list, or a user-facing failure message
     */
    public Resultado<List<Especialidad>> cargar() {
        try {
            final List<Especialidad> todas = especialidades.listar(sesion);
            lista.setAll(todas);
            return Resultado.exito(todas);
        } catch (DbException e) {
            LOG.error("Error de base de datos al cargar las especialidades", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al cargar las especialidades", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }

    /**
     * Creates a specialty, or updates the selected one, with the text in the form.
     *
     * @return a success message, or a user-facing failure message
     */
    public Resultado<String> guardar() {
        final Especialidad actual = seleccionada.get();
        try {
            final NuevaEspecialidad datos = new NuevaEspecialidad(nombre.get(), descripcion.get());
            if (actual == null) {
                especialidades.crear(sesion, datos);
                limpiar();
                return Resultado.exito("Especialidad creada.");
            }
            especialidades.editar(sesion, actual.id(), datos);
            limpiar();
            return Resultado.exito("Especialidad actualizada.");
        } catch (ValidacionException | AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (DbException e) {
            LOG.error("Error de base de datos al guardar la especialidad", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al guardar la especialidad", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }

    /**
     * Deletes the selected specialty.
     *
     * @return a success message, or a user-facing failure message
     */
    public Resultado<String> eliminar() {
        final Especialidad actual = seleccionada.get();
        if (actual == null) {
            return Resultado.fallo("Selecciona la especialidad que quieres eliminar.");
        }
        try {
            especialidades.eliminar(sesion, actual.id());
            limpiar();
            return Resultado.exito("Especialidad eliminada.");
        } catch (ValidacionException | AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (DbException e) {
            LOG.error("Error de base de datos al eliminar la especialidad", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al eliminar la especialidad", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }

    /** Clears the selection and the form (back to "create" mode). */
    public void limpiar() {
        seleccionada.set(null);
        nombre.set("");
        descripcion.set("");
    }
}
