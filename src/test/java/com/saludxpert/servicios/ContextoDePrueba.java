package com.saludxpert.servicios;

import com.saludxpert.datos.AuditoriaRepositorio;
import com.saludxpert.datos.CitaRepositorio;
import com.saludxpert.datos.Datos;
import com.saludxpert.datos.DoctorRepositorio;
import com.saludxpert.datos.EspecialidadRepositorio;
import com.saludxpert.datos.PacienteRepositorio;
import com.saludxpert.datos.RecepcionistaRepositorio;
import com.saludxpert.datos.UsuarioRepositorio;
import com.saludxpert.db.Jdbc;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.Especialidad;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.Recepcionista;
import com.saludxpert.seguridad.PasswordService;
import com.saludxpert.seguridad.Sesion;
import java.time.Duration;
import java.time.Instant;

/** Arma todos los servicios sobre una base de pruebas, con BCrypt barato y un reloj controlable. */
final class ContextoDePrueba {

    static final String CLAVE_ADMIN = "Jefatura-Segura-2027";
    static final String CLAVE = "Segura-Clave-2027";

    final Jdbc jdbc;
    final RelojDePrueba reloj = new RelojDePrueba(Instant.parse("2027-01-10T10:00:00Z"));
    final PasswordService passwords = new PasswordService(4);

    final UsuarioRepositorio usuarios;
    final PacienteRepositorio pacientes;
    final DoctorRepositorio doctores;
    final RecepcionistaRepositorio recepcionistas;
    final EspecialidadRepositorio especialidades;
    final CitaRepositorio citas;
    final AuditoriaRepositorio auditoriaRepo;

    final AuditoriaServicio auditoria;
    final AutenticacionServicio autenticacion;
    final RegistroServicio registro;
    final CuentasServicio cuentas;
    final PrimerArranqueServicio primerArranque;
    final FichaPacienteServicio fichas;

    private int contador;

    ContextoDePrueba(final Jdbc jdbc) {
        this.jdbc = jdbc;
        usuarios = new UsuarioRepositorio(jdbc);
        pacientes = new PacienteRepositorio(jdbc);
        doctores = new DoctorRepositorio(jdbc);
        recepcionistas = new RecepcionistaRepositorio(jdbc);
        especialidades = new EspecialidadRepositorio(jdbc);
        citas = new CitaRepositorio(jdbc);
        auditoriaRepo = new AuditoriaRepositorio(jdbc);
        auditoria = new AuditoriaServicio(auditoriaRepo, reloj);
        autenticacion = new AutenticacionServicio(usuarios, pacientes, doctores, recepcionistas, passwords,
                PoliticaBloqueo.POR_DEFECTO, auditoria, reloj);
        registro = new RegistroServicio(jdbc, usuarios, pacientes, doctores, recepcionistas, especialidades,
                passwords, auditoria);
        cuentas = new CuentasServicio(usuarios, passwords, auditoria);
        primerArranque = new PrimerArranqueServicio(jdbc, usuarios, passwords, auditoria);
        fichas = new FichaPacienteServicio(pacientes, citas, auditoria);
    }

    /** Crea el primer administrador e inicia su sesión. */
    Sesion sesionAdmin() {
        primerArranque.crearPrimerAdministrador("admin@saludxpert.com", CLAVE_ADMIN);
        return autenticacion.iniciarSesion("admin@saludxpert.com", CLAVE_ADMIN);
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
