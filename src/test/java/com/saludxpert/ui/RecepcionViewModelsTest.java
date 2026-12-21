package com.saludxpert.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.Cedula;
import com.saludxpert.dominio.Cita;
import com.saludxpert.dominio.CitaDetalle;
import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.Especialidad;
import com.saludxpert.dominio.EsperaDetalle;
import com.saludxpert.dominio.EstadoCita;
import com.saludxpert.dominio.Genero;
import com.saludxpert.dominio.ListaEspera;
import com.saludxpert.dominio.NuevaEspera;
import com.saludxpert.dominio.Rol;
import com.saludxpert.dominio.Telefono;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.Sesion;
import com.saludxpert.servicios.DatosBasicos;
import com.saludxpert.servicios.DoctorPublico;
import com.saludxpert.servicios.FichaPaciente;
import com.saludxpert.ui.vm.AgendarParaPacienteViewModel;
import com.saludxpert.ui.vm.BuscarPacienteViewModel;
import com.saludxpert.ui.vm.CitasDelDiaViewModel;
import com.saludxpert.ui.vm.ListaEsperaViewModel;
import com.saludxpert.ui.vm.Resultado;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The reception screens' logic is tested on its own, without opening any window. */
class RecepcionViewModelsTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2027, 1, 10, 10, 0);
    private static final LocalDate DIA = LocalDate.of(2027, 1, 11);
    private static final DatosBasicos ANA = new DatosBasicos(7, "Ana", "Pérez", Cedula.de("00112345678"),
            Telefono.de("8095551234"), Genero.FEMENINO, LocalDate.of(1990, 5, 17), null, null);
    private static final Especialidad CARDIO = new Especialidad(1, "Cardiología", null);
    private static final DoctorPublico LUIS = new DoctorPublico(10, "Luis", "Gómez", CARDIO);

    private static Sesion sesion() {
        return new Sesion(3, Correo.de("rita@recepcionista.saludxpert.com"), Rol.RECEPCIONISTA, 11L, false, AHORA);
    }

    private static String mensaje(final Resultado<?> r) {
        return assertInstanceOf(Resultado.Fallo.class, r).mensaje();
    }

    private static CitaDetalle detalle() {
        return new CitaDetalle(new Cita(5, 7, 10, DIA, LocalTime.of(9, 30), "Control", EstadoCita.PENDIENTE, null,
                AHORA), "Ana Pérez", "Luis Gómez", "Cardiología");
    }

    // -------------------------------------------------------------------- citas del día

    private static CitasDelDiaViewModel citasDelDia(final List<String> llamadas) {
        return new CitasDelDiaViewModel(sesion(), new CitasDelDiaViewModel.CitasDelDia() {
            @Override
            public List<CitaDetalle> delDia(final Sesion s, final LocalDate fecha) {
                llamadas.add("listar:" + fecha);
                return List.of(detalle());
            }

            @Override
            public void cancelar(final Sesion s, final long citaId, final String motivo) {
                llamadas.add("cancelar:" + citaId + ":" + motivo);
            }

            @Override
            public List<LocalTime> franjas(final Sesion s, final long doctorId, final LocalDate fecha) {
                llamadas.add("franjas:" + doctorId + ":" + fecha);
                return List.of(LocalTime.of(10, 0));
            }

            @Override
            public Cita reprogramar(final Sesion s, final long citaId, final LocalDate nuevaFecha,
                    final LocalTime nuevaHora) {
                llamadas.add("mover:" + citaId + ":" + nuevaFecha + ":" + nuevaHora);
                return new Cita(citaId, 7, 10, nuevaFecha, nuevaHora, "Control", EstadoCita.PENDIENTE, null, AHORA);
            }
        });
    }

    @Test
    void citasDelDiaExigeFechaYCancelaConElMotivoEscrito() {
        final List<String> llamadas = new ArrayList<>();
        final CitasDelDiaViewModel vm = citasDelDia(llamadas);
        assertEquals("Selecciona una fecha.", mensaje(vm.cargar()));
        vm.fecha().set(DIA);
        assertInstanceOf(Resultado.Exito.class, vm.cargar());
        assertEquals(1, vm.citas().size());
        assertEquals(List.of("listar:" + DIA), llamadas);

        vm.motivoCancelacion().set("El paciente no puede asistir");
        assertEquals("Cita cancelada.", assertInstanceOf(Resultado.Exito.class, vm.cancelar(detalle())).valor());
        assertEquals(List.of("listar:" + DIA, "cancelar:5:El paciente no puede asistir"), llamadas);
        assertEquals("", vm.motivoCancelacion().get());
    }

    @Test
    void citasDelDiaTraduceLosErrores() {
        final CitasDelDiaViewModel vm = new CitasDelDiaViewModel(sesion(), new CitasDelDiaViewModel.CitasDelDia() {
            @Override
            public List<CitaDetalle> delDia(final Sesion s, final LocalDate fecha) {
                throw new DbException("SELECT falló", null);
            }

            @Override
            public void cancelar(final Sesion s, final long citaId, final String motivo) {
                throw new ValidacionException("Indica el motivo de la cancelación.");
            }

            @Override
            public List<LocalTime> franjas(final Sesion s, final long doctorId, final LocalDate fecha) {
                throw new DbException("SELECT falló", null);
            }

            @Override
            public Cita reprogramar(final Sesion s, final long citaId, final LocalDate nuevaFecha,
                    final LocalTime nuevaHora) {
                throw new ValidacionException("Solo se pueden mover citas pendientes.");
            }
        });
        vm.fecha().set(DIA);
        assertEquals("No se pudo comunicar con la base de datos. Intenta de nuevo.", mensaje(vm.cargar()));
        assertEquals("Indica el motivo de la cancelación.", mensaje(vm.cancelar(detalle())));
        vm.fechaNueva().set(DIA);
        assertEquals("No se pudo comunicar con la base de datos. Intenta de nuevo.", mensaje(vm.cargarFranjas(detalle())));
        vm.horaNueva().set(LocalTime.of(10, 0));
        assertEquals("Solo se pueden mover citas pendientes.", mensaje(vm.reprogramar(detalle())));
    }

    @Test
    void citasDelDiaCargaLasFranjasDelDoctorYReprograma() {
        final List<String> llamadas = new ArrayList<>();
        final CitasDelDiaViewModel vm = citasDelDia(llamadas);
        assertEquals("Selecciona una cita.", mensaje(vm.cargarFranjas(null)));
        assertEquals("Selecciona una fecha.", mensaje(vm.cargarFranjas(detalle())));
        vm.fechaNueva().set(DIA.plusDays(1));
        assertInstanceOf(Resultado.Exito.class, vm.cargarFranjas(detalle()));
        assertEquals(List.of(LocalTime.of(10, 0)), vm.franjas());

        vm.horaNueva().set(LocalTime.of(10, 0));
        assertEquals("Cita movida al 12/01/2027 a las 10:00.",
                assertInstanceOf(Resultado.Exito.class, vm.reprogramar(detalle())).valor());
        assertNull(vm.horaNueva().get());
        assertTrue(vm.franjas().isEmpty());
        assertEquals(List.of("franjas:10:2027-01-12", "mover:5:2027-01-12:10:00"), llamadas);
    }

    @Test
    void citasDelDiaExigeCitaFechaYHoraParaMover() {
        final List<String> llamadas = new ArrayList<>();
        final CitasDelDiaViewModel vm = citasDelDia(llamadas);
        assertEquals("Selecciona una cita.", mensaje(vm.reprogramar(null)));
        assertEquals("Selecciona una fecha.", mensaje(vm.reprogramar(detalle())));
        vm.fechaNueva().set(DIA);
        assertEquals("Selecciona una hora.", mensaje(vm.reprogramar(detalle())));
        assertTrue(llamadas.isEmpty());
    }

    // -------------------------------------------------------------------- buscar paciente

    private static BuscarPacienteViewModel buscar(final List<String> llamadas) {
        return new BuscarPacienteViewModel(sesion(), new BuscarPacienteViewModel.Pacientes() {
            @Override
            public List<DatosBasicos> buscar(final Sesion s, final String texto) {
                llamadas.add("buscar:" + texto);
                return List.of(ANA);
            }

            @Override
            public FichaPaciente ficha(final Sesion s, final long pacienteId) {
                llamadas.add("ficha:" + pacienteId);
                return new FichaPaciente(ANA, null);
            }
        });
    }

    @Test
    void buscarPacienteListaYAbriLaFichaBasica() {
        final List<String> llamadas = new ArrayList<>();
        final BuscarPacienteViewModel vm = buscar(llamadas);
        vm.texto().set(" ana ");
        assertInstanceOf(Resultado.Exito.class, vm.buscar());
        assertEquals(List.of(ANA), vm.resultados());
        assertNull(vm.ficha().get());
        assertInstanceOf(Resultado.Exito.class, vm.ver(ANA));
        assertEquals(ANA, vm.ficha().get().basicos());
        assertNull(vm.ficha().get().clinicos());
        assertEquals(List.of("buscar: ana ", "ficha:7"), llamadas);
    }

    @Test
    void buscarPacienteMuestraElMensajeDelServicio() {
        final BuscarPacienteViewModel vm = new BuscarPacienteViewModel(sesion(), new BuscarPacienteViewModel.Pacientes() {
            @Override
            public List<DatosBasicos> buscar(final Sesion s, final String texto) {
                throw new ValidacionException("Escribe al menos 2 caracteres para buscar.");
            }

            @Override
            public FichaPaciente ficha(final Sesion s, final long pacienteId) {
                throw new DbException("SELECT falló", null);
            }
        });
        assertEquals("Escribe al menos 2 caracteres para buscar.", mensaje(vm.buscar()));
        assertEquals("No se pudo comunicar con la base de datos. Intenta de nuevo.", mensaje(vm.ver(ANA)));
    }

    // ------------------------------------------------------------- agendar para un paciente

    @Test
    void agendarParaPacienteExigePacienteDoctorFechaYHora() {
        final List<String> llamadas = new ArrayList<>();
        final AgendarParaPacienteViewModel vm = agendarParaPaciente(llamadas);
        assertEquals("Selecciona un paciente.", mensaje(vm.agendar()));
        vm.paciente().set(ANA);
        assertEquals("Selecciona un doctor.", mensaje(vm.agendar()));
        vm.doctor().set(LUIS);
        assertEquals("Selecciona una fecha.", mensaje(vm.agendar()));
        vm.fecha().set(DIA);
        assertEquals("Selecciona una hora.", mensaje(vm.agendar()));
        assertTrue(llamadas.isEmpty());
    }

    @Test
    void agendarParaPacienteReservaConElPacienteElegido() {
        final List<String> llamadas = new ArrayList<>();
        final AgendarParaPacienteViewModel vm = agendarParaPaciente(llamadas);
        vm.paciente().set(ANA);
        vm.doctor().set(LUIS);
        vm.fecha().set(DIA);
        vm.hora().set(LocalTime.of(10, 0));
        vm.motivo().set("Control");
        assertEquals(5L, ((Cita) assertInstanceOf(Resultado.Exito.class, vm.agendar()).valor()).id());
        assertEquals(List.of("agendar:7:10:2027-01-11:10:00:Control"), llamadas);
        assertEquals("", vm.motivo().get());
        assertNull(vm.hora().get());
    }

    @Test
    void agendarParaPacienteCargaElDirectorioYLasFranjas() {
        final List<String> llamadas = new ArrayList<>();
        final AgendarParaPacienteViewModel vm = agendarParaPaciente(llamadas);
        assertInstanceOf(Resultado.Exito.class, vm.cargarEspecialidades());
        assertEquals(List.of(CARDIO), vm.especialidades());
        assertEquals("Selecciona una especialidad.", mensaje(vm.cargarDoctores()));
        vm.especialidad().set(CARDIO);
        assertInstanceOf(Resultado.Exito.class, vm.cargarDoctores());
        assertEquals(List.of(LUIS), vm.doctores());
        vm.doctor().set(LUIS);
        assertEquals("Selecciona una fecha.", mensaje(vm.cargarFranjas()));
        vm.fecha().set(DIA);
        assertInstanceOf(Resultado.Exito.class, vm.cargarFranjas());
        assertEquals(List.of(LocalTime.of(10, 0)), vm.franjas());
    }

    private static AgendarParaPacienteViewModel agendarParaPaciente(final List<String> llamadas) {
        return new AgendarParaPacienteViewModel(sesion(),
                (s, texto) -> List.of(ANA),
                new AgendarParaPacienteViewModel.Directorio() {
                    @Override
                    public List<Especialidad> especialidades(final Sesion s) {
                        return List.of(CARDIO);
                    }

                    @Override
                    public List<DoctorPublico> doctoresDeEspecialidad(final Sesion s, final long especialidadId) {
                        return List.of(LUIS);
                    }
                },
                new AgendarParaPacienteViewModel.Reserva() {
                    @Override
                    public List<LocalTime> franjas(final Sesion s, final long doctorId, final LocalDate fecha) {
                        return List.of(LocalTime.of(10, 0));
                    }

                    @Override
                    public Cita agendar(final Sesion s, final long pacienteId, final long doctorId,
                            final LocalDate fecha, final LocalTime hora, final String motivo) {
                        llamadas.add("agendar:" + pacienteId + ":" + doctorId + ":" + fecha + ":" + hora + ":" + motivo);
                        return new Cita(5, pacienteId, doctorId, fecha, hora, motivo, EstadoCita.PENDIENTE, null, AHORA);
                    }
                });
    }

    // -------------------------------------------------------------------- lista de espera

    @Test
    void listaEsperaBuscaAgregaYQuita() {
        final List<String> llamadas = new ArrayList<>();
        final List<EsperaDetalle> actuales = new ArrayList<>();
        final ListaEsperaViewModel vm = new ListaEsperaViewModel(sesion(),
                (s, texto) -> {
                    llamadas.add("buscar:" + texto);
                    return List.of(ANA);
                },
                new ListaEsperaViewModel.Directorio() {
                    @Override
                    public List<Especialidad> especialidades(final Sesion s) {
                        return List.of(CARDIO);
                    }

                    @Override
                    public List<DoctorPublico> doctoresDeEspecialidad(final Sesion s, final long especialidadId) {
                        llamadas.add("doctores:" + especialidadId);
                        return List.of(LUIS);
                    }
                },
                new ListaEsperaViewModel.Espera() {
                    @Override
                    public ListaEspera agregar(final Sesion s, final NuevaEspera datos) {
                        llamadas.add("agregar:" + datos.pacienteId() + ":" + datos.especialidadId() + ":"
                                + datos.doctorId() + ":" + datos.nota());
                        final ListaEspera entrada = new ListaEspera(1, datos.pacienteId(), datos.especialidadId(),
                                datos.doctorId(), datos.nota(), AHORA);
                        actuales.add(new EsperaDetalle(entrada, "Ana Pérez", "Cardiología", "Luis Gómez"));
                        return entrada;
                    }

                    @Override
                    public List<EsperaDetalle> listar(final Sesion s) {
                        return List.copyOf(actuales);
                    }

                    @Override
                    public void quitar(final Sesion s, final long id) {
                        llamadas.add("quitar:" + id);
                        actuales.clear();
                    }
                });

        vm.textoPaciente().set(" ana ");
        assertInstanceOf(Resultado.Exito.class, vm.buscarPaciente());
        assertEquals(List.of(ANA), vm.resultados());
        vm.paciente().set(ANA);
        assertEquals("Selecciona una especialidad.", mensaje(vm.agregar()));
        vm.especialidad().set(CARDIO);
        assertInstanceOf(Resultado.Exito.class, vm.cargarDoctores());
        assertEquals(List.of(LUIS), vm.doctores());
        vm.doctor().set(LUIS);
        vm.nota().set("  Prefiere mañanas ");
        assertEquals("Paciente agregado a la lista de espera.",
                assertInstanceOf(Resultado.Exito.class, vm.agregar()).valor());
        assertNull(vm.paciente().get());
        assertEquals("", vm.nota().get());

        assertInstanceOf(Resultado.Exito.class, vm.cargarLista());
        assertEquals(1, vm.lista().size());
        assertEquals("Entrada quitada de la lista.",
                assertInstanceOf(Resultado.Exito.class, vm.quitar(vm.lista().get(0))).valor());
        assertEquals(List.of("buscar: ana ", "doctores:1", "agregar:7:1:10:Prefiere mañanas", "quitar:1"), llamadas);
    }

    @Test
    void listaEsperaTraduceErrores() {
        final ListaEsperaViewModel bd = new ListaEsperaViewModel(sesion(),
                (s, texto) -> {
                    throw new DbException("SELECT falló", null);
                },
                new ListaEsperaViewModel.Directorio() {
                    @Override
                    public List<Especialidad> especialidades(final Sesion s) {
                        throw new DbException("SELECT falló", null);
                    }

                    @Override
                    public List<DoctorPublico> doctoresDeEspecialidad(final Sesion s, final long especialidadId) {
                        return List.of();
                    }
                },
                new ListaEsperaViewModel.Espera() {
                    @Override
                    public ListaEspera agregar(final Sesion s, final NuevaEspera datos) {
                        throw new ValidacionException("Ese paciente ya está en la lista de espera.");
                    }

                    @Override
                    public List<EsperaDetalle> listar(final Sesion s) {
                        throw new DbException("SELECT falló", null);
                    }

                    @Override
                    public void quitar(final Sesion s, final long id) {
                        throw new IllegalStateException("detalle interno");
                    }
                });

        assertEquals("No se pudo comunicar con la base de datos. Intenta de nuevo.", mensaje(bd.buscarPaciente()));
        assertEquals("No se pudo comunicar con la base de datos. Intenta de nuevo.", mensaje(bd.cargarEspecialidades()));
        bd.paciente().set(ANA);
        bd.especialidad().set(CARDIO);
        assertEquals("Ese paciente ya está en la lista de espera.", mensaje(bd.agregar()));
        assertEquals("No se pudo comunicar con la base de datos. Intenta de nuevo.", mensaje(bd.cargarLista()));
        final EsperaDetalle entrada = new EsperaDetalle(
                new ListaEspera(1, 7, 1, null, null, AHORA), "Ana Pérez", "Cardiología", null);
        assertEquals("Ocurrió un error inesperado. Intenta de nuevo.", mensaje(bd.quitar(entrada)));
    }
}
