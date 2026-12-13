package com.saludxpert.ui.vm;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.Usuario;
import com.saludxpert.dominio.ValidacionException;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Lógica del asistente de primer arranque: crear la cuenta del administrador. */
public final class PrimerArranqueViewModel {

    /** Lo que hace falta del servicio de primer arranque. */
    @FunctionalInterface
    public interface CreacionAdministrador {
        Usuario crear(String correo, String password);
    }

    public static final String REQUISITOS_PASSWORD = "Al menos 10 caracteres, con letras y números.";

    private static final Logger LOG = LoggerFactory.getLogger(PrimerArranqueViewModel.class);

    private final CreacionAdministrador creacion;
    private final StringProperty correo = new SimpleStringProperty("");
    private final StringProperty password = new SimpleStringProperty("");
    private final StringProperty confirmacion = new SimpleStringProperty("");

    public PrimerArranqueViewModel(final CreacionAdministrador creacion) {
        this.creacion = creacion;
    }

    public StringProperty correo() {
        return correo;
    }

    public StringProperty password() {
        return password;
    }

    public StringProperty confirmacion() {
        return confirmacion;
    }

    public Resultado<Usuario> crear() {
        final String c = correo.get() == null ? "" : correo.get().trim();
        final String p = password.get() == null ? "" : password.get();
        final String confirmar = confirmacion.get() == null ? "" : confirmacion.get();
        if (c.isEmpty()) {
            return Resultado.fallo("Escribe el correo del administrador.");
        }
        if (p.isEmpty()) {
            return Resultado.fallo("Escribe una contraseña.");
        }
        if (!p.equals(confirmar)) {
            return Resultado.fallo("Las contraseñas no coinciden.");
        }
        try {
            return Resultado.exito(creacion.crear(c, p));
        } catch (ValidacionException e) {
            return Resultado.fallo(e.getMessage());
        } catch (DbException e) {
            LOG.error("Error de base de datos al crear el administrador", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al crear el administrador", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }
}
