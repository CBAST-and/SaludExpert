package com.saludxpert.ui;

import com.saludxpert.datos.AuditoriaRepositorio;
import com.saludxpert.datos.CentroRepositorio;
import com.saludxpert.datos.CitaRepositorio;
import com.saludxpert.datos.ConsultaRepositorio;
import com.saludxpert.datos.DoctorRepositorio;
import com.saludxpert.datos.EspecialidadRepositorio;
import com.saludxpert.datos.HorarioDoctorRepositorio;
import com.saludxpert.datos.ListaEsperaRepositorio;
import com.saludxpert.datos.PacienteRepositorio;
import com.saludxpert.datos.RecepcionistaRepositorio;
import com.saludxpert.datos.UsuarioRepositorio;
import com.saludxpert.db.Database;
import com.saludxpert.db.Jdbc;
import com.saludxpert.seguridad.PasswordService;
import com.saludxpert.seguridad.SesionActual;
import com.saludxpert.servicios.AuditoriaServicio;
import com.saludxpert.servicios.AutenticacionServicio;
import com.saludxpert.servicios.CitaServicio;
import com.saludxpert.servicios.ConsultaServicio;
import com.saludxpert.servicios.CuentasServicio;
import com.saludxpert.servicios.DirectorioServicio;
import com.saludxpert.servicios.EspecialidadServicio;
import com.saludxpert.servicios.FichaPacienteServicio;
import com.saludxpert.servicios.HorarioServicio;
import com.saludxpert.servicios.ListaEsperaServicio;
import com.saludxpert.servicios.PacienteServicio;
import com.saludxpert.servicios.PerfilServicio;
import com.saludxpert.servicios.PersonalServicio;
import com.saludxpert.servicios.PoliticaBloqueo;
import com.saludxpert.servicios.PrimerArranqueServicio;
import com.saludxpert.servicios.RegistroServicio;
import com.saludxpert.servicios.ReporteServicio;
import java.time.Clock;

/**
 * Composition root: wires every repository and service once and hands them to
 * the screens. It is the only place where it is decided what each service is
 * built with.
 */
public final class Servicios implements AutoCloseable {

    /** Open database; closing this object closes it. */
    public final Database database;
    /** Session of the person using the application right now. */
    public final SesionActual sesion = new SesionActual();

    public final AuditoriaServicio auditoria;
    public final AutenticacionServicio autenticacion;
    public final PrimerArranqueServicio primerArranque;
    public final RegistroServicio registro;
    public final CuentasServicio cuentas;
    public final HorarioServicio horarios;
    public final CitaServicio citas;
    public final ConsultaServicio consultas;
    public final DirectorioServicio directorio;
    public final PacienteServicio pacientes;
    public final ListaEsperaServicio listaEspera;
    public final FichaPacienteServicio fichas;
    public final PerfilServicio perfil;
    public final EspecialidadServicio especialidades;
    public final PersonalServicio personal;
    public final ReporteServicio reportes;

    /**
     * @param database open database (migrations already applied)
     * @param reloj    clock shared by all services
     */
    public Servicios(final Database database, final Clock reloj) {
        this.database = database;
        final Jdbc jdbc = new Jdbc(database.dataSource());
        final PasswordService passwords = PasswordService.produccion();

        final UsuarioRepositorio usuarios = new UsuarioRepositorio(jdbc);
        final PacienteRepositorio pacientesRepo = new PacienteRepositorio(jdbc);
        final DoctorRepositorio doctores = new DoctorRepositorio(jdbc);
        final RecepcionistaRepositorio recepcionistas = new RecepcionistaRepositorio(jdbc);
        final EspecialidadRepositorio especialidadesRepo = new EspecialidadRepositorio(jdbc);
        final CitaRepositorio citasRepo = new CitaRepositorio(jdbc);
        final ConsultaRepositorio consultasRepo = new ConsultaRepositorio(jdbc);
        final CentroRepositorio centro = new CentroRepositorio(jdbc);
        final HorarioDoctorRepositorio horarioDoctor = new HorarioDoctorRepositorio(jdbc);
        final ListaEsperaRepositorio listaEsperaRepo = new ListaEsperaRepositorio(jdbc);

        auditoria = new AuditoriaServicio(new AuditoriaRepositorio(jdbc), reloj);
        autenticacion = new AutenticacionServicio(usuarios, pacientesRepo, doctores, recepcionistas, passwords,
                PoliticaBloqueo.POR_DEFECTO, auditoria, reloj);
        primerArranque = new PrimerArranqueServicio(jdbc, usuarios, passwords, auditoria);
        registro = new RegistroServicio(jdbc, usuarios, pacientesRepo, doctores, recepcionistas, especialidadesRepo,
                passwords, auditoria);
        cuentas = new CuentasServicio(usuarios, passwords, auditoria, doctores, citasRepo, centro, reloj);
        horarios = new HorarioServicio(centro, horarioDoctor, doctores, citasRepo, auditoria, reloj);
        citas = new CitaServicio(centro, horarioDoctor, doctores, pacientesRepo, citasRepo, auditoria, reloj);
        consultas = new ConsultaServicio(citasRepo, consultasRepo, auditoria);
        directorio = new DirectorioServicio(especialidadesRepo, doctores);
        pacientes = new PacienteServicio(pacientesRepo);
        listaEspera = new ListaEsperaServicio(pacientesRepo, doctores, listaEsperaRepo, auditoria);
        fichas = new FichaPacienteServicio(pacientesRepo, citasRepo, auditoria);
        perfil = new PerfilServicio(pacientesRepo, doctores, recepcionistas, auditoria);
        especialidades = new EspecialidadServicio(especialidadesRepo, doctores, auditoria);
        personal = new PersonalServicio(doctores, recepcionistas, especialidadesRepo, auditoria);
        reportes = new ReporteServicio(citasRepo);
    }

    @Override
    public void close() {
        database.close();
    }
}
