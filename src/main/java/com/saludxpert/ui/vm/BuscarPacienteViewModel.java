package com.saludxpert.ui.vm;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import com.saludxpert.servicios.DatosBasicos;
import com.saludxpert.servicios.FichaPaciente;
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
 * Logic of reception's "find a patient" screen: search by name or cedula and
 * open the basic record of the selected result. Only basic data is exposed
 * (never clinical information), as enforced by {@code PacienteServicio} and
 * {@code FichaPacienteServicio}.
 */
public final class BuscarPacienteViewModel {

    /** What it needs from {@code PacienteServicio} and {@code FichaPacienteServicio}. */
    public interface Pacientes {
        /**
         * @param sesion reception session
         * @param texto  search text (at least 2 characters)
         * @return matching patients as basic data
         */
        List<DatosBasicos> buscar(Sesion sesion, String texto);

        /**
         * @param sesion     reception session
         * @param pacienteId patient whose record is requested
         * @return the record reception is allowed to see (basic data only)
         */
        FichaPaciente ficha(Sesion sesion, long pacienteId);
    }

    private static final Logger LOG = LoggerFactory.getLogger(BuscarPacienteViewModel.class);

    private final Sesion sesion;
    private final Pacientes pacientes;
    private final StringProperty texto = new SimpleStringProperty("");
    private final ObservableList<DatosBasicos> resultados = FXCollections.observableArrayList();
    private final ObjectProperty<FichaPaciente> ficha = new SimpleObjectProperty<>();

    /**
     * @param sesion     reception session
     * @param pacientes  patient operations
     */
    public BuscarPacienteViewModel(final Sesion sesion, final Pacientes pacientes) {
        this.sesion = sesion;
        this.pacientes = pacientes;
    }

    /** @return the search text */
    public StringProperty texto() {
        return texto;
    }

    /** @return matching patients (fill with {@link #buscar()}) */
    public ObservableList<DatosBasicos> resultados() {
        return resultados;
    }

    /** @return the open record, or null */
    public ObjectProperty<FichaPaciente> ficha() {
        return ficha;
    }

    /**
     * Runs the search with the current text.
     *
     * @return the loaded list, or a user-facing failure message
     */
    public Resultado<List<DatosBasicos>> buscar() {
        ficha.set(null);
        try {
            final List<DatosBasicos> encontrados = pacientes.buscar(sesion, texto.get());
            resultados.setAll(encontrados);
            return Resultado.exito(encontrados);
        } catch (ValidacionException | AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (DbException e) {
            LOG.error("Error de base de datos al buscar pacientes", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al buscar pacientes", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }

    /**
     * Opens the record of the selected patient.
     *
     * @param paciente selected basic data
     * @return the loaded record, or a user-facing failure message
     */
    public Resultado<FichaPaciente> ver(final DatosBasicos paciente) {
        try {
            final FichaPaciente abierta = pacientes.ficha(sesion, paciente.id());
            ficha.set(abierta);
            return Resultado.exito(abierta);
        } catch (ValidacionException | AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (DbException e) {
            LOG.error("Error de base de datos al abrir la ficha", e);
            return Resultado.fallo("No se pudo comunicar con la base de datos. Intenta de nuevo.");
        } catch (RuntimeException e) {
            LOG.error("Error inesperado al abrir la ficha", e);
            return Resultado.fallo("Ocurrió un error inesperado. Intenta de nuevo.");
        }
    }
}
