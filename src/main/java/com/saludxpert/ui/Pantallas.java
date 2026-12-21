package com.saludxpert.ui;

import com.saludxpert.dominio.CambiosPerfilPaciente;
import com.saludxpert.dominio.Cita;
import com.saludxpert.dominio.CitaDetalle;
import com.saludxpert.dominio.CitasPorDia;
import com.saludxpert.dominio.CitasPorDoctor;
import com.saludxpert.dominio.Consulta;
import com.saludxpert.dominio.DiaCerrado;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.Especialidad;
import com.saludxpert.dominio.EsperaDetalle;
import com.saludxpert.dominio.ListaEspera;
import com.saludxpert.dominio.NuevaConsulta;
import com.saludxpert.dominio.NuevaEspecialidad;
import com.saludxpert.dominio.NuevaEspera;
import com.saludxpert.dominio.NuevaRecepcionista;
import com.saludxpert.dominio.NuevoDoctor;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.Recepcionista;
import com.saludxpert.dominio.Telefono;
import com.saludxpert.dominio.TramoHorario;
import com.saludxpert.seguridad.Sesion;
import com.saludxpert.servicios.CuentaCreada;
import com.saludxpert.servicios.DatosBasicos;
import com.saludxpert.servicios.DoctorPublico;
import com.saludxpert.servicios.FichaPaciente;
import com.saludxpert.ui.vistas.Seccion;
import com.saludxpert.ui.vistas.VistaAgendaDoctor;
import com.saludxpert.ui.vistas.VistaAgendarCita;
import com.saludxpert.ui.vistas.VistaAgendarParaPaciente;
import com.saludxpert.ui.vistas.VistaAuditoria;
import com.saludxpert.ui.vistas.VistaBuscarPaciente;
import com.saludxpert.ui.vistas.VistaCentroAdmin;
import com.saludxpert.ui.vistas.VistaCitasDelDia;
import com.saludxpert.ui.vistas.VistaDiasCerrados;
import com.saludxpert.ui.vistas.VistaEspecialidades;
import com.saludxpert.ui.vistas.VistaHorarioDoctorAdmin;
import com.saludxpert.ui.vistas.VistaListaEspera;
import com.saludxpert.ui.vistas.VistaMiPerfil;
import com.saludxpert.ui.vistas.VistaMisCitas;
import com.saludxpert.ui.vistas.VistaMisConsultas;
import com.saludxpert.ui.vistas.VistaPersonalAdmin;
import com.saludxpert.ui.vistas.VistaReportes;
import com.saludxpert.ui.vistas.VistaTelefono;
import com.saludxpert.ui.vm.AgendaDoctorViewModel;
import com.saludxpert.ui.vm.AgendarCitaViewModel;
import com.saludxpert.ui.vm.AgendarParaPacienteViewModel;
import com.saludxpert.ui.vm.AuditoriaViewModel;
import com.saludxpert.ui.vm.BuscarPacienteViewModel;
import com.saludxpert.ui.vm.CitasDelDiaViewModel;
import com.saludxpert.ui.vm.ConfiguracionCentroViewModel;
import com.saludxpert.ui.vm.DiasCerradosViewModel;
import com.saludxpert.ui.vm.EspecialidadesViewModel;
import com.saludxpert.ui.vm.HorarioDoctorAdminViewModel;
import com.saludxpert.ui.vm.ListaEsperaViewModel;
import com.saludxpert.ui.vm.MiPerfilViewModel;
import com.saludxpert.ui.vm.MisCitasViewModel;
import com.saludxpert.ui.vm.MisConsultasViewModel;
import com.saludxpert.ui.vm.PersonalAdminViewModel;
import com.saludxpert.ui.vm.ReportesViewModel;
import com.saludxpert.ui.vm.TelefonoViewModel;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Builds the sections the main panel offers to each role, adapting the real
 * services to the small interfaces the view models depend on (so the view
 * models stay testable without a database).
 */
final class Pantallas {

    private Pantallas() {
    }

