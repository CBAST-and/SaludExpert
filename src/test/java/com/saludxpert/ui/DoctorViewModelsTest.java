package com.saludxpert.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.Cedula;
import com.saludxpert.dominio.Cita;
import com.saludxpert.dominio.CitaDetalle;
import com.saludxpert.dominio.Consulta;
import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.EstadoCita;
import com.saludxpert.dominio.Genero;
import com.saludxpert.dominio.NuevaConsulta;
import com.saludxpert.dominio.Rol;
import com.saludxpert.dominio.Telefono;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.Sesion;
import com.saludxpert.servicios.DatosBasicos;
import com.saludxpert.servicios.FichaPaciente;
import com.saludxpert.ui.vm.AgendaDoctorViewModel;
import com.saludxpert.ui.vm.Resultado;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The doctor agenda's logic is tested on its own, without opening any window. */
class DoctorViewModelsTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2027, 1, 10, 10, 0);
    private static final LocalDate DIA = LocalDate.of(2027, 1, 11);

    private static Sesion sesion() {
        return new Sesion(2, Correo.de("luis@doctor.saludxpert.com"), Rol.DOCTOR, 10L, false, AHORA);
    }

    private static CitaDetalle cita(final EstadoCita estado) {
        return new CitaDetalle(new Cita(5, 7, 10, DIA, LocalTime.of(9, 30), "Control", estado, null, AHORA),
                "Ana Pérez", "Luis Gómez", "Cardiología");
    }

    private static String mensaje(final Resultado<?> r) {
        return assertInstanceOf(Resultado.Fallo.class, r).mensaje();
    }

    private static AgendaDoctorViewModel agenda(final List<String> llamadas) {
        return new AgendaDoctorViewModel(sesion(), new AgendaDoctorViewModel.Agenda() {
            @Override
            public List<CitaDetalle> delDia(final Sesion s, final LocalDate fecha) {
                llamadas.add("listar:" + fecha);
                return List.of(cita(EstadoCita.PENDIENTE), cita(EstadoCita.EN_CURSO));
            }

            @Override
            public void iniciar(final Sesion s, final long citaId) {
                llamadas.add("iniciar:" + citaId);
            }

            @Override
            public void finalizar(final Sesion s, final long citaId) {
                llamadas.add("finalizar:" + citaId);
            }

            @Override
            public void cancelar(final Sesion s, final long citaId, final String motivo) {
                llamadas.add("cancelar:" + citaId + ":" + motivo);
            }

            @Override
            public FichaPaciente ficha(final Sesion s, final long pacienteId) {
                llamadas.add("ficha:" + pacienteId);
                return new FichaPaciente(new DatosBasicos(7, "Ana", "Pérez", Cedula.de("00112345678"),
                        Telefono.de("8095551234"), Genero.FEMENINO, LocalDate.of(1990, 5, 17), null, null), null);
            }

            @Override
            public Optional<Consulta> consulta(final Sesion s, final long citaId) {
                llamadas.add("consulta:" + citaId);
                return Optional.of(new Consulta(3, citaId, "Control", null, AHORA));
            }

            @Override
            public Consulta registrarConsulta(final Sesion s, final long citaId, final NuevaConsulta datos) {
                llamadas.add("guardar:" + citaId + ":" + datos.notas() + ":" + datos.indicaciones());
                return new Consulta(3, citaId, datos.notas(), datos.indicaciones(), AHORA);
            }
        });
    }

    @Test
    void laAgendaExigeFechaAntesDeCargar() {
        final List<String> llamadas = new ArrayList<>();
        final AgendaDoctorViewModel vm = agenda(llamadas);
        assertEquals("Selecciona una fecha.", mensaje(vm.cargar()));
        vm.fecha().set(DIA);
        assertInstanceOf(Resultado.Exito.class, vm.cargar());
        assertEquals(2, vm.citas().size());
        assertEquals(List.of("listar:" + DIA), llamadas);
    }

    @Test
    void laAgendaIniciaFinalizaYTraduceLosErroresDelServicio() {
        final List<String> llamadas = new ArrayList<>();
        final AgendaDoctorViewModel vm = agenda(llamadas);
        assertEquals("Atención iniciada.", assertInstanceOf(Resultado.Exito.class, vm.iniciar(cita(EstadoCita.PENDIENTE))).valor());
        assertEquals("Atención finalizada.", assertInstanceOf(Resultado.Exito.class, vm.finalizar(cita(EstadoCita.EN_CURSO))).valor());
        assertEquals(List.of("iniciar:5", "finalizar:5"), llamadas);

        final AgendaDoctorViewModel roto = new AgendaDoctorViewModel(sesion(), new AgendaDoctorViewModel.Agenda() {
            @Override
            public List<CitaDetalle> delDia(final Sesion s, final LocalDate fecha) {
                return List.of();
            }

            @Override
            public void iniciar(final Sesion s, final long citaId) {
                throw new ValidacionException("Solo se puede iniciar la atención el día de la cita.");
            }

            @Override
            public void finalizar(final Sesion s, final long citaId) {
                throw new DbException("UPDATE citas falló", null);
            }

            @Override
            public void cancelar(final Sesion s, final long citaId, final String motivo) {
                throw new IllegalStateException("detalle interno");
            }

            @Override
            public FichaPaciente ficha(final Sesion s, final long pacienteId) {
                return null;
            }

            @Override
            public Optional<Consulta> consulta(final Sesion s, final long citaId) {
                throw new ValidacionException("La cita no existe.");
            }

            @Override
            public Consulta registrarConsulta(final Sesion s, final long citaId, final NuevaConsulta datos) {
                throw new DbException("INSERT consultas falló", null);
            }
        });
        assertEquals("Solo se puede iniciar la atención el día de la cita.", mensaje(roto.iniciar(cita(EstadoCita.PENDIENTE))));
        assertEquals("No se pudo comunicar con la base de datos. Intenta de nuevo.", mensaje(roto.finalizar(cita(EstadoCita.EN_CURSO))));
        assertEquals("Ocurrió un error inesperado. Intenta de nuevo.", mensaje(roto.cancelar(cita(EstadoCita.PENDIENTE))));
    }

    @Test
    void laAgendaCancelaConElMotivoEscritoYLoLimpiaSoloSiSaleBien() {
        final List<String> llamadas = new ArrayList<>();
        final AgendaDoctorViewModel vm = agenda(llamadas);
        vm.motivoCancelacion().set("Emergencia");
        assertInstanceOf(Resultado.Exito.class, vm.cancelar(cita(EstadoCita.PENDIENTE)));
        assertEquals(List.of("cancelar:5:Emergencia"), llamadas);
        assertEquals("", vm.motivoCancelacion().get());

        final AgendaDoctorViewModel falla = new AgendaDoctorViewModel(sesion(), new AgendaDoctorViewModel.Agenda() {
            @Override
            public List<CitaDetalle> delDia(final Sesion s, final LocalDate fecha) {
                return List.of();
            }

            @Override
            public void iniciar(final Sesion s, final long citaId) {
            }

            @Override
            public void finalizar(final Sesion s, final long citaId) {
            }

            @Override
            public void cancelar(final Sesion s, final long citaId, final String motivo) {
                throw new ValidacionException("Indica el motivo de la cancelación.");
            }

            @Override
            public FichaPaciente ficha(final Sesion s, final long pacienteId) {
                return null;
            }

            @Override
            public Optional<Consulta> consulta(final Sesion s, final long citaId) {
                return Optional.empty();
            }

            @Override
            public Consulta registrarConsulta(final Sesion s, final long citaId, final NuevaConsulta datos) {
                throw new ValidacionException("Solo se registra la consulta mientras atiendes la cita.");
            }
        });
        falla.motivoCancelacion().set("algo");
        assertEquals("Indica el motivo de la cancelación.", mensaje(falla.cancelar(cita(EstadoCita.PENDIENTE))));
        assertEquals("algo", falla.motivoCancelacion().get());
    }

    @Test
    void laAgendaDevuelveLaFichaYTraduceLosErrores() {
        final List<String> llamadas = new ArrayList<>();
        final AgendaDoctorViewModel vm = agenda(llamadas);
        final FichaPaciente ficha = (FichaPaciente) assertInstanceOf(Resultado.Exito.class, vm.ficha(cita(EstadoCita.PENDIENTE))).valor();
        assertEquals("Ana", ficha.basicos().nombre());
        assertEquals(List.of("ficha:7"), llamadas);

        final AgendaDoctorViewModel bd = new AgendaDoctorViewModel(sesion(), new AgendaDoctorViewModel.Agenda() {
            @Override
            public List<CitaDetalle> delDia(final Sesion s, final LocalDate fecha) {
                return List.of();
            }

            @Override
            public void iniciar(final Sesion s, final long citaId) {
            }

            @Override
            public void finalizar(final Sesion s, final long citaId) {
            }

            @Override
            public void cancelar(final Sesion s, final long citaId, final String motivo) {
            }

            @Override
            public FichaPaciente ficha(final Sesion s, final long pacienteId) {
                throw new DbException("SELECT falló", null);
            }

            @Override
            public Optional<Consulta> consulta(final Sesion s, final long citaId) {
                throw new DbException("SELECT falló", null);
            }

            @Override
            public Consulta registrarConsulta(final Sesion s, final long citaId, final NuevaConsulta datos) {
                throw new IllegalStateException("detalle interno");
            }
        });
        assertEquals("No se pudo comunicar con la base de datos. Intenta de nuevo.", mensaje(bd.ficha(cita(EstadoCita.PENDIENTE))));
        assertTrue(bd.citas().isEmpty());
    }

    @Test
    void laAgendaLeeYGuardaLaConsultaYTraduceLosErrores() {
        final List<String> llamadas = new ArrayList<>();
        final AgendaDoctorViewModel vm = agenda(llamadas);
        @SuppressWarnings("unchecked")
        final Optional<Consulta> existente = (Optional<Consulta>) assertInstanceOf(Resultado.Exito.class,
                vm.consulta(cita(EstadoCita.EN_CURSO))).valor();
        assertEquals("Control", existente.orElseThrow().notas());
        assertEquals("Consulta guardada.", assertInstanceOf(Resultado.Exito.class,
                vm.guardarConsulta(cita(EstadoCita.EN_CURSO), " Dolor ", " Reposo ")).valor());
        assertEquals(List.of("consulta:5", "guardar:5:Dolor:Reposo"), llamadas);

        final AgendaDoctorViewModel bd = new AgendaDoctorViewModel(sesion(), new AgendaDoctorViewModel.Agenda() {
            @Override
            public List<CitaDetalle> delDia(final Sesion s, final LocalDate fecha) {
                return List.of();
            }

            @Override
            public void iniciar(final Sesion s, final long citaId) {
            }

            @Override
            public void finalizar(final Sesion s, final long citaId) {
            }

            @Override
            public void cancelar(final Sesion s, final long citaId, final String motivo) {
            }

            @Override
            public FichaPaciente ficha(final Sesion s, final long pacienteId) {
                return null;
            }

            @Override
            public Optional<Consulta> consulta(final Sesion s, final long citaId) {
                throw new DbException("SELECT falló", null);
            }

            @Override
            public Consulta registrarConsulta(final Sesion s, final long citaId, final NuevaConsulta datos) {
                throw new IllegalStateException("detalle interno");
            }
        });
        assertEquals("No se pudo comunicar con la base de datos. Intenta de nuevo.",
                mensaje(bd.consulta(cita(EstadoCita.EN_CURSO))));
        assertEquals("Ocurrió un error inesperado. Intenta de nuevo.",
                mensaje(bd.guardarConsulta(cita(EstadoCita.EN_CURSO), "Notas", "")));
    }
}
