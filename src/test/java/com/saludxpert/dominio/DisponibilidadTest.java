package com.saludxpert.dominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** El cálculo de franjas es lógica pura, así que se prueba con todos sus casos de borde. */
class DisponibilidadTest {

    private static final LocalDate LUNES = LocalDate.of(2027, 1, 11);
    private static final LocalDate MARTES = LocalDate.of(2027, 1, 12);
    private static final LocalDate SABADO = LocalDate.of(2027, 1, 16);
    private static final LocalDate DOMINGO = LocalDate.of(2027, 1, 17);
    /** Lunes 11 de enero de 2027, 07:00 (hora del centro). */
    private static final LocalDateTime AHORA = LocalDateTime.of(2027, 1, 11, 7, 0);

    private static TramoHorario t(final DayOfWeek dia, final String desde, final String hasta) {
        return new TramoHorario(dia, LocalTime.parse(desde), LocalTime.parse(hasta));
    }

    private static List<TramoHorario> semanaLaboral() {
        final List<TramoHorario> tramos = new ArrayList<>();
        for (final DayOfWeek d : new DayOfWeek[] {DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY, DayOfWeek.FRIDAY}) {
            tramos.add(t(d, "08:00", "17:00"));
        }
        tramos.add(t(DayOfWeek.SATURDAY, "08:00", "12:00"));
        return tramos;
    }

    private static ConfiguracionCentro cfg(final int franja, final int antelacion) {
        return new ConfiguracionCentro("Clínica", franja, antelacion, 90, 2, 3, ZoneId.of("UTC"));
    }

    private static Disponibilidad.Entrada entrada(final LocalDate fecha) {
        return new Disponibilidad.Entrada(fecha, cfg(30, 60), semanaLaboral(), false, List.of(), null, Set.of(), AHORA);
    }

    private static Disponibilidad.Entrada con(final LocalDate fecha, final ConfiguracionCentro c,
            final List<TramoHorario> centro, final boolean propio, final List<TramoHorario> doctor,
            final String cierre, final Set<LocalTime> ocupadas, final LocalDateTime ahora) {
        return new Disponibilidad.Entrada(fecha, c, centro, propio, doctor, cierre, ocupadas, ahora);
    }

    private static String motivo(final Disponibilidad.Entrada e, final String hora) {
        return Disponibilidad.motivoDeRechazo(e, LocalTime.parse(hora)).orElse("(disponible)");
    }

    // ------------------------------------------------------------------------ franjas básicas

    @Test
    void unDiaLaboralTieneFranjasCadaMediaHoraYLaUltimaCabeAntesDelCierre() {
        final List<LocalTime> franjas = Disponibilidad.franjasLibres(entrada(MARTES));
        assertEquals(18, franjas.size());
        assertEquals(LocalTime.of(8, 0), franjas.get(0));
        assertEquals(LocalTime.of(16, 30), franjas.get(17));
        assertTrue(franjas.stream().noneMatch(f -> f.equals(LocalTime.of(17, 0))), "A las 17:00 ya no cabe una cita");
    }

    @Test
    void elSabadoSoloHayFranjasPorLaManana() {
        final List<LocalTime> franjas = Disponibilidad.franjasLibres(entrada(SABADO));
        assertEquals(8, franjas.size());
        assertEquals(LocalTime.of(11, 30), franjas.get(7));
    }

    @Test
    void laDuracionDeLaFranjaSalePorCompletoDeLaConfiguracion() {
        final var e = con(MARTES, cfg(20, 60), semanaLaboral(), false, List.of(), null, Set.of(), AHORA);
        final List<LocalTime> franjas = Disponibilidad.franjasLibres(e);
        assertEquals(27, franjas.size());
        assertEquals(List.of(LocalTime.of(8, 0), LocalTime.of(8, 20), LocalTime.of(8, 40)), franjas.subList(0, 3));
        assertEquals(LocalTime.of(16, 40), franjas.get(26));
    }

    @Test
    void unaCitaSoloSeOfreceSiCabeEntera() {
        final var e = con(MARTES, cfg(30, 60), List.of(t(DayOfWeek.TUESDAY, "08:00", "08:45")), false, List.of(), null,
                Set.of(), AHORA);
        assertEquals(List.of(LocalTime.of(8, 0)), Disponibilidad.franjasLibres(e));
    }

