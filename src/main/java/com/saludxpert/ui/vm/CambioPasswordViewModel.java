package com.saludxpert.ui.vm;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.Sesion;
import com.saludxpert.servicios.CuentaBloqueadaException;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Logic of the password-change screen (mandatory when logging in with a temporary password). */
public final class CambioPasswordViewModel {

    /** What it needs from the authentication service. */
    @FunctionalInterface
    public interface CambioPassword {
        /**
         * @param sesion session whose password changes
         * @param actual current password
         * @param nueva  new password
         * @return the updated session
         */
        Sesion cambiar(Sesion sesion, String actual, String nueva);
    }

    private static final Logger LOG = LoggerFactory.getLogger(CambioPasswordViewModel.class);

    private final Sesion sesion;
    private final CambioPassword cambio;
    private final StringProperty actual = new SimpleStringProperty("");
    private final StringProperty nueva = new SimpleStringProperty("");
    private final StringProperty confirmacion = new SimpleStringProperty("");

    /**
     * @param sesion session that must change its password
     * @param cambio change operation (normally {@code AutenticacionServicio::cambiarPassword})
     */
    public CambioPasswordViewModel(final Sesion sesion, final CambioPassword cambio) {
        this.sesion = sesion;
        this.cambio = cambio;
    }

    /** @return the current-password field property */
    public StringProperty actual() {
        return actual;
    }

    /** @return the new-password field property */
    public StringProperty nueva() {
        return nueva;
    }

    /** @return the confirmation field property */
    public StringProperty confirmacion() {
        return confirmacion;
    }

    /**
     * Tries to change the password. Meant to run on a background thread.
     *
     * @return the updated session (no longer flagged to change password), or a
     *         user-facing failure message
     */
    public Resultado<Sesion> cambiar() {
        final String a = actual.get() == null ? "" : actual.get();
        final String n = nueva.get() == null ? "" : nueva.get();
        final String c = confirmacion.get() == null ? "" : confirmacion.get();
        if (a.isEmpty()) {
            return Resultado.fallo("Escribe tu contraseña actual.");
        }
        if (n.isEmpty()) {
            return Resultado.fallo("Escribe la contraseña nueva.");
        }
        if (!n.equals(c)) {
            return Resultado.fallo("Las contraseñas nuevas no coinciden.");
        }
        try {
            return Resultado.exito(cambio.cambiar(sesion, a, n));
        } catch (ValidacionException | CuentaBloqueadaException e) {
            return Resultado.fallo(e.getMessage());
        } catch (DbException e) {
            LOG.error("Error de base de datos al cambiar la contraseña", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al cambiar la contraseña", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }
}
