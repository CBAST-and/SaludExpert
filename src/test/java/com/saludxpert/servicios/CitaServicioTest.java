package com.saludxpert.servicios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.datos.Datos;
import com.saludxpert.db.AbstractDatabaseTest;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.Cita;
import com.saludxpert.dominio.CitaDetalle;
import com.saludxpert.dominio.ConfiguracionCentro;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.EstadoCita;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.TramoHorario;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Pruebas del servicio de citas contra una base real. El reloj arranca el lunes 11 de enero de 2027 a las
 * 07:00 (hora del centro). Con el horario sembrado (lunes a viernes 8:00-17:00, sábados 8:00-12:00, franjas
 * de 30 minutos, antelación de 1 hora, cancelación hasta 2 horas antes, 3 citas pendientes por paciente).
 */
class CitaServicioTest extends AbstractDatabaseTest {

    private static final LocalDate LUNES = LocalDate.of(2027, 1, 11);
    private static final LocalDate MARTES = LocalDate.of(2027, 1, 12);
    private static final LocalDate MIERCOLES = LocalDate.of(2027, 1, 13);
    private static final LocalDate DOMINGO = LocalDate.of(2027, 1, 17);

    private ContextoDePrueba ctx;
    private Sesion admin;
    private Sesion sesionAna;
    private Sesion sesionBeto;
    private Sesion sesionLuis;
    private Sesion sesionMarta;
    private Sesion sesionRita;
    private Paciente ana;
    private Paciente beto;
    private Doctor luis;
    private Doctor marta;

