package com.saludxpert.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.CambiosPerfilPaciente;
import com.saludxpert.dominio.Cedula;
import com.saludxpert.dominio.Cita;
import com.saludxpert.dominio.CitaDetalle;
import com.saludxpert.dominio.Consulta;
import com.saludxpert.dominio.ConsultaDetalle;
import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.Especialidad;
import com.saludxpert.dominio.EstadoCita;
import com.saludxpert.dominio.Genero;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.Rol;
import com.saludxpert.dominio.Telefono;
import com.saludxpert.dominio.TipoSangre;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.Sesion;
import com.saludxpert.servicios.DatosBasicos;
import com.saludxpert.servicios.DatosClinicos;
import com.saludxpert.servicios.DoctorPublico;
import com.saludxpert.servicios.FichaPaciente;
import com.saludxpert.ui.vm.AgendarCitaViewModel;
import com.saludxpert.ui.vm.MiPerfilViewModel;
import com.saludxpert.ui.vm.MisCitasViewModel;
import com.saludxpert.ui.vm.MisConsultasViewModel;
import com.saludxpert.ui.vm.Resultado;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The patient screens' logic is tested on its own, without opening any window. */
class PacienteViewModelsTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2027, 1, 10, 10, 0);
    private static final Especialidad CARDIO = new Especialidad(1, "Cardiología", null);
    private static final DoctorPublico LUIS = new DoctorPublico(10, "Luis", "Gómez", CARDIO);
    private static final LocalDate DIA = LocalDate.of(2027, 1, 11);
    private static final LocalTime HORA = LocalTime.of(9, 0);

    private static Sesion sesion() {
        return new Sesion(1, Correo.de("ana@correo.com"), Rol.PACIENTE, 7L, false, AHORA);
    }

    private static String mensaje(final Resultado<?> r) {
        return assertInstanceOf(Resultado.Fallo.class, r).mensaje();
    }

    private static Cita cita() {
        return new Cita(5, 7, 10, DIA, HORA, "Control", EstadoCita.PENDIENTE, null, AHORA);
    }

    private static CitaDetalle detalle() {
        return new CitaDetalle(cita(), "Ana Pérez", "Luis Gómez", "Cardiología");
    }

    // ------------------------------------------------------------------------- agendar cita

    private static AgendarCitaViewModel agendar(final AgendarCitaViewModel.Directorio directorio,
            final AgendarCitaViewModel.Reserva reserva) {
        return new AgendarCitaViewModel(sesion(), directorio, reserva);
    }

    private static AgendarCitaViewModel.Directorio directorio(final List<Especialidad> especialidades,
            final List<DoctorPublico> doctores) {
        return new AgendarCitaViewModel.Directorio() {
            @Override
            public List<Especialidad> especialidades(final Sesion s) {
                return especialidades;
            }

            @Override
            public List<DoctorPublico> doctoresDeEspecialidad(final Sesion s, final long especialidadId) {
                return doctores;
            }
        };
    }

    private static AgendarCitaViewModel.Reserva reserva(final List<LocalTime> franjas) {
        return new AgendarCitaViewModel.Reserva() {
            @Override
            public List<LocalTime> franjas(final Sesion s, final long doctorId, final LocalDate fecha) {
                return franjas;
            }

            @Override
            public Cita agendar(final Sesion s, final long doctorId, final LocalDate fecha, final LocalTime hora,
                    final String motivo) {
                return cita();
            }
        };
    }

    @Test
    void agendarCargaEspecialidadesYDoctoresDeLaEspecialidadElegida() {
        final List<Long> pedidas = new ArrayList<>();
        final AgendarCitaViewModel vm = agendar(new AgendarCitaViewModel.Directorio() {
            @Override
            public List<Especialidad> especialidades(final Sesion s) {
                return List.of(CARDIO);
            }

            @Override
            public List<DoctorPublico> doctoresDeEspecialidad(final Sesion s, final long especialidadId) {
                pedidas.add(especialidadId);
                return List.of(LUIS);
            }
        }, reserva(List.of()));

        assertInstanceOf(Resultado.Exito.class, vm.cargarEspecialidades());
        assertEquals(List.of(CARDIO), vm.especialidades());
        assertEquals("Selecciona una especialidad.", mensaje(vm.cargarDoctores()));
        vm.especialidad().set(CARDIO);
        assertInstanceOf(Resultado.Exito.class, vm.cargarDoctores());
        assertEquals(List.of(LUIS), vm.doctores());
        assertEquals(List.of(1L), pedidas);
    }

    @Test
    void agendarLimpiaLaSeleccionAlCambiarDeEspecialidadODoctor() {
        final AgendarCitaViewModel vm = agendar(directorio(List.of(CARDIO), List.of(LUIS)), reserva(List.of(HORA)));
        vm.especialidad().set(CARDIO);
        vm.cargarDoctores();
        vm.doctor().set(LUIS);
        vm.fecha().set(DIA);
        vm.cargarFranjas();
        assertEquals(List.of(HORA), vm.franjas());

        vm.cargarDoctores();
        assertNull(vm.doctor().get());
        assertTrue(vm.franjas().isEmpty());
    }

    @Test
    void agendarCargaFranjasSoloConDoctorYFecha() {
        final AgendarCitaViewModel vm = agendar(directorio(List.of(CARDIO), List.of(LUIS)), reserva(List.of(HORA)));
        assertEquals("Selecciona un doctor.", mensaje(vm.cargarFranjas()));
        vm.doctor().set(LUIS);
        assertEquals("Selecciona una fecha.", mensaje(vm.cargarFranjas()));
        vm.fecha().set(DIA);
        assertInstanceOf(Resultado.Exito.class, vm.cargarFranjas());
        assertEquals(List.of(HORA), vm.franjas());
    }

    @Test
    void agendarMuestraElMensajeDelServicioCuandoLaFranjaNoSePuedeCargar() {
        final AgendarCitaViewModel vm = agendar(directorio(List.of(CARDIO), List.of(LUIS)),
                new AgendarCitaViewModel.Reserva() {
                    @Override
                    public List<LocalTime> franjas(final Sesion s, final long doctorId, final LocalDate fecha) {
                        throw new ValidacionException("El centro está cerrado ese día (Feriado).");
                    }

                    @Override
                    public Cita agendar(final Sesion s, final long doctorId, final LocalDate fecha,
                            final LocalTime hora, final String motivo) {
                        return cita();
                    }
                });
        vm.doctor().set(LUIS);
        vm.fecha().set(DIA);
        assertEquals("El centro está cerrado ese día (Feriado).", mensaje(vm.cargarFranjas()));
    }

    @Test
    void agendarExigeDoctorFechaYHoraAntesDeReservar() {
        final List<String> llamadas = new ArrayList<>();
        final AgendarCitaViewModel vm = agendar(directorio(List.of(CARDIO), List.of(LUIS)),
                new AgendarCitaViewModel.Reserva() {
                    @Override
                    public List<LocalTime> franjas(final Sesion s, final long doctorId, final LocalDate fecha) {
                        return List.of(HORA);
                    }

                    @Override
                    public Cita agendar(final Sesion s, final long doctorId, final LocalDate fecha,
                            final LocalTime hora, final String motivo) {
                        llamadas.add(doctorId + ":" + fecha + ":" + hora + ":" + motivo);
                        return cita();
                    }
                });
        assertEquals("Selecciona un doctor.", mensaje(vm.agendar()));
        vm.doctor().set(LUIS);
        assertEquals("Selecciona una fecha.", mensaje(vm.agendar()));
        vm.fecha().set(DIA);
        assertEquals("Selecciona una hora.", mensaje(vm.agendar()));
        assertTrue(llamadas.isEmpty());

        vm.hora().set(HORA);
        vm.motivo().set(" Chequeo ");
        assertEquals(cita(), assertInstanceOf(Resultado.Exito.class, vm.agendar()).valor());
        assertEquals(List.of("10:2027-01-11:09:00: Chequeo "), llamadas);
        assertEquals("", vm.motivo().get());
        assertNull(vm.hora().get());
    }

    @Test
    void agendarNuncaMuestraErroresTecnicos() {
        final AgendarCitaViewModel bd = agendar(directorio(List.of(CARDIO), List.of(LUIS)),
                new AgendarCitaViewModel.Reserva() {
                    @Override
                    public List<LocalTime> franjas(final Sesion s, final long doctorId, final LocalDate fecha) {
                        throw new DbException("SELECT ... falló", null);
                    }

                    @Override
                    public Cita agendar(final Sesion s, final long doctorId, final LocalDate fecha,
                            final LocalTime hora, final String motivo) {
                        throw new IllegalStateException("detalle interno");
                    }
                });
        assertEquals("No se pudo comunicar con la base de datos. Intenta de nuevo.", mensaje(vmDeCarga(bd)));
        final AgendarCitaViewModel vm = agendar(directorio(List.of(CARDIO), List.of(LUIS)),
                new AgendarCitaViewModel.Reserva() {
                    @Override
                    public List<LocalTime> franjas(final Sesion s, final long doctorId, final LocalDate fecha) {
                        return List.of(HORA);
                    }

                    @Override
                    public Cita agendar(final Sesion s, final long doctorId, final LocalDate fecha,
                            final LocalTime hora, final String motivo) {
                        throw new IllegalStateException("detalle interno");
                    }
                });
        vm.doctor().set(LUIS);
        vm.fecha().set(DIA);
        vm.hora().set(HORA);
        assertEquals("Ocurrió un error inesperado. Intenta de nuevo.", mensaje(vm.agendar()));
    }

    private static Resultado<List<LocalTime>> vmDeCarga(final AgendarCitaViewModel vm) {
        vm.doctor().set(LUIS);
        vm.fecha().set(DIA);
        return vm.cargarFranjas();
    }

    // ---------------------------------------------------------------------------- mis citas

    private static MisCitasViewModel.CitasPropias citasPropias(final List<CitaDetalle> lista,
            final List<String> canceladas) {
        return citasPropias(lista, canceladas, new ArrayList<>());
    }

    private static MisCitasViewModel.CitasPropias citasPropias(final List<CitaDetalle> lista,
            final List<String> canceladas, final List<String> movidas) {
        return new MisCitasViewModel.CitasPropias() {
            @Override
            public List<CitaDetalle> listar(final Sesion s) {
                return lista;
            }

            @Override
            public void cancelar(final Sesion s, final long citaId, final String motivo) {
                canceladas.add(citaId + ":" + motivo);
            }

            @Override
            public List<LocalTime> franjas(final Sesion s, final long doctorId, final LocalDate fecha) {
                return List.of(HORA);
            }

            @Override
            public Cita reprogramar(final Sesion s, final long citaId, final LocalDate nuevaFecha,
                    final LocalTime nuevaHora) {
                movidas.add(citaId + ":" + nuevaFecha + ":" + nuevaHora);
                return new Cita(citaId, 7, 10, nuevaFecha, nuevaHora, "Control", EstadoCita.PENDIENTE, null, AHORA);
            }
        };
    }

    @Test
    void misCitasCargaLaListaYTraduceLosErrores() {
        final MisCitasViewModel vm = new MisCitasViewModel(sesion(), citasPropias(List.of(detalle()), new ArrayList<>()));
        assertInstanceOf(Resultado.Exito.class, vm.cargar());
        assertEquals(List.of(detalle()), vm.citas());

        final MisCitasViewModel bd = new MisCitasViewModel(sesion(), new MisCitasViewModel.CitasPropias() {
            @Override
            public List<CitaDetalle> listar(final Sesion s) {
                throw new DbException("SELECT falló", null);
            }

            @Override
            public void cancelar(final Sesion s, final long citaId, final String motivo) {
            }

            @Override
            public List<LocalTime> franjas(final Sesion s, final long doctorId, final LocalDate fecha) {
                throw new DbException("SELECT falló", null);
            }

            @Override
            public Cita reprogramar(final Sesion s, final long citaId, final LocalDate nuevaFecha,
                    final LocalTime nuevaHora) {
                throw new IllegalStateException("detalle interno");
            }
        });
        assertEquals("No se pudo comunicar con la base de datos. Intenta de nuevo.", mensaje(bd.cargar()));
        bd.fechaNueva().set(DIA);
        assertEquals("No se pudo comunicar con la base de datos. Intenta de nuevo.", mensaje(bd.cargarFranjas(detalle())));
        bd.horaNueva().set(HORA);
        assertEquals("Ocurrió un error inesperado. Intenta de nuevo.", mensaje(bd.reprogramar(detalle())));
    }

    @Test
    void misCitasCancelaConElMotivoEscritoYLoLimpia() {
        final List<String> canceladas = new ArrayList<>();
        final MisCitasViewModel vm = new MisCitasViewModel(sesion(), citasPropias(List.of(detalle()), canceladas));
        vm.motivoCancelacion().set("No puedo ir");
        assertEquals("Cita cancelada.", assertInstanceOf(Resultado.Exito.class, vm.cancelar(detalle())).valor());
        assertEquals(List.of("5:No puedo ir"), canceladas);
        assertEquals("", vm.motivoCancelacion().get());
    }

    @Test
    void misCitasMuestraElMensajeDelServicioAlCancelar() {
        final MisCitasViewModel vm = new MisCitasViewModel(sesion(), new MisCitasViewModel.CitasPropias() {
            @Override
            public List<CitaDetalle> listar(final Sesion s) {
                return List.of();
            }

            @Override
            public void cancelar(final Sesion s, final long citaId, final String motivo) {
                throw new ValidacionException("Solo puedes cancelar la cita hasta 2 horas antes.");
            }

            @Override
            public List<LocalTime> franjas(final Sesion s, final long doctorId, final LocalDate fecha) {
                return List.of();
            }

            @Override
            public Cita reprogramar(final Sesion s, final long citaId, final LocalDate nuevaFecha,
                    final LocalTime nuevaHora) {
                return null;
            }
        });
        assertEquals("Solo puedes cancelar la cita hasta 2 horas antes.", mensaje(vm.cancelar(detalle())));
    }

    @Test
    void misCitasCargaLasFranjasDelDoctorYReprograma() {
        final List<String> movidas = new ArrayList<>();
        final MisCitasViewModel vm = new MisCitasViewModel(sesion(),
                citasPropias(List.of(detalle()), new ArrayList<>(), movidas));
        assertEquals("Selecciona una cita.", mensaje(vm.cargarFranjas(null)));
        assertEquals("Selecciona una fecha.", mensaje(vm.cargarFranjas(detalle())));
        vm.fechaNueva().set(DIA.plusDays(1));
        assertInstanceOf(Resultado.Exito.class, vm.cargarFranjas(detalle()));
        assertEquals(List.of(HORA), vm.franjas());

        vm.horaNueva().set(HORA);
        assertEquals("Cita movida al 12/01/2027 a las 09:00.",
                assertInstanceOf(Resultado.Exito.class, vm.reprogramar(detalle())).valor());
        assertEquals(List.of("5:2027-01-12:09:00"), movidas);
        assertNull(vm.horaNueva().get());
        assertTrue(vm.franjas().isEmpty());
    }

    @Test
    void misCitasExigeCitaFechaYHoraParaMover() {
        final MisCitasViewModel vm = new MisCitasViewModel(sesion(), citasPropias(List.of(), new ArrayList<>()));
        assertEquals("Selecciona una cita.", mensaje(vm.reprogramar(null)));
        assertEquals("Selecciona una fecha.", mensaje(vm.reprogramar(detalle())));
        vm.fechaNueva().set(DIA);
        assertEquals("Selecciona una hora.", mensaje(vm.reprogramar(detalle())));
    }

    @Test
    void misCitasMuestraElMensajeDelServicioAlMover() {
        final List<String> movidas = new ArrayList<>();
        final MisCitasViewModel vm = new MisCitasViewModel(sesion(), new MisCitasViewModel.CitasPropias() {
            @Override
            public List<CitaDetalle> listar(final Sesion s) {
                return List.of();
            }

            @Override
            public void cancelar(final Sesion s, final long citaId, final String motivo) {
            }

            @Override
            public List<LocalTime> franjas(final Sesion s, final long doctorId, final LocalDate fecha) {
                return List.of();
            }

            @Override
            public Cita reprogramar(final Sesion s, final long citaId, final LocalDate nuevaFecha,
                    final LocalTime nuevaHora) {
                movidas.add("intento");
                throw new ValidacionException("Solo se pueden mover citas pendientes.");
            }
        });
        vm.fechaNueva().set(DIA);
        vm.horaNueva().set(HORA);
        assertEquals("Solo se pueden mover citas pendientes.", mensaje(vm.reprogramar(detalle())));
        assertEquals(List.of("intento"), movidas);
    }

    // ---------------------------------------------------------------------------- mi perfil

    private static FichaPaciente ficha() {
        return new FichaPaciente(
                new DatosBasicos(7, "Ana", "Pérez", Cedula.de("00112345678"), Telefono.de("8095551234"),
                        Genero.FEMENINO, LocalDate.of(1990, 5, 17), "Senasa", "Calle 1"),
                new DatosClinicos(165, new BigDecimal("150.55"), TipoSangre.O_POSITIVO, "Asma", "Ninguno"));
    }

    private static Paciente pacienteEditado() {
        return new Paciente(7, 1, "Ana", "Pérez", Cedula.de("00112345678"), Telefono.de("8290001111"),
                Genero.FEMENINO, LocalDate.of(1990, 5, 17), 170, new BigDecimal("140.25"), TipoSangre.A_NEGATIVO,
                null, null, null, null, AHORA);
    }

    private static MiPerfilViewModel.PerfilPropio perfil(final FichaPaciente ficha,
            final List<CambiosPerfilPaciente> recibidos, final Paciente resultado) {
        return new MiPerfilViewModel.PerfilPropio() {
            @Override
            public FichaPaciente ver(final Sesion s, final long pacienteId) {
                return ficha;
            }

            @Override
            public Paciente actualizar(final Sesion s, final CambiosPerfilPaciente cambios) {
                recibidos.add(cambios);
                return resultado;
            }
        };
    }

    @Test
    void miPerfilCargaLaFichaEnLosCampos() {
        final MiPerfilViewModel vm = new MiPerfilViewModel(sesion(), perfil(ficha(), new ArrayList<>(), null));
        assertInstanceOf(Resultado.Exito.class, vm.cargar());
        assertEquals("Ana Pérez", vm.nombreCompleto().get());
        assertEquals("001-1234567-8", vm.cedula().get());
        assertEquals("1990-05-17", vm.fechaNacimiento().get());
        assertEquals("8095551234", vm.telefono().get());
        assertEquals("165", vm.estatura().get());
        assertEquals("150.55", vm.peso().get());
        assertEquals(TipoSangre.O_POSITIVO, vm.tipoSangre().get());
        assertEquals("Senasa", vm.seguro().get());
        assertEquals("Calle 1", vm.direccion().get());
        assertEquals("Asma", vm.enfermedades().get());
        assertEquals("Ninguno", vm.antecedentes().get());
    }

    @Test
    void miPerfilGuardaConvirtiendoLosCampos() {
        final List<CambiosPerfilPaciente> recibidos = new ArrayList<>();
        final Paciente esperado = pacienteEditado();
        final MiPerfilViewModel vm = new MiPerfilViewModel(sesion(), perfil(ficha(), recibidos, esperado));
        vm.cargar();
        vm.telefono().set("8290001111");
        vm.estatura().set(" 170 ");
        vm.peso().set("140,25");
        vm.tipoSangre().set(TipoSangre.A_NEGATIVO);
        vm.seguro().set("   ");
        assertSame(esperado, assertInstanceOf(Resultado.Exito.class, vm.guardar()).valor());

        final CambiosPerfilPaciente cambios = recibidos.get(0);
        assertEquals("8290001111", cambios.telefono().valor());
        assertEquals(Integer.valueOf(170), cambios.estaturaCm());
        assertEquals(new BigDecimal("140.25"), cambios.pesoLb());
        assertEquals(TipoSangre.A_NEGATIVO, cambios.tipoSangre());
        assertNull(cambios.nombreSeguro());
    }

    @Test
    void miPerfilNuncaMuestraErroresTecnicosNiGuardaDatosInvalidos() {
        final List<CambiosPerfilPaciente> recibidos = new ArrayList<>();
        final MiPerfilViewModel vm = new MiPerfilViewModel(sesion(), perfil(ficha(), recibidos, pacienteEditado()));
        vm.cargar();
        vm.estatura().set("alto");
        assertEquals("La estatura debe ser un número entero, en centímetros.", mensaje(vm.guardar()));
        vm.estatura().set("");
        vm.telefono().set("");
        assertEquals("El teléfono es obligatorio.", mensaje(vm.guardar()));
        assertTrue(recibidos.isEmpty());

        final MiPerfilViewModel bd = new MiPerfilViewModel(sesion(), new MiPerfilViewModel.PerfilPropio() {
            @Override
            public FichaPaciente ver(final Sesion s, final long pacienteId) {
                throw new DbException("SELECT falló", null);
            }

            @Override
            public Paciente actualizar(final Sesion s, final CambiosPerfilPaciente cambios) {
                throw new IllegalStateException("detalle interno");
            }
        });
        assertEquals("No se pudo comunicar con la base de datos. Intenta de nuevo.", mensaje(bd.cargar()));
    }

    // ------------------------------------------------------------------------- mis consultas

    @Test
    void misConsultasCargaLaListaYTraduceLosErrores() {
        final ConsultaDetalle detalle = new ConsultaDetalle(new Consulta(3, 5, "Dolor de cabeza", "Reposo", AHORA),
                DIA, HORA, "Luis Gómez", "Cardiología");
        final MisConsultasViewModel vm = new MisConsultasViewModel(sesion(), s -> List.of(detalle));
        assertInstanceOf(Resultado.Exito.class, vm.cargar());
        assertEquals(List.of(detalle), vm.consultas());

        final MisConsultasViewModel bd = new MisConsultasViewModel(sesion(), s -> {
            throw new DbException("SELECT falló", null);
        });
        assertEquals("No se pudo comunicar con la base de datos. Intenta de nuevo.", mensaje(bd.cargar()));
        assertTrue(bd.consultas().isEmpty());
    }
}
