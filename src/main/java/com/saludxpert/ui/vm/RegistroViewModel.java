package com.saludxpert.ui.vm;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.Cedula;
import com.saludxpert.dominio.Genero;
import com.saludxpert.dominio.NuevoPaciente;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.Telefono;
import com.saludxpert.dominio.TipoSangre;
import com.saludxpert.dominio.ValidacionException;
import java.math.BigDecimal;
import java.time.LocalDate;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Logic of the patient registration screen. It only converts input into domain
 * types; the rules for each value (cedula, phone, ranges, lengths, password)
 * live once in {@code dominio} and in the service.
 */
public final class RegistroViewModel {

    /** What it needs from the registration service. */
    @FunctionalInterface
    public interface RegistroPaciente {
        /**
         * @param correo   email chosen
         * @param password plain-text password
         * @param datos    validated profile data
         * @return the created patient
         */
        Paciente registrar(String correo, String password, NuevoPaciente datos);
    }

    private static final Logger LOG = LoggerFactory.getLogger(RegistroViewModel.class);

    private final RegistroPaciente registro;
    private final StringProperty correo = new SimpleStringProperty("");
    private final StringProperty password = new SimpleStringProperty("");
    private final StringProperty confirmacion = new SimpleStringProperty("");
    private final StringProperty nombre = new SimpleStringProperty("");
    private final StringProperty apellido = new SimpleStringProperty("");
    private final StringProperty cedula = new SimpleStringProperty("");
    private final StringProperty telefono = new SimpleStringProperty("");
    private final ObjectProperty<Genero> genero = new SimpleObjectProperty<>();
    private final ObjectProperty<LocalDate> fechaNacimiento = new SimpleObjectProperty<>();
    private final StringProperty estatura = new SimpleStringProperty("");
    private final StringProperty peso = new SimpleStringProperty("");
    private final ObjectProperty<TipoSangre> tipoSangre = new SimpleObjectProperty<>();
    private final StringProperty seguro = new SimpleStringProperty("");
    private final StringProperty direccion = new SimpleStringProperty("");
    private final StringProperty enfermedades = new SimpleStringProperty("");
    private final StringProperty antecedentes = new SimpleStringProperty("");

    /**
     * @param registro registration operation (normally {@code RegistroServicio::registrarPaciente})
     */
    public RegistroViewModel(final RegistroPaciente registro) {
        this.registro = registro;
    }

    /** @return the email field property */
    public StringProperty correo() {
        return correo;
    }

    /** @return the password field property */
    public StringProperty password() {
        return password;
    }

    /** @return the password confirmation field property */
    public StringProperty confirmacion() {
        return confirmacion;
    }

    /** @return the first-name field property */
    public StringProperty nombre() {
        return nombre;
    }

    /** @return the last-name field property */
    public StringProperty apellido() {
        return apellido;
    }

    /** @return the cedula field property */
    public StringProperty cedula() {
        return cedula;
    }

    /** @return the phone field property */
    public StringProperty telefono() {
        return telefono;
    }

    /** @return the gender selector property */
    public ObjectProperty<Genero> genero() {
        return genero;
    }

    /** @return the birth-date selector property */
    public ObjectProperty<LocalDate> fechaNacimiento() {
        return fechaNacimiento;
    }

    /** @return the height field property (cm) */
    public StringProperty estatura() {
        return estatura;
    }

    /** @return the weight field property (pounds) */
    public StringProperty peso() {
        return peso;
    }

    /** @return the blood-type selector property */
    public ObjectProperty<TipoSangre> tipoSangre() {
        return tipoSangre;
    }

    /** @return the insurance field property */
    public StringProperty seguro() {
        return seguro;
    }

    /** @return the address field property */
    public StringProperty direccion() {
        return direccion;
    }

    /** @return the diseases field property */
    public StringProperty enfermedades() {
        return enfermedades;
    }

    /** @return the medical-background field property */
    public StringProperty antecedentes() {
        return antecedentes;
    }

    /**
     * Tries to register the patient. Meant to run on a background thread: it
     * does not touch the interface.
     *
     * @return the created patient on success, or a user-facing failure message
     */
    public Resultado<Paciente> registrar() {
        final String c = texto(correo);
        final String p = password.get() == null ? "" : password.get();
        final String confirmar = confirmacion.get() == null ? "" : confirmacion.get();
        if (c.isEmpty()) {
            return Resultado.fallo("Escribe tu correo.");
        }
        if (p.isEmpty()) {
            return Resultado.fallo("Escribe una contraseña.");
        }
        if (!p.equals(confirmar)) {
            return Resultado.fallo("Las contraseñas no coinciden.");
        }
        try {
            return Resultado.exito(registro.registrar(c, p, datos()));
        } catch (ValidacionException e) {
            return Resultado.fallo(e.getMessage());
        } catch (DbException e) {
            LOG.error("Error de base de datos al registrar un paciente", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al registrar un paciente", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }

    /** Converts the form fields into a validated {@link NuevoPaciente}. */
    private NuevoPaciente datos() {
        if (genero.get() == null) {
            throw new ValidacionException("Selecciona tu género.");
        }
        return new NuevoPaciente(
                texto(nombre),
                texto(apellido),
                Cedula.de(texto(cedula)),
                Telefono.de(texto(telefono)),
                genero.get(),
                fechaNacimiento.get(),
                entero(texto(estatura), "La estatura debe ser un número entero, en centímetros."),
                decimal(texto(peso), "El peso debe ser un número, en libras."),
                tipoSangre.get(),
                texto(seguro),
                texto(direccion),
                texto(enfermedades),
                texto(antecedentes));
    }

    private static String texto(final StringProperty propiedad) {
        return propiedad.get() == null ? "" : propiedad.get().trim();
    }

    private static Integer entero(final String texto, final String mensaje) {
        if (texto.isEmpty()) {
            return null;
        }
        try {
            return Integer.valueOf(texto);
        } catch (NumberFormatException e) {
            throw new ValidacionException(mensaje);
        }
    }

    private static BigDecimal decimal(final String texto, final String mensaje) {
        if (texto.isEmpty()) {
            return null;
        }
        try {
            // Accepts both "150.5" and the local decimal comma "150,5".
            return new BigDecimal(texto.replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new ValidacionException(mensaje);
        }
    }
}
