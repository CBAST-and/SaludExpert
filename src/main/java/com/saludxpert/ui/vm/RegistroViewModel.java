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
 * Lógica de la pantalla de registro de pacientes. Solo convierte lo escrito en tipos del dominio; las reglas de cada
 * dato (cédula, teléfono, rangos, largos, contraseña) viven una sola vez en {@code dominio} y en el servicio.
 */
public final class RegistroViewModel {

    /** Lo que hace falta del servicio de registro. */
    @FunctionalInterface
    public interface RegistroPaciente {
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

    public RegistroViewModel(final RegistroPaciente registro) {
        this.registro = registro;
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

    public StringProperty nombre() {
        return nombre;
    }

    public StringProperty apellido() {
        return apellido;
    }

    public StringProperty cedula() {
        return cedula;
    }

    public StringProperty telefono() {
        return telefono;
    }

    public ObjectProperty<Genero> genero() {
        return genero;
    }

    public ObjectProperty<LocalDate> fechaNacimiento() {
        return fechaNacimiento;
    }

    public StringProperty estatura() {
        return estatura;
    }

    public StringProperty peso() {
        return peso;
    }

    public ObjectProperty<TipoSangre> tipoSangre() {
        return tipoSangre;
    }

    public StringProperty seguro() {
        return seguro;
    }

    public StringProperty direccion() {
        return direccion;
    }

    public StringProperty enfermedades() {
        return enfermedades;
    }

    public StringProperty antecedentes() {
        return antecedentes;
    }

    /** Intenta registrar al paciente. Se ejecuta en un hilo de fondo: no toca la interfaz. */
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
            return new BigDecimal(texto.replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new ValidacionException(mensaje);
        }
    }
}