    /**
     * @param sesion    current session
     * @param servicios composition root with all services
     * @return the sections for that role; empty while a role's screens are not built yet
     */
    static List<Seccion> para(final Sesion sesion, final Servicios servicios) {
        return switch (sesion.rol()) {
            case PACIENTE -> List.of(agendarCita(sesion, servicios), misCitas(sesion, servicios),
                    misConsultas(sesion, servicios), miPerfil(sesion, servicios));
            case DOCTOR -> List.of(agendaDoctor(sesion, servicios), miTelefono(sesion, servicios));
            case RECEPCIONISTA -> List.of(citasDelDia(sesion, servicios), buscarPaciente(sesion, servicios),
                    agendarParaPaciente(sesion, servicios), listaEspera(sesion, servicios),
                    miTelefono(sesion, servicios));
            case ADMIN -> List.of(centro(sesion, servicios), diasCerrados(sesion, servicios),
                    horarioDoctor(sesion, servicios), personal(sesion, servicios),
                    auditoria(sesion, servicios), reportes(sesion, servicios), especialidades(sesion, servicios));
        };
    }

    private static Seccion personal(final Sesion sesion, final Servicios servicios) {
        return new Seccion("Personal", () -> new VistaPersonalAdmin(new PersonalAdminViewModel(sesion,
                new PersonalAdminViewModel.Personal() {
                    @Override
                    public List<PersonalAdminViewModel.Fila> listar(final Sesion s) {
                        final List<PersonalAdminViewModel.Fila> filas = new ArrayList<>();
                        servicios.personal.doctores(s).forEach(d -> filas.add(PersonalAdminViewModel.Fila.de(d)));
                        servicios.personal.recepcionistas(s).forEach(r -> filas.add(PersonalAdminViewModel.Fila.de(r)));
                        return filas;
                    }

                    @Override
                    public int desactivar(final Sesion s, final long usuarioId) {
                        return servicios.cuentas.desactivar(s, usuarioId);
                    }

                    @Override
                    public void reactivar(final Sesion s, final long usuarioId) {
                        servicios.cuentas.reactivar(s, usuarioId);
                    }

                    @Override
                    public String restablecerPassword(final Sesion s, final long usuarioId) {
                        return servicios.cuentas.restablecerPassword(s, usuarioId);
                    }
                },
                new PersonalAdminViewModel.Altas() {
                    @Override
                    public CuentaCreada<Doctor> crearDoctor(final Sesion s, final String correo,
                            final NuevoDoctor datos) {
                        return servicios.registro.registrarDoctor(s, correo, datos);
                    }

                    @Override
                    public CuentaCreada<Recepcionista> crearRecepcionista(final Sesion s, final String correo,
                            final NuevaRecepcionista datos) {
                        return servicios.registro.registrarRecepcionista(s, correo, datos);
                    }

                    @Override
                    public List<Especialidad> especialidades(final Sesion s) {
                        return servicios.directorio.especialidades(s);
                    }
                })));
    }

    private static Seccion miTelefono(final Sesion sesion, final Servicios servicios) {
        return new Seccion("Mi teléfono", () -> new VistaTelefono(new TelefonoViewModel(sesion,
                new TelefonoViewModel.PerfilTelefono() {
                    @Override
                    public Telefono actual(final Sesion s) {
                        return servicios.perfil.miTelefono(s);
                    }

                    @Override
                    public void cambiar(final Sesion s, final Telefono telefono) {
                        servicios.perfil.cambiarMiTelefono(s, telefono);
                    }
                })));
    }

    private static Seccion horarioDoctor(final Sesion sesion, final Servicios servicios) {
        return new Seccion("Horario por doctor", () -> new VistaHorarioDoctorAdmin(
                new HorarioDoctorAdminViewModel(sesion, new HorarioDoctorAdminViewModel.Horarios() {
                    @Override
                    public List<Doctor> doctores(final Sesion s) {
                        return servicios.personal.doctores(s);
                    }

                    @Override
                    public List<TramoHorario> tramos(final Sesion s, final long doctorId) {
                        return servicios.horarios.horarioDoctor(s, doctorId);
                    }

                    @Override
                    public void guardar(final Sesion s, final long doctorId, final List<TramoHorario> tramos) {
                        servicios.horarios.establecerHorarioDoctor(s, doctorId, tramos);
                    }
                })));
    }