    @BeforeEach
    void prepararEscenario() {
        ctx = new ContextoDePrueba(jdbc);
        ctx.avanzar(Duration.ofHours(25));
        admin = ctx.sesionAdmin();
        ana = ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        beto = ctx.registro.registrarPaciente("beto@correo.com", ContextoDePrueba.CLAVE,
                Datos.pacienteMinimo(ctx.cedulaNueva()));
        sesionAna = ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE);
        sesionBeto = ctx.autenticacion.iniciarSesion("beto@correo.com", ContextoDePrueba.CLAVE);
        final var dl = ctx.registrarDoctorConCuenta(admin, "luis@doctor.saludxpert.com");
        final var dm = ctx.registrarDoctorConCuenta(admin, "marta@doctor.saludxpert.com");
        luis = dl.perfil();
        marta = dm.perfil();
        sesionLuis = ctx.activar("luis@doctor.saludxpert.com", dl.passwordTemporal());
        sesionMarta = ctx.activar("marta@doctor.saludxpert.com", dm.passwordTemporal());
        final var r = ctx.registrarRecepcionista(admin, "rita@recepcionista.saludxpert.com");
        sesionRita = ctx.activar("rita@recepcionista.saludxpert.com", r.passwordTemporal());
    }

    // ------------------------------------------------------------------------------ utilidades

    private Cita agendarAna(final Doctor d, final LocalDate fecha, final String hora) {
        return ctx.citaServicio.agendarComoPaciente(sesionAna, d.id(), fecha, LocalTime.parse(hora), "Control");
    }

    private Cita agendarBeto(final Doctor d, final LocalDate fecha, final String hora) {
        return ctx.citaServicio.agendarComoPaciente(sesionBeto, d.id(), fecha, LocalTime.parse(hora), "Dolor de cabeza");
    }

    private Cita recepcionAgenda(final Paciente p, final Doctor d, final LocalDate fecha, final String hora) {
        return ctx.citaServicio.agendarParaPaciente(sesionRita, p.id(), d.id(), fecha, LocalTime.parse(hora), "Control");
    }

    private ConfiguracionCentro configuracion() {
        return ctx.horarios.configuracion(admin);
    }

    private void cambiarConfiguracion(final int franja, final int antelacion, final int horasLimite, final String zona) {
        final ConfiguracionCentro c = configuracion();
        ctx.horarios.actualizarConfiguracion(admin, new ConfiguracionCentro(c.nombre(), franja, antelacion,
                c.diasMaxAnticipacion(), horasLimite, c.maxCitasPendientes(), ConfiguracionCentro.zona(zona)));
    }

    private static String mensaje(final Runnable accion) {
        return assertThrows(ValidacionException.class, accion::run).getMessage();
    }

    private Cita porId(final Cita c) {
        return ctx.citas.buscarPorId(c.id()).orElseThrow();
    }

    private static TramoHorario t(final DayOfWeek dia, final String desde, final String hasta) {
        return new TramoHorario(dia, LocalTime.parse(desde), LocalTime.parse(hasta));
    }

    // ------------------------------------------------------------------------ disponibilidad

    @Test
    void pacientesYRecepcionVenLasFranjasLibresDeUnDoctor() {
        final List<LocalTime> franjas = ctx.citaServicio.franjasDisponibles(sesionAna, luis.id(), MARTES);
        assertEquals(18, franjas.size());
        assertEquals(LocalTime.of(8, 0), franjas.get(0));
        assertEquals(franjas, ctx.citaServicio.franjasDisponibles(sesionRita, luis.id(), MARTES));
        assertThrows(AccesoDenegadoException.class, () -> ctx.citaServicio.franjasDisponibles(sesionLuis, luis.id(), MARTES));
        assertThrows(AccesoDenegadoException.class, () -> ctx.citaServicio.franjasDisponibles(admin, luis.id(), MARTES));
        assertEquals("El doctor no existe.", mensaje(() -> ctx.citaServicio.franjasDisponibles(sesionAna, 999_999, MARTES)));
    }

    @Test
    void cambiarElHorarioDelCentroCambiaLasFranjasSinTocarElCodigo() {
        cambiarConfiguracion(20, 60, 2, "America/Santo_Domingo");
        final List<LocalTime> conFranjaDe20 = ctx.citaServicio.franjasDisponibles(sesionAna, luis.id(), MARTES);
        assertEquals(27, conFranjaDe20.size());
        assertEquals(LocalTime.of(8, 20), conFranjaDe20.get(1));

        ctx.horarios.establecerHorarioCentro(admin, List.of(t(DayOfWeek.TUESDAY, "10:00", "12:00")));
        assertEquals(List.of(LocalTime.of(10, 0), LocalTime.of(10, 20), LocalTime.of(10, 40), LocalTime.of(11, 0),
                LocalTime.of(11, 20), LocalTime.of(11, 40)), ctx.citaServicio.franjasDisponibles(sesionAna, luis.id(), MARTES));
        assertTrue(ctx.citaServicio.franjasDisponibles(sesionAna, luis.id(), MIERCOLES).isEmpty());
        assertTrue(mensaje(() -> agendarAna(luis, MIERCOLES, "10:00")).contains("no atiende los miércoles"));
        assertEquals(EstadoCita.PENDIENTE, agendarAna(luis, MARTES, "10:20").estado());
    }

    @Test
    void elHorarioPropioDeUnDoctorRigeSusFranjas() {
        ctx.horarios.establecerHorarioDoctor(admin, luis.id(), List.of(t(DayOfWeek.TUESDAY, "09:00", "11:00")));
        assertEquals(4, ctx.citaServicio.franjasDisponibles(sesionAna, luis.id(), MARTES).size());
        assertEquals(18, ctx.citaServicio.franjasDisponibles(sesionAna, marta.id(), MARTES).size());
        assertTrue(ctx.citaServicio.franjasDisponibles(sesionAna, luis.id(), MIERCOLES).isEmpty());
        assertTrue(mensaje(() -> agendarAna(luis, MIERCOLES, "10:00")).contains("El doctor no atiende los miércoles"));
        assertTrue(mensaje(() -> agendarAna(luis, MARTES, "12:00")).contains("no corresponde a una franja"));
        assertEquals(EstadoCita.PENDIENTE, agendarAna(marta, MARTES, "12:00").estado());
        assertEquals(EstadoCita.PENDIENTE, agendarBeto(luis, MARTES, "10:30").estado());
    }

    // ------------------------------------------------------------------------------- agendar

    @Test
    void unPacienteAgendaYLaFranjaDejaDeEstarDisponible() {
        final Cita cita = agendarAna(luis, MARTES, "10:00");
        assertEquals(EstadoCita.PENDIENTE, cita.estado());
        assertEquals(ana.id(), cita.pacienteId());
        assertEquals(luis.id(), cita.doctorId());
        assertEquals("Control", cita.motivo());

        final List<LocalTime> paraBeto = ctx.citaServicio.franjasDisponibles(sesionBeto, luis.id(), MARTES);
        assertEquals(17, paraBeto.size());
        assertFalse(paraBeto.contains(LocalTime.of(10, 0)));
        assertTrue(ctx.auditoriaRepo.listarPorEntidad("citas", cita.id()).stream().anyMatch(
                l -> l.accion() == AccionAuditoria.AGENDAR_CITA && l.usuarioId() == ana.usuarioId()));
    }

    @Test
    void seRechazaAgendarFueraDeLasReglasYNoQuedaNingunaCita() {
        assertTrue(mensaje(() -> agendarAna(luis, LocalDate.of(2027, 1, 8), "10:00")).contains("fechas pasadas"));
        assertTrue(mensaje(() -> agendarAna(luis, DOMINGO, "10:00")).contains("no atiende los domingos"));
        assertTrue(mensaje(() -> agendarAna(luis, MARTES, "07:00")).contains("no corresponde a una franja"));
        assertTrue(mensaje(() -> agendarAna(luis, MARTES, "08:10")).contains("no corresponde a una franja"));
        assertTrue(mensaje(() -> agendarAna(luis, MARTES, "17:00")).contains("no corresponde a una franja"));
        assertTrue(mensaje(() -> agendarAna(luis, LocalDate.of(2027, 4, 13), "10:00")).contains("hasta 90 días"));
        assertTrue(mensaje(() -> ctx.citaServicio.agendarComoPaciente(sesionAna, luis.id(), MARTES, LocalTime.of(10, 0), "  "))
                .contains("motivo"));
        assertEquals("El doctor no existe.", mensaje(() ->
                ctx.citaServicio.agendarComoPaciente(sesionAna, 999_999, MARTES, LocalTime.of(10, 0), "Control")));
        assertTrue(ctx.citaServicio.misCitas(sesionAna).isEmpty());
    }

    @Test
    void unDiaCerradoNoSePuedeReservarHastaQueSeReabre() {
        ctx.horarios.cerrarDia(admin, MARTES, "Feriado");
        final String m = mensaje(() -> agendarAna(luis, MARTES, "10:00"));
        assertTrue(m.contains("cerrado") && m.contains("Feriado"));
        assertTrue(ctx.citaServicio.franjasDisponibles(sesionAna, luis.id(), MARTES).isEmpty());
        ctx.horarios.reabrirDia(admin, MARTES);
        assertEquals(EstadoCita.PENDIENTE, agendarAna(luis, MARTES, "10:00").estado());
    }

    @Test
    void hoyNoSePuedeReservarLoQueYaPasoNiLoDemasiadoCercano() {
        ctx.avanzar(Duration.ofHours(2)); // lunes 09:00
        assertEquals(LocalTime.of(10, 0), ctx.citaServicio.franjasDisponibles(sesionAna, luis.id(), LUNES).get(0));
        assertTrue(mensaje(() -> agendarAna(luis, LUNES, "09:30")).contains("al menos 1 hora"));
        assertTrue(mensaje(() -> agendarAna(luis, LUNES, "09:00")).contains("ya pasó"));
        assertTrue(mensaje(() -> agendarAna(luis, LUNES, "08:00")).contains("ya pasó"));
        assertEquals(EstadoCita.PENDIENTE, agendarAna(luis, LUNES, "10:00").estado());
    }

    @Test
    void laAntelacionMinimaSaleDeLaConfiguracion() {
        ctx.avanzar(Duration.ofHours(2)); // lunes 09:00
        cambiarConfiguracion(30, 0, 2, "America/Santo_Domingo");
        assertEquals(LocalTime.of(9, 0), ctx.citaServicio.franjasDisponibles(sesionAna, luis.id(), LUNES).get(0));
        assertEquals(EstadoCita.PENDIENTE, agendarAna(luis, LUNES, "09:00").estado());
    }

    @Test
    void unaFranjaOcupadaNoSePuedeReservarOtraVez() {
        agendarAna(luis, MARTES, "10:00");
        assertEquals("Esa franja ya está ocupada.", mensaje(() -> agendarBeto(luis, MARTES, "10:00")));
        assertEquals(EstadoCita.PENDIENTE, agendarBeto(marta, MARTES, "10:00").estado());
    }

    @Test
    void dosPersonasQueReservanLaMismaFranjaAlMismoTiempoSoloUnaLaConsigue() throws Exception {
        final ExecutorService hilos = Executors.newFixedThreadPool(2);
        try {
            final CountDownLatch salida = new CountDownLatch(1);
            final List<Future<Cita>> intentos = new ArrayList<>();
            for (final Sesion s : List.of(sesionAna, sesionBeto)) {
                intentos.add(hilos.submit(() -> {
                    salida.await();
                    return ctx.citaServicio.agendarComoPaciente(s, luis.id(), MARTES, LocalTime.of(11, 0), "Control");
                }));
            }
            salida.countDown();
            int exitos = 0;
            int rechazos = 0;
            for (final Future<Cita> f : intentos) {
                try {
                    assertNotNull(f.get());
                    exitos++;
                } catch (java.util.concurrent.ExecutionException e) {
                    assertTrue(e.getCause() instanceof ValidacionException, "Error inesperado: " + e.getCause());
                    rechazos++;
                }
            }
            assertEquals(1, exitos);
            assertEquals(1, rechazos);
            assertEquals(1, ctx.citas.listarPorDoctorYFecha(luis.id(), MARTES).size());
        } finally {
            hilos.shutdownNow();
        }
    }

    @Test
    void unPacienteTieneUnMaximoDeCitasPendientesPeroRecepcionNo() {
        agendarAna(luis, MARTES, "09:00");
        agendarAna(luis, MARTES, "09:30");
        final Cita tercera = agendarAna(luis, MARTES, "10:00");
        assertTrue(mensaje(() -> agendarAna(luis, MARTES, "10:30")).contains("el máximo es 3"));

        ctx.citaServicio.cancelar(sesionAna, tercera.id(), null);
        agendarAna(luis, MARTES, "10:30");
        assertEquals(EstadoCita.PENDIENTE, recepcionAgenda(ana, luis, MARTES, "11:00").estado(),
                "Recepción no tiene el límite de pendientes");
        assertEquals(4, ctx.citas.contarPendientesDePaciente(ana.id(), LUNES));
    }

    @Test
    void unPacienteNoPuedeTenerDosCitasALaMismaHoraConDoctoresDistintos() {
        agendarAna(luis, MARTES, "10:00");
        assertTrue(mensaje(() -> agendarAna(marta, MARTES, "10:00")).contains("ya tiene otra cita a esa hora"));
        assertEquals(EstadoCita.PENDIENTE, agendarAna(marta, MARTES, "10:30").estado());
    }

    @Test
    void recepcionAgendaParaUnPacienteYNadieMasPuede() {
        final Cita cita = recepcionAgenda(ana, luis, MARTES, "10:00");
        assertEquals(ana.id(), cita.pacienteId());
        assertTrue(ctx.auditoriaRepo.listarPorEntidad("citas", cita.id()).stream().anyMatch(
                l -> l.accion() == AccionAuditoria.AGENDAR_CITA && l.usuarioId() == sesionRita.usuarioId()));

        for (final Sesion intruso : List.of(sesionAna, sesionLuis, admin)) {
            assertThrows(AccesoDenegadoException.class, () -> ctx.citaServicio.agendarParaPaciente(
                    intruso, beto.id(), luis.id(), MARTES, LocalTime.of(11, 0), "Control"));
        }
        assertEquals("El paciente no existe.", mensaje(() -> ctx.citaServicio.agendarParaPaciente(
                sesionRita, 999_999, luis.id(), MARTES, LocalTime.of(11, 0), "Control")));
        assertTrue(ctx.citaServicio.misCitas(sesionBeto).isEmpty());
    }

    // ------------------------------------------------------------------------------ consultar

    @Test
    void cadaPacienteVeSoloSusCitas() {
        agendarAna(luis, MARTES, "10:00");
        agendarAna(marta, MIERCOLES, "09:00");
        agendarBeto(luis, MARTES, "11:00");

        final List<CitaDetalle> deAna = ctx.citaServicio.misCitas(sesionAna);
        assertEquals(2, deAna.size());
        assertTrue(deAna.stream().allMatch(c -> c.pacienteNombre().equals("Ana Pérez")));
        assertEquals(1, ctx.citaServicio.misCitas(sesionBeto).size());
        assertEquals("Beto Díaz", ctx.citaServicio.misCitas(sesionBeto).get(0).pacienteNombre());

        for (final Sesion otro : List.of(sesionLuis, sesionRita, admin)) {
            assertThrows(AccesoDenegadoException.class, () -> ctx.citaServicio.misCitas(otro));
        }
    }

    @Test
    void cadaDoctorVeSoloSuAgendaYRecepcionVeTodasLasCitasDelDia() {
        agendarAna(luis, MARTES, "10:00");
        agendarBeto(marta, MARTES, "11:00");

        assertEquals(1, ctx.citaServicio.agendaDelDoctor(sesionLuis, MARTES).size());
        assertEquals("Ana Pérez", ctx.citaServicio.agendaDelDoctor(sesionLuis, MARTES).get(0).pacienteNombre());
        assertEquals("Beto Díaz", ctx.citaServicio.agendaDelDoctor(sesionMarta, MARTES).get(0).pacienteNombre());
        assertTrue(ctx.citaServicio.agendaDelDoctor(sesionLuis, MIERCOLES).isEmpty());
        assertEquals(2, ctx.citaServicio.citasDelDia(sesionRita, MARTES).size());

        assertThrows(AccesoDenegadoException.class, () -> ctx.citaServicio.agendaDelDoctor(sesionAna, MARTES));
        assertThrows(AccesoDenegadoException.class, () -> ctx.citaServicio.agendaDelDoctor(sesionRita, MARTES));
        assertThrows(AccesoDenegadoException.class, () -> ctx.citaServicio.citasDelDia(sesionAna, MARTES));
        assertThrows(AccesoDenegadoException.class, () -> ctx.citaServicio.citasDelDia(sesionLuis, MARTES));
        assertThrows(AccesoDenegadoException.class, () -> ctx.citaServicio.citasDelDia(admin, MARTES));
    }

    @Test
    void conUnaContrasenaTemporalNoSePuedeUsarElSistema() {
        final var nuevo = ctx.registrarDoctorConCuenta(admin, "nuevo@doctor.saludxpert.com");
        final Sesion temporal = ctx.autenticacion.iniciarSesion("nuevo@doctor.saludxpert.com", nuevo.passwordTemporal());
        final AccesoDenegadoException e = assertThrows(AccesoDenegadoException.class,
                () -> ctx.citaServicio.agendaDelDoctor(temporal, MARTES));
        assertTrue(e.getMessage().contains("cambiar tu contraseña"));
        final Sesion definitiva = ctx.autenticacion.cambiarPassword(temporal, nuevo.passwordTemporal(), ContextoDePrueba.CLAVE);
        assertTrue(ctx.citaServicio.agendaDelDoctor(definitiva, MARTES).isEmpty());
    }

    // ------------------------------------------------------------------------------- cancelar

    @Test
    void unPacienteCancelaSuCitaYLaFranjaQuedaLibre() {
        final Cita cita = agendarAna(luis, MARTES, "10:00");
        ctx.citaServicio.cancelar(sesionAna, cita.id(), null);
        final Cita tras = porId(cita);
        assertEquals(EstadoCita.CANCELADA, tras.estado());
        assertEquals("Cancelada por el paciente.", tras.motivoCancelacion());
        assertTrue(ctx.citaServicio.franjasDisponibles(sesionBeto, luis.id(), MARTES).contains(LocalTime.of(10, 0)));
        assertTrue(ctx.auditoriaRepo.listarPorEntidad("citas", cita.id()).stream().anyMatch(
                l -> l.accion() == AccionAuditoria.CANCELAR_CITA && "por el paciente".equals(l.detalle())));
        assertTrue(mensaje(() -> ctx.citaServicio.cancelar(sesionAna, cita.id(), null)).contains("ya está cancelada"));
        assertEquals(EstadoCita.PENDIENTE, agendarBeto(luis, MARTES, "10:00").estado());
    }

    @Test
    void elPacienteSePuedeDarElMotivoDeLaCancelacion() {
        final Cita cita = agendarAna(luis, MARTES, "10:00");
        ctx.citaServicio.cancelar(sesionAna, cita.id(), "  Viajo ese día ");
        assertEquals("Viajo ese día", porId(cita).motivoCancelacion());
    }

    @Test
    void nadiePuedeCancelarLasCitasDeOtroPacienteYElErrorNoDelataSiExisten() {
        final Cita deAna = agendarAna(luis, MARTES, "10:00");
        final String ajena = assertThrows(AccesoDenegadoException.class,
                () -> ctx.citaServicio.cancelar(sesionBeto, deAna.id(), "x")).getMessage();
        final String inexistente = assertThrows(AccesoDenegadoException.class,
                () -> ctx.citaServicio.cancelar(sesionBeto, 999_999, "x")).getMessage();
        assertEquals(ajena, inexistente);
        // La cita es de Luis: otro doctor (Marta) no puede cancelarla, y el administrador tampoco.
        assertThrows(AccesoDenegadoException.class, () -> ctx.citaServicio.cancelar(sesionMarta, deAna.id(), "x"));
        assertThrows(AccesoDenegadoException.class, () -> ctx.citaServicio.cancelar(admin, deAna.id(), "x"));
        assertEquals(EstadoCita.PENDIENTE, porId(deAna).estado());
    }

    @Test
    void recepcionCancelaCualquierCitaPeroDebeIndicarElMotivo() {
        final Cita cita = agendarAna(luis, MARTES, "10:00");
        assertTrue(mensaje(() -> ctx.citaServicio.cancelar(sesionRita, cita.id(), "  ")).contains("motivo"));
        assertEquals(EstadoCita.PENDIENTE, porId(cita).estado());

        ctx.citaServicio.cancelar(sesionRita, cita.id(), "El doctor no podrá atender");
        assertEquals(EstadoCita.CANCELADA, porId(cita).estado());
        assertEquals("El doctor no podrá atender", porId(cita).motivoCancelacion());
        assertTrue(ctx.auditoriaRepo.listarPorEntidad("citas", cita.id()).stream().anyMatch(
                l -> l.accion() == AccionAuditoria.CANCELAR_CITA && "por el personal".equals(l.detalle())));
        assertEquals("La cita no existe.", mensaje(() -> ctx.citaServicio.cancelar(sesionRita, 999_999, "x")));
    }

    @Test
    void elPacienteSoloPuedeCancelarConAntelacionSuficientePeroRecepcionNoTieneEseLimite() {
        final Cita cercana = recepcionAgenda(ana, luis, LUNES, "08:30"); // faltan 1 h 30 min, el límite es de 2 h
        final Cita despues = recepcionAgenda(ana, luis, LUNES, "09:00");
        final String m = mensaje(() -> ctx.citaServicio.cancelar(sesionAna, cercana.id(), null));
        assertTrue(m.contains("hasta 2 horas antes"));
        assertEquals(EstadoCita.PENDIENTE, porId(cercana).estado());

        ctx.citaServicio.cancelar(sesionRita, cercana.id(), "Pedido por teléfono");
        assertEquals(EstadoCita.CANCELADA, porId(cercana).estado());

        ctx.avanzar(Duration.ofHours(3)); // ya son las 10:00: la cita de las 9:00 pasó
        assertTrue(mensaje(() -> ctx.citaServicio.cancelar(sesionAna, despues.id(), null)).contains("ya pasó"));
    }

    @Test
    void elPlazoParaCancelarSaleDeLaConfiguracion() {
        final Cita cercana = recepcionAgenda(ana, luis, LUNES, "08:30");
        cambiarConfiguracion(30, 60, 0, "America/Santo_Domingo");
        ctx.citaServicio.cancelar(sesionAna, cercana.id(), null);
        assertEquals(EstadoCita.CANCELADA, porId(cercana).estado());
    }

    // ----------------------------------------------------------------------------- reprogramar

    @Test
    void unPacienteMueveSuCitaYLaFranjaAnteriorQuedaLibre() {
        final Cita cita = agendarAna(luis, MARTES, "10:00");
        final Cita movida = ctx.citaServicio.reprogramar(sesionAna, cita.id(), MIERCOLES, LocalTime.of(11, 0));
        assertEquals(MIERCOLES, movida.fecha());
        assertEquals(LocalTime.of(11, 0), movida.hora());
        assertEquals(EstadoCita.PENDIENTE, movida.estado());
        assertEquals(cita.id(), movida.id());
        assertTrue(ctx.citaServicio.franjasDisponibles(sesionBeto, luis.id(), MARTES).contains(LocalTime.of(10, 0)));
        assertFalse(ctx.citaServicio.franjasDisponibles(sesionBeto, luis.id(), MIERCOLES).contains(LocalTime.of(11, 0)));
        assertTrue(ctx.auditoriaRepo.listarPorEntidad("citas", cita.id()).stream().anyMatch(
                l -> l.accion() == AccionAuditoria.REPROGRAMAR_CITA && "por el paciente".equals(l.detalle())));
    }

    @Test
    void reprogramarRespetaLasMismasReglasQueAgendar() {
        final Cita cita = agendarAna(luis, MARTES, "10:00");
        agendarBeto(luis, MIERCOLES, "12:00");
        agendarAna(marta, MIERCOLES, "10:00");

        assertTrue(mensaje(() -> ctx.citaServicio.reprogramar(sesionAna, cita.id(), MARTES, LocalTime.of(10, 0)))
                .contains("ya está en esa fecha y hora"));
        assertTrue(mensaje(() -> ctx.citaServicio.reprogramar(sesionAna, cita.id(), MIERCOLES, LocalTime.of(12, 0)))
                .contains("ya está ocupada"));
        assertTrue(mensaje(() -> ctx.citaServicio.reprogramar(sesionAna, cita.id(), DOMINGO, LocalTime.of(10, 0)))
                .contains("no atiende los domingos"));
        assertTrue(mensaje(() -> ctx.citaServicio.reprogramar(sesionAna, cita.id(), MIERCOLES, LocalTime.of(7, 0)))
                .contains("no corresponde a una franja"));
        assertTrue(mensaje(() -> ctx.citaServicio.reprogramar(sesionAna, cita.id(), MIERCOLES, LocalTime.of(10, 0)))
                .contains("ya tiene otra cita a esa hora"));
        final Cita sinCambios = porId(cita);
        assertEquals(MARTES, sinCambios.fecha());
        assertEquals(LocalTime.of(10, 0), sinCambios.hora());
    }

    @Test
    void soloSeMuevenCitasPropiasYPendientes() {
        final Cita cita = agendarAna(luis, MARTES, "10:00");
        final String ajena = assertThrows(AccesoDenegadoException.class,
                () -> ctx.citaServicio.reprogramar(sesionBeto, cita.id(), MIERCOLES, LocalTime.of(9, 0))).getMessage();
        final String inexistente = assertThrows(AccesoDenegadoException.class,
                () -> ctx.citaServicio.reprogramar(sesionBeto, 999_999, MIERCOLES, LocalTime.of(9, 0))).getMessage();
        assertEquals(ajena, inexistente);
        assertThrows(AccesoDenegadoException.class,
                () -> ctx.citaServicio.reprogramar(sesionLuis, cita.id(), MIERCOLES, LocalTime.of(9, 0)));
        assertThrows(AccesoDenegadoException.class,
                () -> ctx.citaServicio.reprogramar(admin, cita.id(), MIERCOLES, LocalTime.of(9, 0)));

        ctx.citaServicio.cancelar(sesionAna, cita.id(), null);
        assertTrue(mensaje(() -> ctx.citaServicio.reprogramar(sesionAna, cita.id(), MIERCOLES, LocalTime.of(9, 0)))
                .contains("pendientes"));
    }

    @Test
    void elPlazoParaMoverUnaCitaSoloAplicaAlPacienteYRecepcionPuedeMoverCualquiera() {
        final Cita cercana = recepcionAgenda(ana, luis, LUNES, "08:30");
        assertTrue(mensaje(() -> ctx.citaServicio.reprogramar(sesionAna, cercana.id(), MARTES, LocalTime.of(9, 0)))
                .contains("hasta 2 horas antes"));
        final Cita movida = ctx.citaServicio.reprogramar(sesionRita, cercana.id(), MARTES, LocalTime.of(9, 0));
        assertEquals(MARTES, movida.fecha());
        assertEquals("La cita no existe.",
                mensaje(() -> ctx.citaServicio.reprogramar(sesionRita, 999_999, MARTES, LocalTime.of(9, 0))));
    }

    // -------------------------------------------------------------------------- atención del doctor

    @Test
    void elDoctorAtiendeSusCitasElDiaDeLaCita() {
        final Cita hoy = recepcionAgenda(ana, luis, LUNES, "08:30");
        ctx.citaServicio.iniciarAtencion(sesionLuis, hoy.id());
        assertEquals(EstadoCita.EN_CURSO, porId(hoy).estado());

        assertTrue(mensaje(() -> ctx.citaServicio.cancelar(sesionAna, hoy.id(), null)).contains("en curso"));
        assertTrue(mensaje(() -> ctx.citaServicio.cancelar(sesionRita, hoy.id(), "x")).contains("en curso"));
        assertTrue(mensaje(() -> ctx.citaServicio.iniciarAtencion(sesionLuis, hoy.id())).contains("en curso"));

        ctx.citaServicio.finalizarAtencion(sesionLuis, hoy.id());
        assertEquals(EstadoCita.FINALIZADA, porId(hoy).estado());
        assertTrue(mensaje(() -> ctx.citaServicio.iniciarAtencion(sesionLuis, hoy.id())).contains("finalizada"));
        assertTrue(mensaje(() -> ctx.citaServicio.finalizarAtencion(sesionLuis, hoy.id())).contains("finalizada"));
    }

    @Test
    void elDoctorSoloManejaSusCitasYSoloDespuesDeIniciarlasLasFinaliza() {
        final Cita hoy = recepcionAgenda(ana, luis, LUNES, "08:30");
        assertThrows(AccesoDenegadoException.class, () -> ctx.citaServicio.iniciarAtencion(sesionMarta, hoy.id()));
        assertThrows(AccesoDenegadoException.class, () -> ctx.citaServicio.iniciarAtencion(sesionAna, hoy.id()));
        assertThrows(AccesoDenegadoException.class, () -> ctx.citaServicio.iniciarAtencion(sesionRita, hoy.id()));
        assertThrows(AccesoDenegadoException.class, () -> ctx.citaServicio.iniciarAtencion(sesionLuis, 999_999));
        assertTrue(mensaje(() -> ctx.citaServicio.finalizarAtencion(sesionLuis, hoy.id())).contains("pendiente"));
        assertEquals(EstadoCita.PENDIENTE, porId(hoy).estado());
    }

    @Test
    void noSePuedeIniciarLaAtencionDeUnaCitaDeOtroDia() {
        final Cita manana = agendarAna(luis, MARTES, "10:00");
        assertTrue(mensaje(() -> ctx.citaServicio.iniciarAtencion(sesionLuis, manana.id()))
                .contains("el día de la cita"));
        assertEquals(EstadoCita.PENDIENTE, porId(manana).estado());
    }

    // ---------------------------------------------------------------------------- zona horaria

    @Test
    void laZonaHorariaDelCentroDefineQueEsHoy() {
        ctx.avanzar(Duration.ofHours(14)); // 01:00 UTC del martes = lunes 21:00 en Santo Domingo
        assertTrue(mensaje(() -> agendarAna(luis, LUNES, "08:00")).contains("ya pasó"));

        cambiarConfiguracion(30, 60, 2, "UTC");
        assertTrue(mensaje(() -> agendarAna(luis, LUNES, "08:00")).contains("fechas pasadas"));
        assertEquals(EstadoCita.PENDIENTE, agendarAna(luis, MARTES, "09:00").estado());
    }

    // ------------------------------------------------------------------------ el doctor cancela

    @Test
    void elDoctorCancelaSusCitasConMotivoYEnCualquierMomento() {
        final Cita cercana = recepcionAgenda(ana, luis, LUNES, "08:30"); // faltan 1 h 30 min: el paciente ya no podría
        assertTrue(mensaje(() -> ctx.citaServicio.cancelar(sesionLuis, cercana.id(), "  ")).contains("motivo"));
        assertEquals(EstadoCita.PENDIENTE, porId(cercana).estado());

        ctx.citaServicio.cancelar(sesionLuis, cercana.id(), "Urgencia en el hospital");
        assertEquals(EstadoCita.CANCELADA, porId(cercana).estado());
        assertEquals("Urgencia en el hospital", porId(cercana).motivoCancelacion());
        assertTrue(ctx.auditoriaRepo.listarPorEntidad("citas", cercana.id()).stream().anyMatch(
                l -> l.accion() == AccionAuditoria.CANCELAR_CITA && "por el doctor".equals(l.detalle())
                        && l.usuarioId() == sesionLuis.usuarioId()));
        assertTrue(ctx.citaServicio.franjasDisponibles(sesionBeto, luis.id(), LUNES).contains(LocalTime.of(8, 30)));
    }

    @Test
    void unDoctorSoloCancelaSusCitasYSoloLasPendientes() {
        final Cita deLuis = agendarAna(luis, MARTES, "10:00");
        assertThrows(AccesoDenegadoException.class, () -> ctx.citaServicio.cancelar(sesionMarta, deLuis.id(), "x"));
        assertThrows(AccesoDenegadoException.class, () -> ctx.citaServicio.cancelar(sesionMarta, 999_999, "x"));
        assertEquals(EstadoCita.PENDIENTE, porId(deLuis).estado());

        final Cita hoy = recepcionAgenda(beto, luis, LUNES, "09:00");
        ctx.citaServicio.iniciarAtencion(sesionLuis, hoy.id());
        assertTrue(mensaje(() -> ctx.citaServicio.cancelar(sesionLuis, hoy.id(), "x")).contains("en curso"));
    }

    // -------------------------------------------------------------------- doctor desactivado

    @Test
    void aUnDoctorDesactivadoYaNoSeLeAgendanCitasPeroLasExistentesSeConservan() {
        final Cita existente = agendarAna(luis, MARTES, "10:00");
        final int sinAtender = ctx.cuentas.desactivar(admin, luis.usuarioId());
        assertEquals(1, sinAtender);

        assertEquals("El doctor no está disponible.", mensaje(() ->
                ctx.citaServicio.franjasDisponibles(sesionAna, luis.id(), MARTES)));
        assertEquals("El doctor no está disponible.", mensaje(() -> agendarBeto(luis, MARTES, "11:00")));
        assertEquals("El doctor no está disponible.", mensaje(() -> recepcionAgenda(beto, luis, MARTES, "11:00")));
        assertEquals("El doctor no está disponible.", mensaje(() ->
                ctx.citaServicio.reprogramar(sesionAna, existente.id(), MIERCOLES, LocalTime.of(10, 0))));

        assertEquals(EstadoCita.PENDIENTE, porId(existente).estado(), "La cita ya reservada no se toca");
        ctx.citaServicio.cancelar(sesionAna, existente.id(), null);
        assertEquals(EstadoCita.PENDIENTE, agendarBeto(marta, MARTES, "11:00").estado(), "Los demás doctores siguen igual");
    }

    @Test
    void alReactivarAUnDoctorVuelveAPoderRecibirCitas() {
        ctx.cuentas.desactivar(admin, luis.usuarioId());
        assertEquals("El doctor no está disponible.", mensaje(() -> agendarAna(luis, MARTES, "10:00")));
        ctx.cuentas.reactivar(admin, luis.usuarioId());
        assertEquals(EstadoCita.PENDIENTE, agendarAna(luis, MARTES, "10:00").estado());
    }
}
