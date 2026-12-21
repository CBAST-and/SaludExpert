package com.saludxpert.ui.vm;

import com.saludxpert.db.DbException;
import com.saludxpert.seguridad.Sesion;
import com.saludxpert.servicios.CredencialesInvalidasException;
import com.saludxpert.servicios.CuentaBloqueadaException;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Logic of the login screen. It knows no JavaFX control, which is why it can be
 * tested on its own.
 */
public final class LoginViewModel {

    /** What it needs from the authentication service. */
    @FunctionalInterface
    public interface InicioSesion {
        /**
         * @param correo   email typed
         * @param password password typed
         * @return the new session
         */
        Sesion iniciar(String correo, String password);
    }

    private static final Logger LOG = LoggerFactory.getLogger(LoginViewModel.class);

    private final InicioSesion inicioSesion;
    private final StringProperty correo = new SimpleStringProperty("");
    private final StringProperty password = new SimpleStringProperty("");

    /**
     * @param inicioSesion login operation (normally {@code AutenticacionServicio::iniciarSesion})
     */
    public LoginViewModel(final InicioSesion inicioSesion) {
        this.inicioSesion = inicioSesion;
    }

    /** @return the email field property */
    public StringProperty correo() {
        return correo;
    }

    /** @return the password field property */
    public StringProperty password() {
        return password;
    }

    /**
     * Tries to log in. Meant to run on a background thread: it does not touch
     * the interface.
     *
     * @return the session on success, or a user-facing failure message
     */
    public Resultado<Sesion> iniciar() {
        final String c = correo.get() == null ? "" : correo.get().trim();
        final String p = password.get() == null ? "" : password.get();
        if (c.isEmpty() || p.isEmpty()) {
            return Resultado.fallo("Escribe tu correo y tu contraseña.");
        }
        try {
            return Resultado.exito(inicioSesion.iniciar(c, p));
        } catch (CredencialesInvalidasException | CuentaBloqueadaException e) {
            return Resultado.fallo(e.getMessage());
        } catch (DbException e) {
            LOG.error("Error de base de datos al iniciar sesión", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al iniciar sesión", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }
}
