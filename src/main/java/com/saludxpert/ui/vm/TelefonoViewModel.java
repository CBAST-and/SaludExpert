package com.saludxpert.ui.vm;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.Telefono;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Logic of the staff "my phone" screen: show the current phone and change it.
 * Only doctors and receptionists have this screen; patients edit their full
 * profile elsewhere.
 */
public final class TelefonoViewModel {

    /** What it needs from {@code PerfilServicio}. */
    public interface PerfilTelefono {
        /**
         * @param sesion caller session
         * @return the current phone of the caller's profile
         */
        Telefono actual(Sesion sesion);

        /**
         * @param sesion   caller session
         * @param telefono new phone
         */
        void cambiar(Sesion sesion, Telefono telefono);
    }

    private static final Logger LOG = LoggerFactory.getLogger(TelefonoViewModel.class);

    private final Sesion sesion;
    private final PerfilTelefono perfil;
    private final StringProperty actual = new SimpleStringProperty("");
    private final StringProperty nuevo = new SimpleStringProperty("");

    /**
     * @param sesion caller session
     * @param perfil profile operations
     */
    public TelefonoViewModel(final Sesion sesion, final PerfilTelefono perfil) {
        this.sesion = sesion;
        this.perfil = perfil;
    }

    /** @return the current phone, formatted for display */
    public StringProperty actual() {
        return actual;
    }

    /** @return the new phone being typed */
    public StringProperty nuevo() {
        return nuevo;
    }

    /**
     * Loads the current phone.
     *
     * @return the loaded phone, or a user-facing failure message
     */
    public Resultado<Telefono> cargar() {
        try {
            final Telefono telefono = perfil.actual(sesion);
            actual.set(telefono.formateado());
            return Resultado.exito(telefono);
        } catch (AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (RuntimeException e) {
            return inesperado("cargar el teléfono", e);
        }
    }

    /**
     * Saves the typed phone.
     *
     * @return a success message, or a user-facing failure message
     */
    public Resultado<String> guardar() {
        try {
            final Telefono telefono = Telefono.de(nuevo.get());
            perfil.cambiar(sesion, telefono);
            actual.set(telefono.formateado());
            nuevo.set("");
            return Resultado.exito("Teléfono actualizado.");
        } catch (ValidacionException | AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (RuntimeException e) {
            return inesperado("guardar el teléfono", e);
        }
    }

    /** Maps a database error to a safe message and any other error to a generic one. */
    private static <T> Resultado<T> inesperado(final String que, final RuntimeException e) {
        if (e instanceof DbException) {
            LOG.error("Error de base de datos al " + que, e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        }
        LOG.error("Error inesperado al " + que, e);
        return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
    }
}
