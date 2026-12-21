package com.saludxpert.ui.vm;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.Especialidad;
import com.saludxpert.dominio.Genero;
import com.saludxpert.dominio.NuevaRecepcionista;
import com.saludxpert.dominio.NuevoDoctor;
import com.saludxpert.dominio.Recepcionista;
import com.saludxpert.dominio.Rol;
import com.saludxpert.dominio.Cedula;
import com.saludxpert.dominio.Telefono;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import com.saludxpert.servicios.CuentaCreada;
import java.time.LocalDate;
import java.util.ArrayList;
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
 * Logic of the administrator's staff screen: list doctors and receptionists,
 * deactivate/reactivate their accounts, reset a password and create new staff.
 * Every rule (last administrator, own account, duplicate email/cedula) is
 * applied by the services.
 */
public final class PersonalAdminViewModel {

    /**
     * One row of the staff list, independent of the profile type.
     *
     * @param tipo      "Doctor" or "Recepcionista" (display label)
     * @param usuarioId account id, used for account actions
     * @param nombre    full name
     * @param correo    account email
     * @param activo    whether the account can log in
     */
    public record Fila(String tipo, long usuarioId, String nombre, String correo, boolean activo) {

        /**
         * Builds a row from a doctor.
         *
         * @param d doctor profile
         * @return the row
         */
        public static Fila de(final Doctor d) {
            return new Fila("Doctor", d.usuarioId(), d.nombreCompleto(), d.correo().valor(), d.activo());
        }

        /**
         * Builds a row from a receptionist.
         *
         * @param r receptionist profile
         * @return the row
         */
        public static Fila de(final Recepcionista r) {
            return new Fila("Recepcionista", r.usuarioId(), r.nombreCompleto(), r.correo().valor(), r.activo());
        }
    }

    /** What it needs from {@code PersonalServicio} and {@code CuentasServicio}. */
    public interface Personal {
        /**
         * @param sesion administrator session
         * @return every doctor and receptionist as rows
         */
        List<Fila> listar(Sesion sesion);

        /**
         * @param sesion    administrator session
         * @param usuarioId account to deactivate
         * @return unattended appointments left (for doctors), 0 otherwise
         */
        int desactivar(Sesion sesion, long usuarioId);

        /**
         * @param sesion    administrator session
         * @param usuarioId account to reactivate
         */
        void reactivar(Sesion sesion, long usuarioId);

        /**
         * @param sesion    administrator session
         * @param usuarioId account whose password is reset
         * @return the one-time temporary password
         */
        String restablecerPassword(Sesion sesion, long usuarioId);
    }

    /** What it needs from {@code RegistroServicio} and the specialty directory. */
    public interface Altas {
        /**
         * @param sesion administrator session
         * @param correo email of the new doctor
         * @param datos  validated profile data
         * @return the created account, profile and temporary password
         */
        CuentaCreada<Doctor> crearDoctor(Sesion sesion, String correo, NuevoDoctor datos);

        /**
         * @param sesion administrator session
         * @param correo email of the new receptionist
         * @param datos  validated profile data
         * @return the created account, profile and temporary password
         */
        CuentaCreada<Recepcionista> crearRecepcionista(Sesion sesion, String correo, NuevaRecepcionista datos);

        /**
         * @param sesion administrator session
         * @return every specialty
         */
        List<Especialidad> especialidades(Sesion sesion);
    }

    private static final Logger LOG = LoggerFactory.getLogger(PersonalAdminViewModel.class);

    private final Sesion sesion;
    private final Personal personal;
    private final Altas altas;
    private final ObservableList<Fila> filas = FXCollections.observableArrayList();
    private final ObjectProperty<Fila> seleccionada = new SimpleObjectProperty<>();
    private final StringProperty passwordTemporal = new SimpleStringProperty("");

