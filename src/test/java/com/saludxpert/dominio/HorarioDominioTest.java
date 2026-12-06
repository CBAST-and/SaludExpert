package com.saludxpert.dominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Tramos horarios, configuración del centro y estados de cita. */
class HorarioDominioTest {

    private static TramoHorario tramo(final DayOfWeek dia, final String desde, final String hasta) {
        return new TramoHorario(dia, LocalTime.parse(desde), LocalTime.parse(hasta));
    }

    // ------------------------------------------------------------------------ TramoHorario

    @Test
    void unTramoExigeInicioAnteriorAlFin() {
        assertThrows(ValidacionException.class, () -> tramo(DayOfWeek.MONDAY, "10:00", "09:00"));
        assertThrows(ValidacionException.class, () -> tramo(DayOfWeek.MONDAY, "10:00", "10:00"));
        assertThrows(ValidacionException.class, () -> tramo(DayOfWeek.MONDAY, "10:00:20", "10:00:50"));
        assertThrows(NullPointerException.class, () -> new TramoHorario(null, LocalTime.NOON, LocalTime.MAX));
    }

    @Test
    void unTramoIgnoraLosSegundos() {
        final TramoHorario t = new TramoHorario(DayOfWeek.MONDAY, LocalTime.of(8, 0, 45), LocalTime.of(9, 30, 10));
        assertEquals(LocalTime.of(8, 0), t.desde());
        assertEquals(LocalTime.of(9, 30), t.hasta());
        assertEquals(90, t.minutos());
    }

    @Test
    void tramosAdyacentesNoSeSolapanPeroLosQueSeCruzanSi() {
        final TramoHorario manana = tramo(DayOfWeek.MONDAY, "08:00", "12:00");
        assertFalse(manana.solapaCon(tramo(DayOfWeek.MONDAY, "12:00", "17:00")));
        assertTrue(manana.solapaCon(tramo(DayOfWeek.MONDAY, "11:59", "17:00")));
        assertTrue(manana.solapaCon(tramo(DayOfWeek.MONDAY, "09:00", "10:00")));
        assertFalse(manana.solapaCon(tramo(DayOfWeek.TUESDAY, "08:00", "12:00")));
    }

    @Test
    void unTramoContieneAOtroSoloSiEstaEntero() {
        final TramoHorario centro = tramo(DayOfWeek.MONDAY, "08:00", "17:00");
        assertTrue(centro.contiene(tramo(DayOfWeek.MONDAY, "08:00", "17:00")));
        assertTrue(centro.contiene(tramo(DayOfWeek.MONDAY, "09:00", "12:00")));
        assertFalse(centro.contiene(tramo(DayOfWeek.MONDAY, "07:30", "12:00")));
        assertFalse(centro.contiene(tramo(DayOfWeek.MONDAY, "16:00", "17:30")));
        assertFalse(centro.contiene(tramo(DayOfWeek.TUESDAY, "09:00", "12:00")));
    }

    @Test
    void laInterseccionEsLaParteComun() {
        final TramoHorario a = tramo(DayOfWeek.MONDAY, "08:00", "12:00");
        assertEquals(Optional.of(tramo(DayOfWeek.MONDAY, "10:00", "12:00")),
                a.interseccion(tramo(DayOfWeek.MONDAY, "10:00", "15:00")));
        assertEquals(Optional.of(tramo(DayOfWeek.MONDAY, "08:00", "09:00")),
                a.interseccion(tramo(DayOfWeek.MONDAY, "06:00", "09:00")));
        assertEquals(Optional.empty(), a.interseccion(tramo(DayOfWeek.MONDAY, "12:00", "15:00")));
        assertEquals(Optional.empty(), a.interseccion(tramo(DayOfWeek.TUESDAY, "08:00", "12:00")));
    }

    @Test
    void diaCerradoExigeMotivo() {
        assertThrows(ValidacionException.class, () -> new DiaCerrado(java.time.LocalDate.of(2027, 1, 1), "  "));
        assertEquals("Año Nuevo", new DiaCerrado(java.time.LocalDate.of(2027, 1, 1), " Año Nuevo ").motivo());
    }

