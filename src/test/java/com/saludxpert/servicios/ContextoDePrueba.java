package com.saludxpert.servicios;

import com.saludxpert.datos.AuditoriaRepositorio;
import com.saludxpert.datos.CentroRepositorio;
import com.saludxpert.datos.CitaRepositorio;
import com.saludxpert.datos.ConsultaRepositorio;
import com.saludxpert.datos.Datos;
import com.saludxpert.datos.DoctorRepositorio;
import com.saludxpert.datos.EspecialidadRepositorio;
import com.saludxpert.datos.HorarioDoctorRepositorio;
import com.saludxpert.datos.ListaEsperaRepositorio;
import com.saludxpert.datos.PacienteRepositorio;
import com.saludxpert.datos.RecepcionistaRepositorio;
import com.saludxpert.datos.UsuarioRepositorio;
import com.saludxpert.db.Jdbc;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.Especialidad;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.Recepcionista;
import com.saludxpert.seguridad.ParametrosArgon2;
import com.saludxpert.seguridad.PasswordService;
import com.saludxpert.seguridad.Sesion;
import java.time.Duration;
import java.time.Instant;

/** Arma todos los servicios sobre una base de pruebas, con Argon2id barato y un reloj controlable. */
final class ContextoDePrueba {

    static final String CLAVE_ADMIN = "Jefatura-Segura-2027";
    static final String CLAVE = "Segura-Clave-2027";

    final Jdbc jdbc;
    final RelojDePrueba reloj = new RelojDePrueba(Instant.parse("2027-01-10T10:00:00Z"));
    final PasswordService passwords = new PasswordService(ParametrosArgon2.PRUEBAS);

    final UsuarioRepositorio usuarios;
    final PacienteRepositorio pacientes;
    final DoctorRepositorio doctores;
    final RecepcionistaRepositorio recepcionistas;
    final EspecialidadRepositorio especialidades;
    final CitaRepositorio citas;
    final ConsultaRepositorio consultasRepo;
    final AuditoriaRepositorio auditoriaRepo;
    final CentroRepositorio centroRepo;
    final HorarioDoctorRepositorio horarioDoctorRepo;
    final ListaEsperaRepositorio listaEsperaRepo;

    final AuditoriaServicio auditoria;
    final AutenticacionServicio autenticacion;
    final RegistroServicio registro;
    final CuentasServicio cuentas;
    final PrimerArranqueServicio primerArranque;
    final FichaPacienteServicio fichas;
    final HorarioServicio horarios;
    final CitaServicio citaServicio;
    final ConsultaServicio consultaServicio;
    final ReporteServicio reporteServicio;
    final DirectorioServicio directorio;
    final PacienteServicio pacienteServicio;
    final EspecialidadServicio especialidadServicio;
    final PersonalServicio personal;
    final PerfilServicio perfil;
    final ListaEsperaServicio listaEspera;

    private int contador;

    ContextoDePrueba(final Jdbc jdbc) {
        this.jdbc = jdbc;
        usuarios = new UsuarioRepositorio(jdbc);
        pacientes = new PacienteRepositorio(jdbc);
        doctores = new DoctorRepositorio(jdbc);
        recepcionistas = new RecepcionistaRepositorio(jdbc);
        especialidades = new EspecialidadRepositorio(jdbc);
        citas = new CitaRepositorio(jdbc);
        consultasRepo = new ConsultaRepositorio(jdbc);
        auditoriaRepo = new AuditoriaRepositorio(jdbc);
        centroRepo = new CentroRepositorio(jdbc);
        horarioDoctorRepo = new HorarioDoctorRepositorio(jdbc);
        listaEsperaRepo = new ListaEsperaRepositorio(jdbc);
        auditoria = new AuditoriaServicio(auditoriaRepo, reloj);
        autenticacion = new AutenticacionServicio(usuarios, pacientes, doctores, recepcionistas, passwords,
                PoliticaBloqueo.POR_DEFECTO, auditoria, reloj);
        registro = new RegistroServicio(jdbc, usuarios, pacientes, doctores, recepcionistas, especialidades,
                passwords, auditoria);
        cuentas = new CuentasServicio(usuarios, passwords, auditoria, doctores, citas, centroRepo, reloj);
        primerArranque = new PrimerArranqueServicio(jdbc, usuarios, passwords, auditoria);
        fichas = new FichaPacienteServicio(pacientes, citas, auditoria);
        horarios = new HorarioServicio(centroRepo, horarioDoctorRepo, doctores, citas, auditoria, reloj);
        citaServicio = new CitaServicio(centroRepo, horarioDoctorRepo, doctores, pacientes, citas, auditoria, reloj);
        consultaServicio = new ConsultaServicio(citas, consultasRepo, auditoria);
        reporteServicio = new ReporteServicio(citas);
        directorio = new DirectorioServicio(especialidades, doctores);
        pacienteServicio = new PacienteServicio(pacientes);
        especialidadServicio = new EspecialidadServicio(especialidades, doctores, auditoria);
        personal = new PersonalServicio(doctores, recepcionistas, especialidades, auditoria);
        perfil = new PerfilServicio(pacientes, doctores, recepcionistas, auditoria);
        listaEspera = new ListaEsperaServicio(pacientes, doctores, listaEsperaRepo, auditoria);
    }

    /** Crea el primer administrador e inicia su sesión. */
    Sesion sesionAdmin() {
        primerArranque.crearPrimerAdministrador("admin@saludxpert.com", CLAVE_ADMIN);
        return autenticacion.iniciarSesion("admin@saludxpert.com", CLAVE_ADMIN);
    }

    /**
     * Inicia sesión con la contraseña temporal y la cambia de inmediato por una definitiva, como haría una
     * persona del personal en su primer ingreso. Devuelve una sesión plenamente operativa.
     */
    Sesion activar(final String correo, final String passwordTemporal) {
        final Sesion temporal = autenticacion.iniciarSesion(correo, passwordTemporal);
        return autenticacion.cambiarPassword(temporal, passwordTemporal, CLAVE);
    }

    /** Un número de cédula de 11 dígitos distinto en cada llamada. */
    String cedulaNueva() {
        contador++;
        return String.format("00%09d", 100_000_000 + contador);
    }

    Paciente registrarPaciente(final String correo, final String password) {
        return registro.registrarPaciente(correo, password, Datos.pacienteCompleto(cedulaNueva()));
    }

    Doctor registrarDoctor(final Sesion admin, final String correo) {
        final Especialidad cardio = especialidades.buscarPorNombre("Cardiología").orElseThrow();
        return registro.registrarDoctor(admin, correo, Datos.doctor(cedulaNueva(), cardio.id())).perfil();
    }

    CuentaCreada<Doctor> registrarDoctorConCuenta(final Sesion admin, final String correo) {
        final Especialidad cardio = especialidades.buscarPorNombre("Cardiología").orElseThrow();
        return registro.registrarDoctor(admin, correo, Datos.doctor(cedulaNueva(), cardio.id()));
    }

    CuentaCreada<Recepcionista> registrarRecepcionista(final Sesion admin, final String correo) {
        return registro.registrarRecepcionista(admin, correo, Datos.recepcionista(cedulaNueva()));
    }

    void avanzar(final Duration duracion) {
        reloj.avanzar(duracion);
    }
}