    private final ObservableList<Especialidad> especialidades = FXCollections.observableArrayList();
    private final ObjectProperty<Rol> rol = new SimpleObjectProperty<>(Rol.DOCTOR);
    private final StringProperty correo = new SimpleStringProperty("");
    private final StringProperty nombre = new SimpleStringProperty("");
    private final StringProperty apellidos = new SimpleStringProperty("");
    private final StringProperty cedula = new SimpleStringProperty("");
    private final StringProperty telefono = new SimpleStringProperty("");
    private final ObjectProperty<Genero> genero = new SimpleObjectProperty<>();
    private final ObjectProperty<LocalDate> fechaNacimiento = new SimpleObjectProperty<>();
    private final ObjectProperty<Especialidad> especialidad = new SimpleObjectProperty<>();

    /**
     * @param sesion   administrator session
     * @param personal staff listing and account operations
     * @param altas    staff creation and specialty listing
     */
    public PersonalAdminViewModel(final Sesion sesion, final Personal personal, final Altas altas) {
        this.sesion = sesion;
        this.personal = personal;
        this.altas = altas;
    }

    /** @return the staff rows (fill with {@link #cargar()}) */
    public ObservableList<Fila> filas() {
        return filas;
    }

    /** @return the selected row */
    public ObjectProperty<Fila> seleccionada() {
        return seleccionada;
    }

    /** @return the temporary password after a reset or creation (shown once, then cleared) */
    public StringProperty passwordTemporal() {
        return passwordTemporal;
    }

    /** @return specialties available for the doctor form */
    public ObservableList<Especialidad> especialidades() {
        return especialidades;
    }

    /** @return role being created ({@link Rol#DOCTOR} or {@link Rol#RECEPCIONISTA}) */
    public ObjectProperty<Rol> rol() {
        return rol;
    }

    /** @return email of the new staff account */
    public StringProperty correo() {
        return correo;
    }

    /** @return first name of the new staff member */
    public StringProperty nombre() {
        return nombre;
    }

    /** @return last names of the new staff member */
    public StringProperty apellidos() {
        return apellidos;
    }

    /** @return cedula of the new staff member */
    public StringProperty cedula() {
        return cedula;
    }

    /** @return phone of the new staff member */
    public StringProperty telefono() {
        return telefono;
    }

    /** @return gender of the new staff member */
    public ObjectProperty<Genero> genero() {
        return genero;
    }

    /** @return birth date of the new staff member (optional) */
    public ObjectProperty<LocalDate> fechaNacimiento() {
        return fechaNacimiento;
    }

    /** @return specialty of the new doctor */
    public ObjectProperty<Especialidad> especialidad() {
        return especialidad;
    }