    private static Seccion diasCerrados(final Sesion sesion, final Servicios servicios) {
        return new Seccion("Días cerrados", () -> new VistaDiasCerrados(new DiasCerradosViewModel(sesion,
                new DiasCerradosViewModel.DiasCerrados() {
                    @Override
                    public List<DiaCerrado> listar(final Sesion s, final LocalDate desde, final LocalDate hasta) {
                        return servicios.horarios.diasCerrados(s, desde, hasta);
                    }

                    @Override
                    public int cerrar(final Sesion s, final LocalDate fecha, final String motivo) {
                        return servicios.horarios.cerrarDia(s, fecha, motivo);
                    }

                    @Override
                    public void reabrir(final Sesion s, final LocalDate fecha) {
                        servicios.horarios.reabrirDia(s, fecha);
                    }
                })));
    }

    private static Seccion centro(final Sesion sesion, final Servicios servicios) {
        return new Seccion("Centro y horario", () -> new VistaCentroAdmin(() -> new ConfiguracionCentroViewModel(
                servicios.horarios.configuracion(sesion), servicios.horarios.horarioCentro(sesion),
                (configuracion, horario) -> {
                    // Two calls, not one transaction: if the second fails, the schedule is
                    // already saved and retrying is safe.
                    servicios.horarios.establecerHorarioCentro(sesion, horario);
                    servicios.horarios.actualizarConfiguracion(sesion, configuracion);
                })));
    }

    private static Seccion agendaDoctor(final Sesion sesion, final Servicios servicios) {
        return new Seccion("Agenda del día", () -> new VistaAgendaDoctor(new AgendaDoctorViewModel(sesion,
                new AgendaDoctorViewModel.Agenda() {
                    @Override
                    public List<CitaDetalle> delDia(final Sesion s, final LocalDate fecha) {
                        return servicios.citas.agendaDelDoctor(s, fecha);
                    }

                    @Override
                    public void iniciar(final Sesion s, final long citaId) {
                        servicios.citas.iniciarAtencion(s, citaId);
                    }

                    @Override
                    public void finalizar(final Sesion s, final long citaId) {
                        servicios.citas.finalizarAtencion(s, citaId);
                    }

                    @Override
                    public void cancelar(final Sesion s, final long citaId, final String motivo) {
                        servicios.citas.cancelar(s, citaId, motivo);
                    }

                    @Override
                    public FichaPaciente ficha(final Sesion s, final long pacienteId) {
                        return servicios.fichas.ver(s, pacienteId);
                    }

                    @Override
                    public Optional<Consulta> consulta(final Sesion s, final long citaId) {
                        return servicios.consultas.deCita(s, citaId);
                    }

                    @Override
                    public Consulta registrarConsulta(final Sesion s, final long citaId,
                            final NuevaConsulta datos) {
                        return servicios.consultas.registrar(s, citaId, datos);
                    }
                })));
    }

    private static Seccion auditoria(final Sesion sesion, final Servicios servicios) {
        return new Seccion("Auditoría", () -> new VistaAuditoria(new AuditoriaViewModel(sesion,
                (s, limite) -> servicios.auditoria.listarRecientes(s, limite))));
    }

    private static Seccion reportes(final Sesion sesion, final Servicios servicios) {
        return new Seccion("Reportes", () -> new VistaReportes(new ReportesViewModel(sesion,
                new ReportesViewModel.Reportes() {
                    @Override
                    public List<CitasPorDoctor> porDoctor(final Sesion s, final LocalDate desde,
                            final LocalDate hasta) {
                        return servicios.reportes.porDoctor(s, desde, hasta);
                    }

                    @Override
                    public List<CitasPorDia> porDia(final Sesion s, final LocalDate desde, final LocalDate hasta) {
                        return servicios.reportes.porDia(s, desde, hasta);
                    }
                })));
    }