    // ----------------------------------------------------------------- ConfiguracionCentro

    private static ConfiguracionCentro config(final int franja, final int antelacion, final int dias, final int horas,
            final int maxPendientes) {
        return new ConfiguracionCentro("Clínica", franja, antelacion, dias, horas, maxPendientes, ZoneId.of("UTC"));
    }

    @Test
    void laConfiguracionAceptaSusLimites() {
        config(5, 0, 1, 0, 1);
        config(240, 10_080, 730, 720, 50);
    }

    @Test
    void laConfiguracionRechazaValoresFueraDeRango() {
        assertThrows(ValidacionException.class, () -> config(4, 60, 90, 2, 3));
        assertThrows(ValidacionException.class, () -> config(241, 60, 90, 2, 3));
        assertThrows(ValidacionException.class, () -> config(30, -1, 90, 2, 3));
        assertThrows(ValidacionException.class, () -> config(30, 10_081, 90, 2, 3));
        assertThrows(ValidacionException.class, () -> config(30, 60, 0, 2, 3));
        assertThrows(ValidacionException.class, () -> config(30, 60, 731, 2, 3));
        assertThrows(ValidacionException.class, () -> config(30, 60, 90, -1, 3));
        assertThrows(ValidacionException.class, () -> config(30, 60, 90, 721, 3));
        assertThrows(ValidacionException.class, () -> config(30, 60, 90, 2, 0));
        assertThrows(ValidacionException.class, () -> config(30, 60, 90, 2, 51));
        assertThrows(ValidacionException.class, () -> new ConfiguracionCentro("  ", 30, 60, 90, 2, 3, ZoneId.of("UTC")));
        assertThrows(NullPointerException.class, () -> new ConfiguracionCentro("X", 30, 60, 90, 2, 3, null));
    }

    @Test
    void laZonaHorariaSeInterpretaOSeRechazaConUnMensaje() {
        assertEquals(ZoneId.of("America/Santo_Domingo"), ConfiguracionCentro.zona(" America/Santo_Domingo "));
        assertThrows(ValidacionException.class, () -> ConfiguracionCentro.zona("Marte/Olympus"));
        assertThrows(ValidacionException.class, () -> ConfiguracionCentro.zona(""));
        assertThrows(ValidacionException.class, () -> ConfiguracionCentro.zona(null));
    }

    // ------------------------------------------------------------------------- EstadoCita

    @Test
    void soloSePermitenLasTransicionesDeEstadoDefinidas() {
        for (final EstadoCita desde : EstadoCita.values()) {
            for (final EstadoCita hasta : EstadoCita.values()) {
                final boolean esperado = (desde == EstadoCita.PENDIENTE
                        && (hasta == EstadoCita.EN_CURSO || hasta == EstadoCita.CANCELADA))
                        || (desde == EstadoCita.EN_CURSO && hasta == EstadoCita.FINALIZADA);
                assertEquals(esperado, desde.puedePasarA(hasta), desde + " -> " + hasta);
            }
        }
    }

    @Test
    void finalizadaYCanceladaSonDefinitivas() {
        for (final EstadoCita destino : EstadoCita.values()) {
            assertFalse(EstadoCita.FINALIZADA.puedePasarA(destino));
            assertFalse(EstadoCita.CANCELADA.puedePasarA(destino));
        }
    }

    @Test
    void elNombreDeUnDiaSaleEnEspanol() {
        assertEquals("lunes", Disponibilidad.nombre(DayOfWeek.MONDAY));
        assertEquals("sábado", Disponibilidad.nombre(DayOfWeek.SATURDAY));
        assertEquals(List.of("lunes", "martes", "miércoles", "jueves", "viernes", "sábado", "domingo"),
                java.util.Arrays.stream(DayOfWeek.values()).map(Disponibilidad::nombre).toList());
    }
}