    /**
     * Reloads the staff list.
     *
     * @return the loaded list, or a user-facing failure message
     */
    public Resultado<List<Fila>> cargar() {
        try {
            final List<Fila> todas = personal.listar(sesion);
            filas.setAll(todas);
            return Resultado.exito(todas);
        } catch (AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (RuntimeException e) {
            return inesperado("cargar el personal", e);
        }
    }

    /**
     * Deactivates the selected account.
     *
     * @return a success message (warning about unattended appointments if any),
     *         or a user-facing failure message
     */
    public Resultado<String> desactivar() {
        final Fila fila = seleccionada.get();
        if (fila == null) {
            return Resultado.fallo("Selecciona una persona de la lista.");
        }
        try {
            final int pendientes = personal.desactivar(sesion, fila.usuarioId());
            return Resultado.exito(pendientes == 0
                    ? "Cuenta desactivada."
                    : "Cuenta desactivada. Le quedan " + pendientes
                            + (pendientes == 1 ? " cita activa" : " citas activas") + ": reubícalas o cancélalas.");
        } catch (ValidacionException | AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (RuntimeException e) {
            return inesperado("desactivar la cuenta", e);
        }
    }

    /**
     * Reactivates the selected account.
     *
     * @return a success message, or a user-facing failure message
     */
    public Resultado<String> reactivar() {
        final Fila fila = seleccionada.get();
        if (fila == null) {
            return Resultado.fallo("Selecciona una persona de la lista.");
        }
        try {
            personal.reactivar(sesion, fila.usuarioId());
            return Resultado.exito("Cuenta reactivada.");
        } catch (ValidacionException | AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (RuntimeException e) {
            return inesperado("reactivar la cuenta", e);
        }
    }

    /**
     * Resets the password of the selected account. The temporary password is
     * left in {@link #passwordTemporal()} so the screen can show it once.
     *
     * @return a success message, or a user-facing failure message
     */
    public Resultado<String> restablecerPassword() {
        final Fila fila = seleccionada.get();
        if (fila == null) {
            return Resultado.fallo("Selecciona una persona de la lista.");
        }
        try {
            passwordTemporal.set(personal.restablecerPassword(sesion, fila.usuarioId()));
            return Resultado.exito("Contraseña restablecida. Cópiala ahora: no se vuelve a mostrar.");
        } catch (ValidacionException | AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (RuntimeException e) {
            return inesperado("restablecer la contraseña", e);
        }
    }

    /**
     * Loads the specialties offered in the doctor form.
     *
     * @return the loaded list, or a user-facing failure message
     */
    public Resultado<List<Especialidad>> cargarEspecialidades() {
        try {
            final List<Especialidad> lista = altas.especialidades(sesion);
            especialidades.setAll(lista);
            return Resultado.exito(lista);
        } catch (RuntimeException e) {
            return inesperado("cargar las especialidades", e);
        }
    }

    /**
     * Creates the staff member described by the form (role chosen with
     * {@link #rol()}). The temporary password is left in
     * {@link #passwordTemporal()}.
     *
     * @return a success message, or a user-facing failure message
     */
    public Resultado<String> crear() {
        try {
            final String email = correo.get();
            final String nombreTexto = nombre.get();
            final String apellidosTexto = apellidos.get();
            final Cedula cedulaNueva = Cedula.de(cedula.get());
            final Telefono telefonoNuevo = Telefono.de(telefono.get());
            final Genero generoNuevo = genero.get();
            if (generoNuevo == null) {
                return Resultado.fallo("Selecciona el género.");
            }
            if (rol.get() == Rol.DOCTOR) {
                if (especialidad.get() == null) {
                    return Resultado.fallo("Selecciona una especialidad.");
                }
                final CuentaCreada<Doctor> creada = altas.crearDoctor(sesion, email,
                        new NuevoDoctor(nombreTexto, apellidosTexto, cedulaNueva, telefonoNuevo, generoNuevo,
                                fechaNacimiento.get(), especialidad.get().id()));
                passwordTemporal.set(creada.passwordTemporal());
                limpiar();
                return Resultado.exito("Doctor creado. Contraseña temporal: " + creada.passwordTemporal()
                        + " (cópiala ahora: no se vuelve a mostrar).");
            }
            final CuentaCreada<Recepcionista> creada = altas.crearRecepcionista(sesion, email,
                    new NuevaRecepcionista(nombreTexto, apellidosTexto, cedulaNueva, telefonoNuevo, generoNuevo,
                            fechaNacimiento.get()));
            passwordTemporal.set(creada.passwordTemporal());
            limpiar();
            return Resultado.exito("Recepcionista creada. Contraseña temporal: " + creada.passwordTemporal()
                    + " (cópiala ahora: no se vuelve a mostrar).");
        } catch (ValidacionException | AccesoDenegadoException e) {
            return Resultado.fallo(e.getMessage());
        } catch (RuntimeException e) {
            return inesperado("crear la cuenta del personal", e);
        }
    }

    /** Clears the creation form (keeps the selected role and the specialty list). */
    public void limpiar() {
        correo.set("");
        nombre.set("");
        apellidos.set("");
        cedula.set("");
        telefono.set("");
        genero.set(null);
        fechaNacimiento.set(null);
        especialidad.set(null);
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
