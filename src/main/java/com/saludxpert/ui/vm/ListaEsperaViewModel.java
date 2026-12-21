package com.saludxpert.ui.vm;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.EsperaDetalle;
import com.saludxpert.dominio.Especialidad;
import com.saludxpert.dominio.ListaEspera;
import com.saludxpert.dominio.NuevaEspera;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import com.saludxpert.servicios.DatosBasicos;
import com.saludxpert.servicios.DoctorPublico;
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
 * Logic of reception's "waiting list" screen: find the patient, choose the
 * specialty (and optionally a doctor), add them to the list and remove entries
 * once they are booked. Every rule is applied by the services.
 */
public final class ListaEsperaViewModel {

    /** What it needs from {@code PacienteServicio}. */
    public interface Pacientes {
        /**
         * @param sesion reception session
         * @param texto  search text
         * @return matching patients as basic data
         */
        List<DatosBasicos> buscar(Sesion sesion, String texto);
    }

    /** What it needs from {@code DirectorioServicio}. */
    public interface Directorio {
        /**
         * @param sesion caller session
         * @return every specialty
         */
        List<Especialidad> especialidades(Sesion sesion);

        /**
         * @param sesion         caller session
         * @param especialidadId specialty filter
         * @return active doctors of that specialty
         */
        List<DoctorPublico> doctoresDeEspecialidad(Sesion sesion, long especialidadId);
    }

    /** What it needs from {@code ListaEsperaServicio}. */
    public interface Espera {
        /**
         * @param sesion reception session
         * @param datos  request data
         * @return the stored request
         */
        ListaEspera agregar(Sesion sesion, NuevaEspera datos);

        /**
         * @param sesion reception session
         * @return the whole waiting list
         */
        List<EsperaDetalle> listar(Sesion sesion);

        /**
         * @param sesion reception session
         * @param id     request to remove
         */
        void quitar(Sesion sesion, long id);
    }

    private static final Logger LOG = LoggerFactory.getLogger(ListaEsperaViewModel.class);

    private final Sesion sesion;
    private final Pacientes pacientes;
    private final Directorio directorio;
    private final Espera espera;
    private final StringProperty textoPaciente = new SimpleStringProperty("");
    private final ObservableList<DatosBasicos> resultados = FXCollections.observableArrayList();
    private final ObjectProperty<DatosBasicos> paciente = new SimpleObjectProperty<>();
    private final ObservableList<Especialidad> especialidades = FXCollections.observableArrayList();
    private final ObservableList<DoctorPublico> doctores = FXCollections.observableArrayList();
    private final ObjectProperty<Especialidad> especialidad = new SimpleObjectProperty<>();
    private final ObjectProperty<DoctorPublico> doctor = new SimpleObjectProperty<>();
    private final StringProperty nota = new SimpleStringProperty("");
    private final ObservableList<EsperaDetalle> lista = FXCollections.observableArrayList();

    /**
     * @param sesion     reception session
     * @param pacientes  patient search
     * @param directorio specialty/doctor directory
     * @param espera     waiting list operations
     */
    public ListaEsperaViewModel(final Sesion sesion, final Pacientes pacientes, final Directorio directorio,
            final Espera espera) {
        this.sesion = sesion;
        this.pacientes = pacientes;
        this.directorio = directorio;
        this.espera = espera;
    }

    /** @return the patient search text */
    public StringProperty textoPaciente() {
        return textoPaciente;
    }

    /** @return patients matching the search text */
    public ObservableList<DatosBasicos> resultados() {
        return resultados;
    }

    /** @return the patient to add to the list */
    public ObjectProperty<DatosBasicos> paciente() {
        return paciente;
    }

    /** @return every specialty */
    public ObservableList<Especialidad> especialidades() {
        return especialidades;
    }

    /** @return doctors of the selected specialty */
    public ObservableList<DoctorPublico> doctores() {
        return doctores;
    }