    private static Seccion especialidades(final Sesion sesion, final Servicios servicios) {
        return new Seccion("Especialidades", () -> new VistaEspecialidades(new EspecialidadesViewModel(sesion,
                new EspecialidadesViewModel.Especialidades() {
                    @Override
                    public List<Especialidad> listar(final Sesion s) {
                        return servicios.directorio.especialidades(s);
                    }

                    @Override
                    public Especialidad crear(final Sesion s, final NuevaEspecialidad datos) {
                        return servicios.especialidades.crear(s, datos);
                    }

                    @Override
                    public Especialidad editar(final Sesion s, final long id, final NuevaEspecialidad datos) {
                        return servicios.especialidades.editar(s, id, datos);
                    }

                    @Override
                    public void eliminar(final Sesion s, final long id) {
                        servicios.especialidades.eliminar(s, id);
                    }
                })));
    }

    private static Seccion citasDelDia(final Sesion sesion, final Servicios servicios) {
        return new Seccion("Citas del día", () -> new VistaCitasDelDia(new CitasDelDiaViewModel(sesion,
                new CitasDelDiaViewModel.CitasDelDia() {
                    @Override
                    public List<CitaDetalle> delDia(final Sesion s, final LocalDate fecha) {
                        return servicios.citas.citasDelDia(s, fecha);
                    }

                    @Override
                    public void cancelar(final Sesion s, final long citaId, final String motivo) {
                        servicios.citas.cancelar(s, citaId, motivo);
                    }

                    @Override
                    public List<LocalTime> franjas(final Sesion s, final long doctorId, final LocalDate fecha) {
                        return servicios.citas.franjasDisponibles(s, doctorId, fecha);
                    }

                    @Override
                    public Cita reprogramar(final Sesion s, final long citaId, final LocalDate nuevaFecha,
                            final LocalTime nuevaHora) {
                        return servicios.citas.reprogramar(s, citaId, nuevaFecha, nuevaHora);
                    }
                })));
    }

    private static Seccion listaEspera(final Sesion sesion, final Servicios servicios) {
        return new Seccion("Lista de espera", () -> new VistaListaEspera(new ListaEsperaViewModel(sesion,
                (s, texto) -> servicios.pacientes.buscar(s, texto),
                new ListaEsperaViewModel.Directorio() {
                    @Override
                    public List<Especialidad> especialidades(final Sesion s) {
                        return servicios.directorio.especialidades(s);
                    }

                    @Override
                    public List<DoctorPublico> doctoresDeEspecialidad(final Sesion s, final long especialidadId) {
                        return servicios.directorio.doctoresDeEspecialidad(s, especialidadId);
                    }
                },
                new ListaEsperaViewModel.Espera() {
                    @Override
                    public ListaEspera agregar(final Sesion s, final NuevaEspera datos) {
                        return servicios.listaEspera.agregar(s, datos);
                    }

                    @Override
                    public List<EsperaDetalle> listar(final Sesion s) {
                        return servicios.listaEspera.listar(s);
                    }

                    @Override
                    public void quitar(final Sesion s, final long id) {
                        servicios.listaEspera.quitar(s, id);
                    }
                })));
    }

    private static Seccion buscarPaciente(final Sesion sesion, final Servicios servicios) {
        return new Seccion("Buscar paciente", () -> new VistaBuscarPaciente(new BuscarPacienteViewModel(sesion,
                new BuscarPacienteViewModel.Pacientes() {
                    @Override
                    public List<DatosBasicos> buscar(final Sesion s, final String texto) {
                        return servicios.pacientes.buscar(s, texto);
                    }

                    @Override
                    public FichaPaciente ficha(final Sesion s, final long pacienteId) {
                        return servicios.fichas.ver(s, pacienteId);
                    }
                })));
    }