    @Test
    void unDiaPuedeTenerVariosTramosYNoHayFranjasEnElDescanso() {
        final var centro = List.of(t(DayOfWeek.TUESDAY, "08:00", "12:00"), t(DayOfWeek.TUESDAY, "14:00", "17:00"));
        final var e = con(MARTES, cfg(30, 60), centro, false, List.of(), null, Set.of(), AHORA);
        final List<LocalTime> franjas = Disponibilidad.franjasLibres(e);
        assertEquals(8 + 6, franjas.size());
        assertTrue(franjas.contains(LocalTime.of(11, 30)));
        assertTrue(franjas.contains(LocalTime.of(14, 0)));
        assertTrue(franjas.stream().noneMatch(f -> f.equals(LocalTime.of(12, 0)) || f.equals(LocalTime.of(13, 30))));
        assertTrue(motivo(e, "12:30").contains("no corresponde a una franja"));
    }

    @Test
    void lasHorasOcupadasNoSeOfrecen() {
        final var e = con(MARTES, cfg(30, 60), semanaLaboral(), false, List.of(), null,
                Set.of(LocalTime.of(9, 0), LocalTime.of(14, 30)), AHORA);
        final List<LocalTime> franjas = Disponibilidad.franjasLibres(e);
        assertEquals(16, franjas.size());
        assertTrue(franjas.stream().noneMatch(f -> f.equals(LocalTime.of(9, 0)) || f.equals(LocalTime.of(14, 30))));
        assertEquals("Esa franja ya está ocupada.", motivo(e, "09:00"));
    }

    // ---------------------------------------------------------------------- horario del doctor

    @Test
    void unDoctorConHorarioPropioSoloAtiendeLoSuyo() {
        final var doctor = List.of(t(DayOfWeek.MONDAY, "09:00", "12:00"));
        final var lunes = con(LUNES, cfg(30, 0), semanaLaboral(), true, doctor, null, Set.of(), AHORA);
        assertEquals(6, Disponibilidad.franjasLibres(lunes).size());
        assertEquals(LocalTime.of(9, 0), Disponibilidad.franjasLibres(lunes).get(0));

        final var martes = con(MARTES, cfg(30, 0), semanaLaboral(), true, doctor, null, Set.of(), AHORA);
        assertTrue(Disponibilidad.franjasLibres(martes).isEmpty());
        assertEquals("El doctor no atiende los martes.", motivo(martes, "10:00"));
    }

    @Test
    void elHorarioDelDoctorNuncaSalePorFueraDelHorarioDelCentro() {
        final var doctor = List.of(t(DayOfWeek.MONDAY, "07:00", "10:00"));
        final var e = con(LUNES, cfg(30, 0), semanaLaboral(), true, doctor, null, Set.of(), AHORA);
        final List<LocalTime> franjas = Disponibilidad.franjasLibres(e);
        assertEquals(List.of(LocalTime.of(8, 0), LocalTime.of(8, 30), LocalTime.of(9, 0), LocalTime.of(9, 30)), franjas);
    }

    @Test
    void siElDoctorNoCoincideConElCentroNoHayHorario() {
        final var doctor = List.of(t(DayOfWeek.MONDAY, "18:00", "20:00"));
        final var e = con(LUNES, cfg(30, 0), semanaLaboral(), true, doctor, null, Set.of(), AHORA);
        assertTrue(Disponibilidad.franjasLibres(e).isEmpty());
        assertTrue(motivo(e, "18:00").contains("dentro del horario del centro"));
    }

    @Test
    void sinHorarioPropioElDoctorUsaElDelCentro() {
        final var e = con(MARTES, cfg(30, 60), semanaLaboral(), false, List.of(t(DayOfWeek.TUESDAY, "09:00", "10:00")),
                null, Set.of(), AHORA);
        assertEquals(18, Disponibilidad.franjasLibres(e).size(), "Si no tiene horario propio, se ignora la lista del doctor");
    }

    // ---------------------------------------------------------------- días cerrados y fechas

    @Test
    void unDiaCerradoNoTieneFranjasYExplicaElMotivo() {
        final var e = con(MARTES, cfg(30, 60), semanaLaboral(), false, List.of(), "Año Nuevo", Set.of(), AHORA);
        assertTrue(Disponibilidad.franjasLibres(e).isEmpty());
        assertEquals("El centro está cerrado ese día (Año Nuevo).", motivo(e, "09:00"));
    }

    @Test
    void elDomingoElCentroNoAtiende() {
        final var e = entrada(DOMINGO);
        assertTrue(Disponibilidad.franjasLibres(e).isEmpty());
        assertEquals("El centro no atiende los domingos.", motivo(e, "09:00"));
        assertEquals("El centro no atiende los domingos.", motivo(
                con(DOMINGO, cfg(30, 60), semanaLaboral(), true, List.of(t(DayOfWeek.SUNDAY, "09:00", "10:00")), null,
                        Set.of(), AHORA), "09:00"));
    }

