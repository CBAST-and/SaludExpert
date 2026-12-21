package com.saludxpert.dominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/** Datos editables, especialidades, y que las reglas compartidas sean las mismas en registro y edición. */
class CambiosDominioTest {

    private static final Telefono TELEFONO = Telefono.de("8095551234");

    private static CambiosPerfilPaciente perfil(final Integer estatura, final BigDecimal peso, final String seguro,
            final String direccion, final String enfermedades) {
        return new CambiosPerfilPaciente(TELEFONO, estatura, peso, TipoSangre.O_POSITIVO, seguro, direccion,
                enfermedades, null);
    }

    private static NuevoPaciente nuevo(final Integer estatura, final BigDecimal peso, final String seguro,
            final String direccion, final String enfermedades) {
        return new NuevoPaciente("Ana", "Pérez", Cedula.de("00112345678"), TELEFONO, Genero.FEMENINO,
                LocalDate.of(1990, 5, 17), estatura, peso, TipoSangre.O_POSITIVO, seguro, direccion, enfermedades, null);
    }

    // ------------------------------------------------------------------- perfil del paciente

    @Test
    void elPerfilEditableSeNormalizaComoElRegistro() {
        final CambiosPerfilPaciente c = new CambiosPerfilPaciente(TELEFONO, 170, new BigDecimal("150.555"), null,
                "  ARS  ", "   ", "  Asma ", null);
        assertEquals(new BigDecimal("150.56"), c.pesoLb());
        assertEquals("ARS", c.nombreSeguro());
        assertNull(c.direccion());
        assertEquals("Asma", c.enfermedades());
        assertNull(c.tipoSangre());
    }

    @Test
    void elPerfilEditableRechazaDatosFueraDeRango() {
        assertThrows(NullPointerException.class, () -> new CambiosPerfilPaciente(null, 170, null, null, null, null, null, null));
        assertThrows(ValidacionException.class, () -> perfil(29, null, null, null, null));
        assertThrows(ValidacionException.class, () -> perfil(261, null, null, null, null));
        assertThrows(ValidacionException.class, () -> perfil(170, new BigDecimal("0.5"), null, null, null));
        assertThrows(ValidacionException.class, () -> perfil(170, new BigDecimal("700.01"), null, null, null));
        assertThrows(ValidacionException.class, () -> perfil(170, null, "s".repeat(101), null, null));
        assertThrows(ValidacionException.class, () -> perfil(170, null, null, "d".repeat(256), null));
        assertThrows(ValidacionException.class, () -> perfil(170, null, null, null, "e".repeat(5001)));
        perfil(null, null, null, null, null);
    }

    @Test
    void registroYEdicionAplicanExactamenteLasMismasReglasDeSalud() {
        final Object[][] casos = {
            {29, null}, {261, null}, {30, null}, {260, null},
            {null, new BigDecimal("0.99")}, {null, new BigDecimal("1")}, {null, new BigDecimal("700")},
            {null, new BigDecimal("700.01")},
        };
        for (final Object[] caso : casos) {
            final Integer estatura = (Integer) caso[0];
            final BigDecimal peso = (BigDecimal) caso[1];
            final boolean registro = acepta(() -> nuevo(estatura, peso, null, null, null));
            final boolean edicion = acepta(() -> perfil(estatura, peso, null, null, null));
            assertEquals(registro, edicion, "Registro y edición no coinciden para " + estatura + " / " + peso);
        }
    }

    private static boolean acepta(final Runnable creacion) {
        try {
            creacion.run();
            return true;
        } catch (ValidacionException e) {
            return false;
        }
    }

    // ----------------------------------------------------------------------- especialidad

    @Test
    void unaEspecialidadExigeNombreYRecortaLosTextos() {
        assertThrows(ValidacionException.class, () -> new NuevaEspecialidad("  ", null));
        assertThrows(ValidacionException.class, () -> new NuevaEspecialidad(null, null));
        assertThrows(ValidacionException.class, () -> new NuevaEspecialidad("n".repeat(101), null));
        assertThrows(ValidacionException.class, () -> new NuevaEspecialidad("Alergología", "d".repeat(501)));
        final NuevaEspecialidad e = new NuevaEspecialidad("  Alergología ", "   ");
        assertEquals("Alergología", e.nombre());
        assertNull(e.descripcion());
    }

    // ------------------------------------------------------------------------- personal

    @Test
    void losCambiosDelPersonalValidanNombreYFechaDeNacimiento() {
        final LocalDate nacimiento = LocalDate.of(1985, 6, 15);
        assertThrows(ValidacionException.class, () -> new CambiosDoctor(" ", "Gómez", TELEFONO, Genero.MASCULINO, nacimiento, 1));
        assertThrows(ValidacionException.class, () -> new CambiosDoctor("Luis", "Gómez", TELEFONO, Genero.MASCULINO, LocalDate.now().minusYears(17), 1));
        assertThrows(ValidacionException.class, () -> new CambiosDoctor("Luis", "Gómez", TELEFONO, Genero.MASCULINO, LocalDate.now().minusYears(121), 1));
        assertThrows(NullPointerException.class, () -> new CambiosDoctor("Luis", "Gómez", null, Genero.MASCULINO, nacimiento, 1));
        assertThrows(NullPointerException.class, () -> new CambiosDoctor("Luis", "Gómez", TELEFONO, null, nacimiento, 1));
        assertEquals("Luis", new CambiosDoctor(" Luis ", "Gómez", TELEFONO, Genero.MASCULINO, null, 1).nombre());

        assertThrows(ValidacionException.class, () -> new CambiosRecepcionista("", "Mora", TELEFONO, Genero.FEMENINO, nacimiento));
        assertThrows(ValidacionException.class, () -> new CambiosRecepcionista("Rita", "Mora", TELEFONO, Genero.FEMENINO, LocalDate.now().minusYears(17)));
        assertThrows(NullPointerException.class, () -> new CambiosRecepcionista("Rita", "Mora", null, Genero.FEMENINO, nacimiento));
        assertEquals("Mora", new CambiosRecepcionista("Rita", " Mora ", TELEFONO, Genero.FEMENINO, LocalDate.now().minusYears(18)).apellidos());
    }
}
