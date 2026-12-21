package com.saludxpert.servicios;

import com.saludxpert.datos.DoctorRepositorio;
import com.saludxpert.datos.EspecialidadRepositorio;
import com.saludxpert.datos.PacienteRepositorio;
import com.saludxpert.datos.RecepcionistaRepositorio;
import com.saludxpert.datos.UsuarioRepositorio;
import com.saludxpert.db.ClaveDuplicadaException;
import com.saludxpert.db.Jdbc;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.NuevaRecepcionista;
import com.saludxpert.dominio.NuevoDoctor;
import com.saludxpert.dominio.NuevoPaciente;
import com.saludxpert.dominio.NuevoUsuario;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.PasswordHash;
import com.saludxpert.dominio.Recepcionista;
import com.saludxpert.dominio.Rol;
import com.saludxpert.dominio.Usuario;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.GeneradorPassword;
import com.saludxpert.seguridad.PasswordService;
import com.saludxpert.seguridad.Permiso;
import com.saludxpert.seguridad.PoliticaPassword;
import com.saludxpert.seguridad.Sesion;
import java.util.function.Function;

/**
 * Account creation. Account and profile are created together or not at all
 * (unlike v1, which could leave one without the other). The role is fixed by the
 * system: nobody can register as doctor, receptionist or administrator on their
 * own, not even by using an email with a certain suffix.
 */
public final class RegistroServicio {

    private static final String ENTIDAD = "usuarios";

    private final Jdbc jdbc;
    private final UsuarioRepositorio usuarios;
    private final PacienteRepositorio pacientes;
    private final DoctorRepositorio doctores;
    private final RecepcionistaRepositorio recepcionistas;
    private final EspecialidadRepositorio especialidades;
    private final PasswordService passwords;
    private final AuditoriaServicio auditoria;

    /**
     * @param jdbc           transactions (account + profile are atomic)
     * @param usuarios       account storage
     * @param pacientes      patient profiles
     * @param doctores       doctor profiles
     * @param recepcionistas receptionist profiles
     * @param especialidades specialty catalog
     * @param passwords      hashing service
     * @param auditoria      audit trail
     */
    public RegistroServicio(final Jdbc jdbc, final UsuarioRepositorio usuarios, final PacienteRepositorio pacientes,
            final DoctorRepositorio doctores, final RecepcionistaRepositorio recepcionistas,
            final EspecialidadRepositorio especialidades, final PasswordService passwords,
            final AuditoriaServicio auditoria) {
        this.jdbc = jdbc;
        this.usuarios = usuarios;
        this.pacientes = pacientes;
        this.doctores = doctores;
        this.recepcionistas = recepcionistas;
        this.especialidades = especialidades;
        this.passwords = passwords;
        this.auditoria = auditoria;
    }

    private record Par<T>(Usuario cuenta, T perfil) {
    }

    /**
     * Patient self-registration from the registration screen (no session).
     *
     * @param correoTexto email chosen by the patient
     * @param password    plain-text password (validated by the policy)
     * @param datos       validated profile data
     * @return the created patient profile
     * @throws ValidacionException on invalid data, weak password, or an email or
     *         cedula already registered
     */
    public Paciente registrarPaciente(final String correoTexto, final String password, final NuevoPaciente datos) {
        final Correo correo = Correo.de(correoTexto);
        PoliticaPassword.validar(password, correo);
        if (usuarios.existeCorreo(correo)) {
            throw new ValidacionException("Ya existe una cuenta con ese correo.");
        }
        if (pacientes.buscarPorCedula(datos.cedula()).isPresent()) {
            throw new ValidacionException("Ya existe un paciente con esa cédula.");
        }
        final PasswordHash hash = passwords.hash(password);
        final Par<Paciente> creado = crear(() -> jdbc.inTransaction(() -> {
            final Usuario cuenta = usuarios.insertar(new NuevoUsuario(correo, hash, Rol.PACIENTE, false));
            return new Par<>(cuenta, pacientes.insertar(cuenta.id(), datos));
        }));
        auditoria.registrar(creado.cuenta().id(), AccionAuditoria.CREAR_CUENTA, ENTIDAD, creado.cuenta().id(),
                "autorregistro de paciente");
        return creado.perfil();
    }

    /**
     * Creates a doctor account with a temporary password (administrator only).
     *
     * @param admin       administrator session
     * @param correoTexto email of the new doctor
     * @param datos       validated profile data
     * @return the created profile, account and one-time temporary password
     * @throws ValidacionException if the email is taken or the specialty does not exist
     */
    public CuentaCreada<Doctor> registrarDoctor(final Sesion admin, final String correoTexto, final NuevoDoctor datos) {
        admin.exigir(Permiso.GESTIONAR_DOCTORES);
        if (especialidades.buscarPorId(datos.especialidadId()).isEmpty()) {
            throw new ValidacionException("La especialidad seleccionada no existe.");
        }
        return crearPersonal(admin, correoTexto, Rol.DOCTOR, id -> doctores.insertar(id, datos), "doctor");
    }

    /**
     * Creates a receptionist account with a temporary password (administrator only).
     *
     * @param admin       administrator session
     * @param correoTexto email of the new receptionist
     * @param datos       validated profile data
     * @return the created profile, account and one-time temporary password
     * @throws ValidacionException if the email is taken
     */
    public CuentaCreada<Recepcionista> registrarRecepcionista(final Sesion admin, final String correoTexto,
            final NuevaRecepcionista datos) {
        admin.exigir(Permiso.GESTIONAR_RECEPCIONISTAS);
        return crearPersonal(admin, correoTexto, Rol.RECEPCIONISTA, id -> recepcionistas.insertar(id, datos),
                "recepcionista");
    }

    /** Shared staff-creation path: account with temporary password + profile, atomically. */
    private <T> CuentaCreada<T> crearPersonal(final Sesion admin, final String correoTexto, final Rol rol,
            final Function<Long, T> crearPerfil, final String descripcion) {
        final Correo correo = Correo.de(correoTexto);
        if (usuarios.existeCorreo(correo)) {
            throw new ValidacionException("Ya existe una cuenta con ese correo.");
        }
        final String temporal = GeneradorPassword.temporal();
        final PasswordHash hash = passwords.hash(temporal);
        final Par<T> creado = crear(() -> jdbc.inTransaction(() -> {
            final Usuario cuenta = usuarios.insertar(new NuevoUsuario(correo, hash, rol, true));
            return new Par<>(cuenta, crearPerfil.apply(cuenta.id()));
        }));
        auditoria.registrar(admin.usuarioId(), AccionAuditoria.CREAR_CUENTA, ENTIDAD, creado.cuenta().id(), descripcion);
        return new CuentaCreada<>(creado.perfil(), creado.cuenta(), temporal);
    }

    /** Translates a duplicate-key error into the user-facing validation message. */
    private static <T> T crear(final java.util.function.Supplier<T> alta) {
        try {
            return alta.get();
        } catch (ClaveDuplicadaException e) {
            throw new ValidacionException("El correo o la cédula ya están registrados.");
        }
    }
}
