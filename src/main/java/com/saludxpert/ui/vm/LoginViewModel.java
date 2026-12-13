package com.saludxpert.ui.vm;

import com.saludxpert.db.DbException;
import com.saludxpert.seguridad.Sesion;
import com.saludxpert.servicios.CredencialesInvalidasException;
import com.saludxpert.servicios.CuentaBloqueadaException;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Lógica de la pantalla de inicio de sesión. No conoce ningún control de la pantalla, por eso se puede probar sola. */
public final class LoginViewModel {

    /** Lo que hace falta del servicio de autenticación. */
    @FunctionalInterface
    public interface InicioSesion {
        Sesion iniciar(String correo, String password);
    }

    private static final Logger LOG = LoggerFactory.getLogger(LoginViewModel.class);

    private final InicioSesion inicioSesion;
    private final StringProperty correo = new SimpleStringProperty("");
    private final StringProperty password = new SimpleStringProperty("");

    public LoginViewModel(final InicioSesion inicioSesion) {
        this.inicioSesion = inicioSesion;
    }

    public StringProperty correo() {
        return correo;
    }

    public StringProperty password() {
        return password;
    }

    /** Intenta iniciar sesión. Se ejecuta en un hilo de fondo: no toca la interfaz. */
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
