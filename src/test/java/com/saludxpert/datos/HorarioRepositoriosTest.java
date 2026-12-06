package com.saludxpert.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.db.AbstractDatabaseTest;
import com.saludxpert.db.ClaveDuplicadaException;
import com.saludxpert.db.DbException;
import com.saludxpert.dominio.ConfiguracionCentro;
import com.saludxpert.dominio.DiaCerrado;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.Rol;
import com.saludxpert.dominio.TramoHorario;
import com.saludxpert.dominio.Usuario;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Configuración del centro, horario semanal, días cerrados y horario de cada doctor. */
class HorarioRepositoriosTest extends AbstractDatabaseTest {

    private CentroRepositorio centro;
    private HorarioDoctorRepositorio horarioDoctor;
    private UsuarioRepositorio usuarios;
    private DoctorRepositorio doctores;
    private EspecialidadRepositorio especialidades;

    @BeforeEach
    void crearRepositorios() {
        centro = new CentroRepositorio(jdbc);
        horarioDoctor = new HorarioDoctorRepositorio(jdbc);
        usuarios = new UsuarioRepositorio(jdbc);
        doctores = new DoctorRepositorio(jdbc);
        especialidades = new EspecialidadRepositorio(jdbc);
    }

    private static TramoHorario t(final DayOfWeek dia, final String desde, final String hasta) {
        return new TramoHorario(dia, LocalTime.parse(desde), LocalTime.parse(hasta));
    }

    private Doctor crearDoctor() {
        final Usuario u = usuarios.insertar(Datos.usuario("luis@doctor.saludxpert.com", Rol.DOCTOR));
        return doctores.insertar(u.id(), Datos.doctor("00212345678", especialidades.listar().get(0).id()));
    }

    // ------------------------------------------------------------------------ configuración

    @Test
    void laConfiguracionInicialSaleDeLosDatosSembrados() {
        final ConfiguracionCentro c = centro.obtenerConfiguracion();
        assertEquals("Centro médico", c.nombre());
        assertEquals(30, c.duracionFranjaMin());
        assertEquals(60, c.antelacionMinimaMin());
        assertEquals(90, c.diasMaxAnticipacion());
        assertEquals(2, c.horasLimiteCancelacion());
        assertEquals(3, c.maxCitasPendientes());
        assertEquals(ZoneId.of("America/Santo_Domingo"), c.zonaHoraria());
    }

    @Test
    void laConfiguracionSeGuardaYSeLeeIgual() {
        final ConfiguracionCentro nueva = new ConfiguracionCentro("Clínica Santa Ñ", 20, 15, 30, 6, 5, ZoneId.of("UTC"));
        centro.guardarConfiguracion(nueva);
        assertEquals(nueva, centro.obtenerConfiguracion());
    }

    @Test
    void sinLaFilaDeConfiguracionSeAvisaQueFaltanLasMigraciones() throws Exception {
        jdbc.update("DELETE FROM centro", ps -> { });
        final IllegalStateException e = assertThrows(IllegalStateException.class, centro::obtenerConfiguracion);
        assertTrue(e.getMessage().contains("migraciones"));
    }

    // ------------------------------------------------------------------------ horario del centro

    @Test
    void elHorarioInicialEsDeLunesAViernesYSabadoMedioDia() {
        final List<TramoHorario> horario = centro.listarHorario();
        assertEquals(6, horario.size());
        assertEquals(t(DayOfWeek.MONDAY, "08:00", "17:00"), horario.get(0));
        assertEquals(t(DayOfWeek.SATURDAY, "08:00", "12:00"), horario.get(5));
        assertTrue(horario.stream().noneMatch(x -> x.dia() == DayOfWeek.SUNDAY));
    }

    @Test
    void elHorarioSeReemplazaPorCompletoYQuedaOrdenado() {
        centro.reemplazarHorario(List.of(
                t(DayOfWeek.TUESDAY, "14:00", "18:00"),
                t(DayOfWeek.TUESDAY, "08:00", "12:00"),
                t(DayOfWeek.MONDAY, "09:00", "10:00")));
        assertEquals(List.of(
                t(DayOfWeek.MONDAY, "09:00", "10:00"),
                t(DayOfWeek.TUESDAY, "08:00", "12:00"),
                t(DayOfWeek.TUESDAY, "14:00", "18:00")), centro.listarHorario());
        centro.reemplazarHorario(List.of());
        assertTrue(centro.listarHorario().isEmpty());
    }

    // ------------------------------------------------------------------------ días cerrados