    /** @return selected specialty */
    public ObjectProperty<Especialidad> especialidad() {
        return especialidad;
    }

    /** @return preferred doctor (may stay empty) */
    public ObjectProperty<DoctorPublico> doctor() {
        return doctor;
    }

    /** @return note for the staff */
    public StringProperty nota() {
        return nota;
    }

    /** @return the loaded waiting list (fill it with {@link #cargarLista()}) */
    public ObservableList<EsperaDetalle> lista() {
        return lista;
    }

    /**
     * Searches patients with the current text.
     *
     * @return the loaded list, or a user-facing failure message
     */
    public Resultado<List<DatosBasicos>> buscarPaciente() {
        paciente.set(null);
        try {
            final List<DatosBasicos> encontrados = pacientes.buscar(sesion, textoPaciente.get());
            resultados.setAll(encontrados);
            return Resultado.exito(encontrados);
        } catch (ValidacionException | AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (RuntimeException e) {
            return inesperado("buscar pacientes", e);
        }
    }

    /**
     * Loads every specialty.
     *
     * @return the loaded list, or a user-facing failure message
     */
    public Resultado<List<Especialidad>> cargarEspecialidades() {
        try {
            final List<Especialidad> todas = directorio.especialidades(sesion);
            especialidades.setAll(todas);
            return Resultado.exito(todas);
        } catch (RuntimeException e) {
            return inesperado("cargar las especialidades", e);
        }
    }

    /**
     * Loads the doctors of the selected specialty, clearing the previous choice.
     *
     * @return the loaded list, or a user-facing failure message
     */
    public Resultado<List<DoctorPublico>> cargarDoctores() {
        doctor.set(null);
        final Especialidad elegida = especialidad.get();
        if (elegida == null) {
            doctores.clear();
            return Resultado.fallo("Selecciona una especialidad.");
        }
        try {
            final List<DoctorPublico> listaDoctores = directorio.doctoresDeEspecialidad(sesion, elegida.id());
            doctores.setAll(listaDoctores);
            return Resultado.exito(listaDoctores);
        } catch (RuntimeException e) {
            return inesperado("cargar los doctores", e);
        }
    }

    /**
     * Adds the selected patient to the waiting list and clears the form.
     *
     * @return a success message, or a user-facing failure message
     */
    public Resultado<String> agregar() {
        if (paciente.get() == null) {
            return Resultado.fallo("Selecciona un paciente.");
        }
        if (especialidad.get() == null) {
            return Resultado.fallo("Selecciona una especialidad.");
        }
        try {
            espera.agregar(sesion, new NuevaEspera(paciente.get().id(), especialidad.get().id(),
                    doctor.get() == null ? null : doctor.get().id(), nota.get()));
            textoPaciente.set("");
            resultados.clear();
            paciente.set(null);
            doctor.set(null);
            nota.set("");
            return Resultado.exito("Paciente agregado a la lista de espera.");
        } catch (ValidacionException | AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (RuntimeException e) {
            return inesperado("agregar a la lista de espera", e);
        }
    }

    /**
     * Reloads the waiting list.
     *
     * @return the loaded list, or a user-facing failure message
     */
    public Resultado<List<EsperaDetalle>> cargarLista() {
        try {
            final List<EsperaDetalle> todas = espera.listar(sesion);
            lista.setAll(todas);
            return Resultado.exito(todas);
        } catch (AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (RuntimeException e) {
            return inesperado("cargar la lista de espera", e);
        }
    }

    /**
     * Removes an entry from the waiting list.
     *
     * @param entrada entry to remove
     * @return a success message, or a user-facing failure message
     */
    public Resultado<String> quitar(final EsperaDetalle entrada) {
        try {
            espera.quitar(sesion, entrada.espera().id());
            return Resultado.exito("Entrada quitada de la lista.");
        } catch (ValidacionException | AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (RuntimeException e) {
            return inesperado("quitar de la lista de espera", e);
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
