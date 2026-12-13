package com.saludxpert.servicios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.datos.Datos;
import com.saludxpert.db.AbstractDatabaseTest;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PacienteServicioTest extends AbstractDatabaseTest {

    private ContextoDePrueba ctx;
    private Sesion admin;
    private Sesion sesionRita;
    private Paciente ana;
    private Paciente beto;

    @BeforeEach
    void prepararEscenario() {
        ctx = new ContextoDePrueba(jdbc);
        admin = ctx.sesionAdmin();
        ana = ctx.registro.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE, Datos.pacienteCompleto("00112345678"));
        beto = ctx.registro.registrarPaciente("beto@correo.com", ContextoDePrueba.CLAVE, Datos.pacienteMinimo("00198765432"));
        final var r = ctx.registrarRecepcionista(admin, "rita@recepcionista.saludxpert.com");
        sesionRita = ctx.activar("rita@recepcionista.saludxpert.com", r.passwordTemporal());
    }

    @Test
    void recepcionBuscaPorNombreOPorCedulaYSoloVeDatosBasicos() {
        final List<DatosBasicos> porNombre = ctx.pacienteServicio.buscar(sesionRita, "perez");
        assertEquals(1, porNombre.size());
        assertEquals(ana.id(), porNombre.get(0).id());
        assertEquals("Ana", porNombre.get(0).nombre());
        assertEquals("ARS Semma", porNombre.get(0).nombreSeguro());

        assertEquals(beto.id(), ctx.pacienteServicio.buscar(sesionRita, "98765432").get(0).id());
        assertEquals(ana.id(), ctx.pacienteServicio.buscar(sesionRita, "001-1234567-8").get(0).id());
        assertTrue(ctx.pacienteServicio.buscar(sesionRita, "nadie").isEmpty());
    }

    @Test
    void laBusquedaExigeUnTextoMinimoParaNoVolcarLaListaCompleta() {
        for (final String corto : new String[] {null, "", " ", "a", " b "}) {
            assertThrows(ValidacionException.class, () -> ctx.pacienteServicio.buscar(sesionRita, corto),
                    "Debía rechazar: '" + corto + "'");
        }
        assertThrows(ValidacionException.class, () -> ctx.pacienteServicio.buscar(sesionRita, "%"));
    }

    @Test
    void laBusquedaDevuelveComoMaximoCincuentaResultados() {
        for (int i = 0; i < 52; i++) {
            ctx.registrarPaciente("extra" + i + "@correo.com", ContextoDePrueba.CLAVE);
        }
        assertEquals(PacienteServicio.LIMITE_RESULTADOS, ctx.pacienteServicio.buscar(sesionRita, "Ana").size());
    }

    @Test
    void soloRecepcionPuedeBuscarPacientes() {
        final Sesion sesionAna = ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE);
        final var d = ctx.registrarDoctorConCuenta(admin, "luis@doctor.saludxpert.com");
        final Sesion sesionLuis = ctx.activar("luis@doctor.saludxpert.com", d.passwordTemporal());
        for (final Sesion intruso : List.of(sesionAna, sesionLuis, admin)) {
            assertThrows(AccesoDenegadoException.class, () -> ctx.pacienteServicio.buscar(intruso, "Ana"));
        }
    }

    @Test
    void conUnaContrasenaTemporalRecepcionNoPuedeBuscar() {
        final var r = ctx.registrarRecepcionista(admin, "otra@recepcionista.saludxpert.com");
        final Sesion temporal = ctx.autenticacion.iniciarSesion("otra@recepcionista.saludxpert.com", r.passwordTemporal());
        assertThrows(AccesoDenegadoException.class, () -> ctx.pacienteServicio.buscar(temporal, "Ana"));
    }
}