    private static Seccion agendarParaPaciente(final Sesion sesion, final Servicios servicios) {
        return new Seccion("Agendar para un paciente", () -> new VistaAgendarParaPaciente(
                new AgendarParaPacienteViewModel(sesion,
                        (s, texto) -> servicios.pacientes.buscar(s, texto),
                        new AgendarParaPacienteViewModel.Directorio() {
                            @Override
                            public List<Especialidad> especialidades(final Sesion s) {
                                return servicios.directorio.especialidades(s);
                            }

                            @Override
                            public List<DoctorPublico> doctoresDeEspecialidad(final Sesion s, final long especialidadId) {
                                return servicios.directorio.doctoresDeEspecialidad(s, especialidadId);
                            }
                        },
                        new AgendarParaPacienteViewModel.Reserva() {
                            @Override
                            public List<LocalTime> franjas(final Sesion s, final long doctorId, final LocalDate fecha) {
                                return servicios.citas.franjasDisponibles(s, doctorId, fecha);
                            }

                            @Override
                            public Cita agendar(final Sesion s, final long pacienteId, final long doctorId,
                                    final LocalDate fecha, final LocalTime hora, final String motivo) {
                                return servicios.citas.agendarParaPaciente(s, pacienteId, doctorId, fecha, hora, motivo);
                            }
                        })));
    }

    private static Seccion agendarCita(final Sesion sesion, final Servicios servicios) {
        return new Seccion("Agendar cita", () -> new VistaAgendarCita(new AgendarCitaViewModel(sesion,
                new AgendarCitaViewModel.Directorio() {
                    @Override
                    public List<Especialidad> especialidades(final Sesion s) {
                        return servicios.directorio.especialidades(s);
                    }

                    @Override
                    public List<DoctorPublico> doctoresDeEspecialidad(final Sesion s, final long especialidadId) {
                        return servicios.directorio.doctoresDeEspecialidad(s, especialidadId);
                    }
                },
                new AgendarCitaViewModel.Reserva() {
                    @Override
                    public List<LocalTime> franjas(final Sesion s, final long doctorId, final LocalDate fecha) {
                        return servicios.citas.franjasDisponibles(s, doctorId, fecha);
                    }

                    @Override
                    public Cita agendar(final Sesion s, final long doctorId, final LocalDate fecha,
                            final LocalTime hora, final String motivo) {
                        return servicios.citas.agendarComoPaciente(s, doctorId, fecha, hora, motivo);
                    }
                })));
    }

    private static Seccion misCitas(final Sesion sesion, final Servicios servicios) {
        return new Seccion("Mis citas", () -> new VistaMisCitas(new MisCitasViewModel(sesion,
                new MisCitasViewModel.CitasPropias() {
                    @Override
                    public List<CitaDetalle> listar(final Sesion s) {
                        return servicios.citas.misCitas(s);
                    }

                    @Override
                    public void cancelar(final Sesion s, final long citaId, final String motivo) {
                        servicios.citas.cancelar(s, citaId, motivo);
                    }

                    @Override
                    public List<LocalTime> franjas(final Sesion s, final long doctorId, final LocalDate fecha) {
                        return servicios.citas.franjasDisponibles(s, doctorId, fecha);
                    }

                    @Override
                    public Cita reprogramar(final Sesion s, final long citaId, final LocalDate nuevaFecha,
                            final LocalTime nuevaHora) {
                        return servicios.citas.reprogramar(s, citaId, nuevaFecha, nuevaHora);
                    }
                })));
    }

    private static Seccion misConsultas(final Sesion sesion, final Servicios servicios) {
        return new Seccion("Mis consultas", () -> new VistaMisConsultas(new MisConsultasViewModel(sesion,
                s -> servicios.consultas.misConsultas(s))));
    }

    private static Seccion miPerfil(final Sesion sesion, final Servicios servicios) {
        return new Seccion("Mi perfil", () -> new VistaMiPerfil(new MiPerfilViewModel(sesion,
                new MiPerfilViewModel.PerfilPropio() {
                    @Override
                    public FichaPaciente ver(final Sesion s, final long pacienteId) {
                        return servicios.fichas.ver(s, pacienteId);
                    }

                    @Override
                    public Paciente actualizar(final Sesion s, final CambiosPerfilPaciente cambios) {
                        return servicios.perfil.actualizarPerfilPaciente(s, cambios);
                    }
                })));
    }
}
