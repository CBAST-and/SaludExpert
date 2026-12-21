package com.saludxpert.dominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class NuevosRegistrosTest {

    private static NuevoPaciente paciente(final String nombre, final LocalDate nacimiento, final Integer estatura,
            final BigDecimal peso, final String seguro) {
        return new NuevoPaciente(nombre, "Pérez", Cedula.de("00112345678"), Telefono.de("8095551234"),
                Genero.FEMENINO, nacimiento, estatura, peso, TipoSangre.O_POSITIVO, seguro, null, null, null);
    }

    private static final LocalDate NACIMIENTO = LocalDate.of(1990, 5, 17);

    @Test
    void pacienteValidoSeRecortaYNormaliza() {
        final NuevoPaciente p = paciente("  Ana  ", NACIMIENTO, 170, new BigDecimal("150.555"), "  ARS Semma ");
        assertEquals("Ana", p.nombre());
        assertEquals("ARS Semma", p.nombreSeguro());
        assertEquals(new BigDecimal("150.56"), p.pesoLb());
    }

    @Test
    void camposOpcionalesVaciosSeConviertenEnNull() {
        final NuevoPaciente p = paciente("Ana", NACIMIENTO, null, null, "   ");
        assertNull(p.nombreSeguro());
        assertNull(p.estaturaCm());
        assertNull(p.pesoLb());
    }

    @Test
    void pacienteRechazaNombreVacio() {
        assertThrows(ValidacionException.class, () -> paciente("   ", NACIMIENTO, 170, null, null));
        assertThrows(ValidacionException.class, () -> paciente(null, NACIMIENTO, 170, null, null));
    }

    @Test
    void pacienteRechazaFechasDeNacimientoInvalidas() {
        assertThrows(ValidacionException.class, () -> paciente("Ana", LocalDate.now().plusDays(1), 170, null, null));
        assertThrows(ValidacionException.class, () -> paciente("Ana", LocalDate.of(1899, 12, 31), 170, null, null));
        assertThrows(ValidacionException.class, () -> paciente("Ana", null, 170, null, null));
    }

    @Test
    void pacienteRechazaEstaturaYPesoFueraDeRango() {
        assertThrows(ValidacionException.class, () -> paciente("Ana", NACIMIENTO, 29, null, null));
        assertThrows(ValidacionException.class, () -> paciente("Ana", NACIMIENTO, 261, null, null));
        assertThrows(ValidacionException.class, () -> paciente("Ana", NACIMIENTO, 170, new BigDecimal("0.5"), null));
        assertThrows(ValidacionException.class, () -> paciente("Ana", NACIMIENTO, 170, new BigDecimal("700.01"), null));
        paciente("Ana", NACIMIENTO, 30, BigDecimal.ONE, null);
        paciente("Ana", NACIMIENTO, 260, new BigDecimal("700"), null);
    }

    @Test
    void pacienteRechazaTextoDemasiadoLargo() {
        assertThrows(ValidacionException.class, () -> paciente("a".repeat(101), NACIMIENTO, 170, null, null));
        assertThrows(ValidacionException.class, () -> paciente("Ana", NACIMIENTO, 170, null, "s".repeat(101)));
    }

    @Test
    void edadSeCalculaConLaFechaIndicada() {
        final Paciente p = new Paciente(1, 1, "Ana", "Pérez", Cedula.de("00112345678"), Telefono.de("8095551234"),
                Genero.FEMENINO, NACIMIENTO, null, null, null, null, null, null, null, null);
        assertEquals(36, p.edad(LocalDate.of(2026, 12, 4)));
        assertEquals(35, p.edad(LocalDate.of(2026, 5, 16)));
        assertEquals("Ana Pérez", p.nombreCompleto());
    }

    @Test
    void doctorYRecepcionistaValidanFechaDeNacimientoYNombre() {
        final Cedula cedula = Cedula.de("00212345678");
        final Telefono telefono = Telefono.de("8091112222");
        assertThrows(ValidacionException.class,
                () -> new NuevoDoctor(" ", "Gómez", cedula, telefono, Genero.MASCULINO, LocalDate.of(1985, 6, 15), 1));
        assertThrows(ValidacionException.class,
                () -> new NuevoDoctor("Luis", "Gómez", cedula, telefono, Genero.MASCULINO, LocalDate.now().minusYears(17), 1));
        assertThrows(ValidacionException.class,
                () -> new NuevoDoctor("Luis", "Gómez", cedula, telefono, Genero.MASCULINO, LocalDate.now().plusDays(1), 1));
        assertThrows(ValidacionException.class,
                () -> new NuevaRecepcionista("Rita", "Mora", cedula, telefono, Genero.FEMENINO, LocalDate.now().minusYears(121)));
        new NuevoDoctor("Luis", "Gómez", cedula, telefono, Genero.MASCULINO, null, 1);
        new NuevaRecepcionista("Rita", "Mora", cedula, telefono, Genero.FEMENINO, LocalDate.now().minusYears(18));
    }

    @Test
    void citaExigeMotivoYRecortaEspacios() {
        final LocalDate fecha = LocalDate.of(2027, 1, 15);
        assertThrows(ValidacionException.class, () -> new NuevaCita(1, 1, fecha, LocalTime.of(10, 0), "  "));
        assertThrows(ValidacionException.class, () -> new NuevaCita(1, 1, fecha, LocalTime.of(10, 0), "m".repeat(501)));
        assertEquals("Control", new NuevaCita(1, 1, fecha, LocalTime.of(10, 0), "  Control ").motivo());
    }

    @Test
    void consultaExigeNotasYRecortaEspacios() {
        assertThrows(ValidacionException.class, () -> new NuevaConsulta(null, null));
        assertThrows(ValidacionException.class, () -> new NuevaConsulta("  ", null));
        assertThrows(ValidacionException.class, () -> new NuevaConsulta("n".repeat(4001), null));
        assertThrows(ValidacionException.class, () -> new NuevaConsulta("Notas", "i".repeat(4001)));
        final NuevaConsulta consulta = new NuevaConsulta("  Dolor de cabeza ", "   ");
        assertEquals("Dolor de cabeza", consulta.notas());
        assertNull(consulta.indicaciones());
    }

    @Test
    void esperaRecortaLaNotaYLaHaceOpcional() {
        assertThrows(ValidacionException.class, () -> new NuevaEspera(1, 1, null, "n".repeat(501)));
        assertEquals("Llamar después de las 5", new NuevaEspera(1, 1, null, "  Llamar después de las 5  ").nota());
        assertNull(new NuevaEspera(1, 1, null, "   ").nota());
    }
}
