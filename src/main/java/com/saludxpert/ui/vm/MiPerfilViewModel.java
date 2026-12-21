package com.saludxpert.ui.vm;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.CambiosPerfilPaciente;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.Telefono;
import com.saludxpert.dominio.TipoSangre;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import com.saludxpert.servicios.FichaPaciente;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Logic of the patient's "my profile" screen: show identity data (read-only)
 * and edit contact and self-declared health data. The rules live in
 * {@code dominio}; the permission is checked by the service.
 */
public final class MiPerfilViewModel {

    /** What it needs from {@code FichaPacienteServicio} and {@code PerfilServicio}. */
    public interface PerfilPropio {
        /**
         * @param sesion     patient session
         * @param pacienteId own patient id
         * @return the full record
         */
        FichaPaciente ver(Sesion sesion, long pacienteId);

        /**
         * @param sesion  patient session
         * @param cambios new contact and health values
         * @return the updated profile
         */
        Paciente actualizar(Sesion sesion, CambiosPerfilPaciente cambios);
    }

    private static final Logger LOG = LoggerFactory.getLogger(MiPerfilViewModel.class);

    private final Sesion sesion;
    private final PerfilPropio perfil;
    private final StringProperty nombreCompleto = new SimpleStringProperty("");
    private final StringProperty cedula = new SimpleStringProperty("");
    private final StringProperty fechaNacimiento = new SimpleStringProperty("");
    private final StringProperty telefono = new SimpleStringProperty("");
    private final StringProperty estatura = new SimpleStringProperty("");
    private final StringProperty peso = new SimpleStringProperty("");
    private final ObjectProperty<TipoSangre> tipoSangre = new SimpleObjectProperty<>();
    private final StringProperty seguro = new SimpleStringProperty("");
    private final StringProperty direccion = new SimpleStringProperty("");
    private final StringProperty enfermedades = new SimpleStringProperty("");
    private final StringProperty antecedentes = new SimpleStringProperty("");

    /**
     * @param sesion patient session
     * @param perfil profile operations
     */
    public MiPerfilViewModel(final Sesion sesion, final PerfilPropio perfil) {
        this.sesion = sesion;
        this.perfil = perfil;
    }

    /** @return full name (read-only) */
    public StringProperty nombreCompleto() {
        return nombreCompleto;
    }

    /** @return formatted cedula (read-only) */
    public StringProperty cedula() {
        return cedula;
    }

    /** @return birth date as text (read-only) */
    public StringProperty fechaNacimiento() {
        return fechaNacimiento;
    }

    /** @return editable phone */
    public StringProperty telefono() {
        return telefono;
    }

    /** @return editable height in centimeters */
    public StringProperty estatura() {
        return estatura;
    }

    /** @return editable weight in pounds */
    public StringProperty peso() {
        return peso;
    }

    /** @return editable blood type */
    public ObjectProperty<TipoSangre> tipoSangre() {
        return tipoSangre;
    }

    /** @return editable insurance name */
    public StringProperty seguro() {
        return seguro;
    }

    /** @return editable address */
    public StringProperty direccion() {
        return direccion;
    }

    /** @return editable declared diseases */
    public StringProperty enfermedades() {
        return enfermedades;
    }

    /** @return editable medical background */
    public StringProperty antecedentes() {
        return antecedentes;
    }

    /**
     * Loads the current profile into the fields.
     *
     * @return the loaded record, or a user-facing failure message
     */
    public Resultado<FichaPaciente> cargar() {
        try {
            final FichaPaciente ficha = perfil.ver(sesion, sesion.perfilIdObligatorio());
            nombreCompleto.set(ficha.basicos().nombre() + " " + ficha.basicos().apellido());
            cedula.set(ficha.basicos().cedula().formateada());
            fechaNacimiento.set(String.valueOf(ficha.basicos().fechaNacimiento()));
            telefono.set(ficha.basicos().telefono().valor());
            seguro.set(nuloA(ficha.basicos().nombreSeguro()));
            direccion.set(nuloA(ficha.basicos().direccion()));
            if (ficha.clinicos() != null) {
                estatura.set(ficha.clinicos().estaturaCm() == null ? "" : String.valueOf(ficha.clinicos().estaturaCm()));
                peso.set(ficha.clinicos().pesoLb() == null ? "" : ficha.clinicos().pesoLb().toPlainString());
                tipoSangre.set(ficha.clinicos().tipoSangre());
                enfermedades.set(nuloA(ficha.clinicos().enfermedades()));
                antecedentes.set(nuloA(ficha.clinicos().antecedentes()));
            }
            return Resultado.exito(ficha);
        } catch (ValidacionException | AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (DbException e) {
            LOG.error("Error de base de datos al cargar el perfil", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al cargar el perfil", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }

    /**
     * Saves the edited contact and health data.
     *
     * @return the updated profile, or a user-facing failure message
     */
    public Resultado<Paciente> guardar() {
        try {
            final CambiosPerfilPaciente cambios = new CambiosPerfilPaciente(
                    Telefono.de(Campos.texto(telefono)),
                    Campos.entero(Campos.texto(estatura), "La estatura debe ser un número entero, en centímetros."),
                    Campos.decimal(Campos.texto(peso), "El peso debe ser un número, en libras."),
                    tipoSangre.get(),
                    Campos.texto(seguro),
                    Campos.texto(direccion),
                    Campos.texto(enfermedades),
                    Campos.texto(antecedentes));
            return Resultado.exito(perfil.actualizar(sesion, cambios));
        } catch (ValidacionException | AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (DbException e) {
            LOG.error("Error de base de datos al guardar el perfil", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al guardar el perfil", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }

    private static String nuloA(final String valor) {
        return valor == null ? "" : valor;
    }
}
