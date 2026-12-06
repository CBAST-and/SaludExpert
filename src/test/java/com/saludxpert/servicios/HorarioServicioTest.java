package com.saludxpert.servicios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.db.AbstractDatabaseTest;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.Cita;
import com.saludxpert.dominio.ConfiguracionCentro;
import com.saludxpert.dominio.DiaCerrado;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.EstadoCita;
import com.saludxpert.dominio.NuevaCita;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.TramoHorario;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HorarioServicioTest extends AbstractDatabaseTest {

    private static final LocalDate MARTES = LocalDate.of(2027, 1, 12);

    private ContextoDePrueba ctx;
    private Sesion admin;
    private Sesion sesionAna;
    private Sesion sesionLuis;
    private Sesion sesionRita;
    private Paciente ana;
    private Doctor luis;

    @BeforeEach
    void prepararEscenario() {
        ctx = new ContextoDePrueba(jdbc);
        ctx.avanzar(Duration.ofHours(25)); // lunes 11 de enero de 2027, 07:00 en el centro
        admin = ctx.sesionAdmin();
        ana = ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        sesionAna = ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE);
        final var d = ctx.registrarDoctorConCuenta(admin, "luis@doctor.saludxpert.com");
        luis = d.perfil();
        sesionLuis = ctx.activar("luis@doctor.saludxpert.com", d.passwordTemporal());
        final var r = ctx.registrarRecepcionista(admin, "rita@recepcionista.saludxpert.com");
        sesionRita = ctx.activar("rita@recepcionista.saludxpert.com", r.passwordTemporal());
    }

    private static TramoHorario t(final DayOfWeek dia, final String desde, final String hasta) {
        return new TramoHorario(dia, LocalTime.parse(desde), LocalTime.parse(hasta));
    }

    private Cita crearCita(final LocalDate fecha, final String hora) {
        return ctx.citas.insertar(new NuevaCita(ana.id(), luis.id(), fecha, LocalTime.parse(hora), "Control"));
    }

    // ------------------------------------------------------------------------------- consulta

    @Test
    void cualquierPersonaConSesionPuedeConsultarLaConfiguracion() {
        for (final Sesion s : List.of(sesionAna, sesionLuis, sesionRita, admin)) {
            assertEquals("Centro médico", ctx.horarios.configuracion(s).nombre());
            assertEquals(6, ctx.horarios.horarioCentro(s).size());
            assertTrue(ctx.horarios.horarioDoctor(s, luis.id()).isEmpty());
            assertTrue(ctx.horarios.diasCerrados(s, MARTES, MARTES.plusDays(30)).isEmpty());
        }
        assertThrows(NullPointerException.class, () -> ctx.horarios.configuracion(null));
    }

    @Test
    void conUnaContrasenaTemporalNiSiquieraSeConsulta() {
        final var d = ctx.registrarDoctorConCuenta(admin, "marta@doctor.saludxpert.com");
        final Sesion sinCambiar = ctx.autenticacion.iniciarSesion("marta@doctor.saludxpert.com", d.passwordTemporal());
        assertThrows(AccesoDenegadoException.class, () -> ctx.horarios.configuracion(sinCambiar));
        assertThrows(AccesoDenegadoException.class, () -> ctx.horarios.horarioCentro(sinCambiar));
    }

    // ------------------------------------------------------------------------------- permisos

    @Test
    void soloElAdministradorPuedeEditarLaConfiguracionYElHorario() {
        final ConfiguracionCentro original = ctx.horarios.configuracion(admin);
        final ConfiguracionCentro otra = new ConfiguracionCentro("Intruso", 20, 0, 10, 0, 1, ZoneId.of("UTC"));
        for (final Sesion intruso : List.of(sesionAna, sesionLuis, sesionRita)) {
            assertThrows(AccesoDenegadoException.class, () -> ctx.horarios.actualizarConfiguracion(intruso, otra));
            assertThrows(AccesoDenegadoException.class,
                    () -> ctx.horarios.establecerHorarioCentro(intruso, List.of(t(DayOfWeek.MONDAY, "00:00", "23:00"))));
            assertThrows(AccesoDenegadoException.class,
                    () -> ctx.horarios.establecerHorarioDoctor(intruso, luis.id(), List.of()));
            assertThrows(AccesoDenegadoException.class, () -> ctx.horarios.cerrarDia(intruso, MARTES, "x"));
            assertThrows(AccesoDenegadoException.class, () -> ctx.horarios.reabrirDia(intruso, MARTES));
        }
        assertEquals(original, ctx.horarios.configuracion(admin));
        assertEquals(6, ctx.horarios.horarioCentro(admin).size());
    }

    // ----------------------------------------------------------------------- configuración

    @Test
    void elAdministradorCambiaLaConfiguracionYQuedaAuditado() {
        final ConfiguracionCentro nueva = new ConfiguracionCentro("Clínica del Este", 20, 30, 60, 4, 5,
                ZoneId.of("America/New_York"));
        ctx.horarios.actualizarConfiguracion(admin, nueva);
        assertEquals(nueva, ctx.horarios.configuracion(sesionAna));
        assertTrue(ctx.auditoriaRepo.listarRecientes(20).stream().anyMatch(
                l -> l.accion() == AccionAuditoria.CAMBIO_CONFIGURACION_CENTRO && l.usuarioId() == admin.usuarioId()));
    }

    @Test
    void laDuracionDeLaFranjaNoSeCambiaConCitasActivasPeroLoDemasSi() {
        final Cita cita = crearCita(MARTES, "10:00");
        final ConfiguracionCentro actual = ctx.horarios.configuracion(admin);

        final ConfiguracionCentro otraFranja = new ConfiguracionCentro(actual.nombre(), 20, actual.antelacionMinimaMin(),
                actual.diasMaxAnticipacion(), actual.horasLimiteCancelacion(), actual.maxCitasPendientes(),
                actual.zonaHoraria());
        final ValidacionException e = assertThrows(ValidacionException.class,
                () -> ctx.horarios.actualizarConfiguracion(admin, otraFranja));
        assertTrue(e.getMessage().contains("duración de la franja"));
        assertEquals(30, ctx.horarios.configuracion(admin).duracionFranjaMin());

        final ConfiguracionCentro soloNombre = new ConfiguracionCentro("Otro nombre", actual.duracionFranjaMin(),
                actual.antelacionMinimaMin(), actual.diasMaxAnticipacion(), actual.horasLimiteCancelacion(),
                actual.maxCitasPendientes(), actual.zonaHoraria());
        ctx.horarios.actualizarConfiguracion(admin, soloNombre);
        assertEquals("Otro nombre", ctx.horarios.configuracion(admin).nombre());

        ctx.citas.cambiarEstado(cita.id(), EstadoCita.PENDIENTE, EstadoCita.CANCELADA, "x");
        ctx.horarios.actualizarConfiguracion(admin, otraFranja);
        assertEquals(20, ctx.horarios.configuracion(admin).duracionFranjaMin());
    }

    // --------------------------------------------------------------------- horario del centro

    @Test
    void elHorarioDelCentroSeReemplazaYQuedaOrdenado() {
        ctx.horarios.establecerHorarioCentro(admin, List.of(
                t(DayOfWeek.WEDNESDAY, "14:00", "18:00"),
                t(DayOfWeek.WEDNESDAY, "08:00", "12:00"),
                t(DayOfWeek.MONDAY, "09:00", "10:00")));
        assertEquals(List.of(t(DayOfWeek.MONDAY, "09:00", "10:00"), t(DayOfWeek.WEDNESDAY, "08:00", "12:00"),
                t(DayOfWeek.WEDNESDAY, "14:00", "18:00")), ctx.horarios.horarioCentro(sesionAna));
        assertTrue(ctx.auditoriaRepo.listarRecientes(20).stream()
                .anyMatch(l -> l.accion() == AccionAuditoria.CAMBIO_HORARIO_CENTRO));
    }

    @Test
    void elHorarioDelCentroNoPuedeQuedarVacioNiTenerTramosSolapados() {
        assertThrows(ValidacionException.class, () -> ctx.horarios.establecerHorarioCentro(admin, List.of()));
        assertThrows(ValidacionException.class, () -> ctx.horarios.establecerHorarioCentro(admin, null));
        final ValidacionException e = assertThrows(ValidacionException.class, () -> ctx.horarios.establecerHorarioCentro(
                admin, List.of(t(DayOfWeek.MONDAY, "08:00", "12:00"), t(DayOfWeek.MONDAY, "11:00", "15:00"))));
        assertTrue(e.getMessage().contains("lunes"));
        assertEquals(6, ctx.horarios.horarioCentro(admin).size(), "Un horario rechazado no debe cambiar nada");
    }

    // ---------------------------------------------------------------------- horario de doctor

    @Test
    void elDoctorPuedeTenerHorarioPropioDentroDelDelCentro() {
        final List<TramoHorario> propio = List.of(t(DayOfWeek.MONDAY, "09:00", "12:00"), t(DayOfWeek.WEDNESDAY, "13:00", "16:00"));
        ctx.horarios.establecerHorarioDoctor(admin, luis.id(), propio);
        assertEquals(propio, ctx.horarios.horarioDoctor(sesionRita, luis.id()));
        assertTrue(ctx.auditoriaRepo.listarPorEntidad("doctores", luis.id()).stream()
                .anyMatch(l -> l.accion() == AccionAuditoria.CAMBIO_HORARIO_DOCTOR));

        ctx.horarios.establecerHorarioDoctor(admin, luis.id(), List.of());
        assertTrue(ctx.horarios.horarioDoctor(sesionRita, luis.id()).isEmpty());
        ctx.horarios.establecerHorarioDoctor(admin, luis.id(), null);
    }

    @Test
    void elHorarioDelDoctorFueraDelCentroOSolapadoSeRechaza() {
        final ValidacionException fuera = assertThrows(ValidacionException.class, () -> ctx.horarios
                .establecerHorarioDoctor(admin, luis.id(), List.of(t(DayOfWeek.MONDAY, "07:00", "10:00"))));
        assertTrue(fuera.getMessage().contains("dentro del horario del centro"));
        assertTrue(fuera.getMessage().contains("lunes"));
        assertThrows(ValidacionException.class, () -> ctx.horarios
                .establecerHorarioDoctor(admin, luis.id(), List.of(t(DayOfWeek.SUNDAY, "09:00", "10:00"))));
        assertThrows(ValidacionException.class, () -> ctx.horarios.establecerHorarioDoctor(admin, luis.id(),
                List.of(t(DayOfWeek.MONDAY, "09:00", "11:00"), t(DayOfWeek.MONDAY, "10:30", "12:00"))));
        assertThrows(ValidacionException.class, () -> ctx.horarios
                .establecerHorarioDoctor(admin, 999_999, List.of(t(DayOfWeek.MONDAY, "09:00", "10:00"))));
        assertTrue(ctx.horarios.horarioDoctor(admin, luis.id()).isEmpty());
    }

    // ------------------------------------------------------------------------ días cerrados

    @Test
    void cerrarUnDiaAvisaCuantasCitasActivasHabiaYSePuedeReabrir() {
        crearCita(MARTES, "10:00");
        crearCita(MARTES, "10:30");
        final Cita cancelada = crearCita(MARTES, "11:00");
        ctx.citas.cambiarEstado(cancelada.id(), EstadoCita.PENDIENTE, EstadoCita.CANCELADA, "x");

        assertEquals(2, ctx.horarios.cerrarDia(admin, MARTES, "Mantenimiento"));
        assertEquals(List.of(new DiaCerrado(MARTES, "Mantenimiento")),
                ctx.horarios.diasCerrados(sesionAna, MARTES, MARTES));
        assertTrue(ctx.auditoriaRepo.listarRecientes(20).stream()
                .anyMatch(l -> l.accion() == AccionAuditoria.CAMBIO_DIAS_CERRADOS));

        ctx.horarios.reabrirDia(admin, MARTES);
        assertTrue(ctx.horarios.diasCerrados(sesionAna, MARTES, MARTES).isEmpty());
    }

    @Test
    void noSePuedeCerrarDosVecesNiUnaFechaPasadaNiSinMotivoNiReabrirLoQueEstabaAbierto() {
        ctx.horarios.cerrarDia(admin, MARTES, "Feriado");
        assertTrue(assertThrows(ValidacionException.class, () -> ctx.horarios.cerrarDia(admin, MARTES, "Otra vez"))
                .getMessage().contains("ya está cerrado"));
        assertTrue(assertThrows(ValidacionException.class, () -> ctx.horarios.cerrarDia(admin, LocalDate.of(2027, 1, 10), "Ayer"))
                .getMessage().contains("pasada"));
        assertThrows(ValidacionException.class, () -> ctx.horarios.cerrarDia(admin, MARTES.plusDays(1), "  "));
        assertTrue(assertThrows(ValidacionException.class, () -> ctx.horarios.reabrirDia(admin, MARTES.plusDays(1)))
                .getMessage().contains("no estaba cerrado"));
    }

    @Test
    void cambiarElHorarioNoToclaLasCitasYaReservadas() {
        final Cita cita = crearCita(MARTES, "10:00");
        ctx.horarios.establecerHorarioCentro(admin, List.of(t(DayOfWeek.WEDNESDAY, "08:00", "12:00")));
        assertEquals(EstadoCita.PENDIENTE, ctx.citas.buscarPorId(cita.id()).orElseThrow().estado());
        assertEquals(MARTES, ctx.citas.buscarPorId(cita.id()).orElseThrow().fecha());
    }
}