    @Test
    void noSePuedeAgendarEnElPasado() {
        final var e = entrada(LocalDate.of(2027, 1, 8));
        assertTrue(Disponibilidad.franjasLibres(e).isEmpty());
        assertEquals("No se pueden agendar citas en fechas pasadas.", motivo(e, "09:00"));
    }

    @Test
    void hayUnMaximoDeDiasDeAnticipacion() {
        // Hoy es martes 12 de enero: el día 90 es el lunes 12 de abril y el 91 el martes 13 (ambos laborables).
        final LocalDateTime ahora = LocalDateTime.of(2027, 1, 12, 7, 0);
        final LocalDate ultimo = LocalDate.of(2027, 4, 12);
        final LocalDate pasado = LocalDate.of(2027, 4, 13);
        assertEquals(ahora.toLocalDate().plusDays(90), ultimo);

        final var dentro = con(ultimo, cfg(30, 60), semanaLaboral(), false, List.of(), null, Set.of(), ahora);
        assertEquals("(disponible)", motivo(dentro, "09:00"));
        assertEquals(18, Disponibilidad.franjasLibres(dentro).size());

        final var fuera = con(pasado, cfg(30, 60), semanaLaboral(), false, List.of(), null, Set.of(), ahora);
        assertEquals("Solo se puede agendar con hasta 90 días de anticipación.", motivo(fuera, "09:00"));
        assertTrue(Disponibilidad.franjasLibres(fuera).isEmpty());
    }

    // ----------------------------------------------------------------------- antelación

    @Test
    void hoyNoSeOfrecenFranjasQueYaPasaronNiLasQueEstanDemasiadoCerca() {
        final LocalDateTime ahora = LocalDateTime.of(2027, 1, 11, 10, 0);
        final var e = con(LUNES, cfg(30, 60), semanaLaboral(), false, List.of(), null, Set.of(), ahora);
        final List<LocalTime> franjas = Disponibilidad.franjasLibres(e);
        assertEquals(LocalTime.of(11, 0), franjas.get(0));
        assertEquals("Esa hora ya pasó.", motivo(e, "10:00"));
        assertEquals("Esa hora ya pasó.", motivo(e, "09:00"));
        assertEquals("Debes agendar con al menos 1 hora de anticipación.", motivo(e, "10:30"));
        assertEquals("(disponible)", motivo(e, "11:00"));
    }

    @Test
    void laAntelacionMinimaSeEscribeEnMinutosOEnHoras() {
        final LocalDateTime ahora = LocalDateTime.of(2027, 1, 11, 10, 0);
        final var enMinutos = con(LUNES, cfg(30, 45), semanaLaboral(), false, List.of(), null, Set.of(), ahora);
        assertEquals("Debes agendar con al menos 45 minutos de anticipación.", motivo(enMinutos, "10:30"));
        final var dosHoras = con(LUNES, cfg(30, 120), semanaLaboral(), false, List.of(), null, Set.of(), ahora);
        assertEquals("Debes agendar con al menos 2 horas de anticipación.", motivo(dosHoras, "11:30"));
    }

    @Test
    void sinAntelacionSePuedeReservarLaFranjaDeAhoraMismo() {
        final LocalDateTime ahora = LocalDateTime.of(2027, 1, 11, 10, 0);
        final var e = con(LUNES, cfg(30, 0), semanaLaboral(), false, List.of(), null, Set.of(), ahora);
        assertEquals(LocalTime.of(10, 0), Disponibilidad.franjasLibres(e).get(0));
    }

    // ---------------------------------------------------------------------- hora solicitada

    @Test
    void unaHoraQueNoCaeEnLaCuadriculaSeRechaza() {
        final var e = entrada(MARTES);
        assertTrue(motivo(e, "08:10").contains("no corresponde a una franja"));
        assertTrue(motivo(e, "07:30").contains("no corresponde a una franja"));
        assertTrue(motivo(e, "17:00").contains("no corresponde a una franja"));
        assertTrue(motivo(e, "23:00").contains("no corresponde a una franja"));
    }

    @Test
    void losSegundosDeLaHoraSolicitadaSeIgnoran() {
        final Optional<String> r = Disponibilidad.motivoDeRechazo(entrada(MARTES), LocalTime.of(8, 0, 30));
        assertEquals(Optional.empty(), r);
    }

    @Test
    void laPrimeraRazonQueAplicaEsLaQueSeMuestra() {
        // Día cerrado, hora inválida y ocupada a la vez: gana el cierre.
        final var e = con(MARTES, cfg(30, 60), semanaLaboral(), false, List.of(), "Feriado", Set.of(LocalTime.of(9, 0)), AHORA);
        assertEquals("El centro está cerrado ese día (Feriado).", motivo(e, "08:10"));
    }
}