    @Test
    void losDiasCerradosSeAgreganSeBuscanYSeQuitan() {
        final LocalDate a = LocalDate.of(2027, 1, 1);
        final LocalDate b = LocalDate.of(2027, 1, 21);
        centro.agregarDiaCerrado(new DiaCerrado(b, "Día de la Altagracia"));
        centro.agregarDiaCerrado(new DiaCerrado(a, "Año Nuevo"));

        assertEquals("Año Nuevo", centro.buscarDiaCerrado(a).orElseThrow().motivo());
        assertTrue(centro.buscarDiaCerrado(LocalDate.of(2027, 1, 2)).isEmpty());
        assertEquals(List.of(a, b), centro.listarDiasCerrados(a, b).stream().map(DiaCerrado::fecha).toList());
        assertEquals(List.of(b), centro.listarDiasCerrados(LocalDate.of(2027, 1, 2), b).stream().map(DiaCerrado::fecha).toList());

        assertThrows(ClaveDuplicadaException.class, () -> centro.agregarDiaCerrado(new DiaCerrado(a, "otra vez")));
        assertTrue(centro.quitarDiaCerrado(a));
        assertFalse(centro.quitarDiaCerrado(a));
        assertTrue(centro.buscarDiaCerrado(a).isEmpty());
    }

    // ------------------------------------------------------------------------ horario de doctor

    @Test
    void unDoctorNuevoNoTieneHorarioPropio() {
        final Doctor d = crearDoctor();
        assertFalse(horarioDoctor.tieneHorarioPropio(d.id()));
        assertTrue(horarioDoctor.listar(d.id()).isEmpty());
    }

    @Test
    void elHorarioDelDoctorSeFijaSeOrdenaYSeQuita() {
        final Doctor d = crearDoctor();
        horarioDoctor.reemplazar(d.id(), List.of(t(DayOfWeek.WEDNESDAY, "09:00", "12:00"), t(DayOfWeek.MONDAY, "08:00", "10:00")));
        assertTrue(horarioDoctor.tieneHorarioPropio(d.id()));
        assertEquals(List.of(t(DayOfWeek.MONDAY, "08:00", "10:00"), t(DayOfWeek.WEDNESDAY, "09:00", "12:00")),
                horarioDoctor.listar(d.id()));

        horarioDoctor.reemplazar(d.id(), List.of(t(DayOfWeek.FRIDAY, "13:00", "15:00")));
        assertEquals(List.of(t(DayOfWeek.FRIDAY, "13:00", "15:00")), horarioDoctor.listar(d.id()));

        horarioDoctor.reemplazar(d.id(), List.of());
        assertFalse(horarioDoctor.tieneHorarioPropio(d.id()));
    }

    @Test
    void elHorarioDeUnDoctorNoAfectaAOtro() {
        final Doctor d1 = crearDoctor();
        final Usuario u2 = usuarios.insertar(Datos.usuario("marta@doctor.saludxpert.com", Rol.DOCTOR));
        final Doctor d2 = doctores.insertar(u2.id(), Datos.doctor("00255555555", d1.especialidad().id()));
        horarioDoctor.reemplazar(d1.id(), List.of(t(DayOfWeek.MONDAY, "08:00", "10:00")));
        assertTrue(horarioDoctor.tieneHorarioPropio(d1.id()));
        assertFalse(horarioDoctor.tieneHorarioPropio(d2.id()));
    }

    @Test
    void noSePuedeGuardarHorarioParaUnDoctorInexistente() {
        assertThrows(DbException.class, () -> horarioDoctor.reemplazar(999_999, List.of(t(DayOfWeek.MONDAY, "08:00", "10:00"))));
        assertFalse(horarioDoctor.tieneHorarioPropio(999_999));
    }

    @Test
    void siFallaElReemplazoNoSePierdeElHorarioAnterior() {
        final Doctor d = crearDoctor();
        horarioDoctor.reemplazar(d.id(), List.of(t(DayOfWeek.MONDAY, "08:00", "10:00")));
        // Se rompe a mitad: el DELETE ya corrió pero el INSERT falla por la clave foránea. Debe deshacerse todo.
        assertThrows(DbException.class, () -> jdbc.runInTransaction(() -> {
            jdbc.update("DELETE FROM horario_doctor WHERE doctor_id = ?", ps -> ps.setLong(1, d.id()));
            jdbc.update("INSERT INTO horario_doctor (doctor_id, dia_semana, desde, hasta) VALUES (999999, 1, '08:00', '09:00')",
                    ps -> { });
        }));
        assertEquals(List.of(t(DayOfWeek.MONDAY, "08:00", "10:00")), horarioDoctor.listar(d.id()));
    }
}
