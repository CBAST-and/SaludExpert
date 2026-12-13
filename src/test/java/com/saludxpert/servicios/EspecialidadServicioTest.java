package com.saludxpert.servicios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.db.AbstractDatabaseTest;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.Especialidad;
import com.saludxpert.dominio.NuevaEspecialidad;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EspecialidadServicioTest extends AbstractDatabaseTest {

    private ContextoDePrueba ctx;
    private Sesion admin;
    private Sesion sesionAna;
    private Sesion sesionLuis;
    private Sesion sesionRita;
    private Doctor luis;

    @BeforeEach
    void prepararEscenario() {
        ctx = new ContextoDePrueba(jdbc);
        admin = ctx.sesionAdmin();
        ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        sesionAna = ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE);
        final var d = ctx.registrarDoctorConCuenta(admin, "luis@doctor.saludxpert.com");
        luis = d.perfil();
        sesionLuis = ctx.activar("luis@doctor.saludxpert.com", d.passwordTemporal());
        final var r = ctx.registrarRecepcionista(admin, "rita@recepcionista.saludxpert.com");
        sesionRita = ctx.activar("rita@recepcionista.saludxpert.com", r.passwordTemporal());
    }

    private static String mensaje(final Runnable accion) {
        return assertThrows(ValidacionException.class, accion::run).getMessage();
    }

    @Test
    void elAdministradorCreaUnaEspecialidadYApareceEnElDirectorio() {
        final Especialidad e = ctx.especialidadServicio.crear(admin, new NuevaEspecialidad("  Alergología ", "Alergias"));
        assertEquals("Alergología", e.nombre());
        assertEquals("Alergias", e.descripcion());
        assertEquals(11, ctx.directorio.especialidades(sesionAna).size());
        assertTrue(ctx.auditoriaRepo.listarPorEntidad("especialidades", e.id()).stream()
                .anyMatch(l -> l.accion() == AccionAuditoria.CAMBIO_ESPECIALIDADES && "creada".equals(l.detalle())));
    }

    @Test
    void noSePuedeCrearUnaEspecialidadRepetidaNiSinNombre() {
        assertTrue(mensaje(() -> ctx.especialidadServicio.crear(admin, new NuevaEspecialidad("pediatria", null)))
                .contains("Ya existe"));
        assertThrows(ValidacionException.class, () -> new NuevaEspecialidad(" ", null));
        assertEquals(10, ctx.directorio.especialidades(sesionAna).size());
    }

    @Test
    void sePuedeEditarUnaEspecialidadPeroNoPonerleElNombreDeOtra() {
        final Especialidad pediatria = ctx.especialidades.buscarPorNombre("Pediatría").orElseThrow();
        final Especialidad editada = ctx.especialidadServicio.editar(admin, pediatria.id(),
                new NuevaEspecialidad("Pediatría general", null));
        assertEquals("Pediatría general", editada.nombre());
        assertNull(editada.descripcion());
        assertTrue(mensaje(() -> ctx.especialidadServicio.editar(admin, pediatria.id(), new NuevaEspecialidad("Cardiología", null)))
                .contains("Ya existe"));
        assertEquals("Pediatría general", ctx.especialidades.buscarPorId(pediatria.id()).orElseThrow().nombre());
        assertTrue(mensaje(() -> ctx.especialidadServicio.editar(admin, 999_999, new NuevaEspecialidad("X", null)))
                .contains("no existe"));
    }

    @Test
    void sePuedeEditarConElMismoNombreSiSoloCambiaLaDescripcion() {
        final Especialidad pediatria = ctx.especialidades.buscarPorNombre("Pediatría").orElseThrow();
        final Especialidad editada = ctx.especialidadServicio.editar(admin, pediatria.id(),
                new NuevaEspecialidad("Pediatría", "Niños"));
        assertEquals("Niños", editada.descripcion());
    }

    @Test
    void unaEspecialidadSinDoctoresSeEliminaYUnaEnUsoNo() {
        final Especialidad nueva = ctx.especialidadServicio.crear(admin, new NuevaEspecialidad("Alergología", null));
        ctx.especialidadServicio.eliminar(admin, nueva.id());
        assertEquals(10, ctx.directorio.especialidades(sesionAna).size());
        assertTrue(mensaje(() -> ctx.especialidadServicio.eliminar(admin, nueva.id())).contains("no existe"));

        final String m = mensaje(() -> ctx.especialidadServicio.eliminar(admin, luis.especialidad().id()));
        assertTrue(m.contains("1 doctor"));
        assertTrue(ctx.especialidades.buscarPorId(luis.especialidad().id()).isPresent());
    }

    @Test
    void soloElAdministradorGestionaEspecialidades() {
        final Especialidad pediatria = ctx.especialidades.buscarPorNombre("Pediatría").orElseThrow();
        for (final Sesion intruso : List.of(sesionAna, sesionLuis, sesionRita)) {
            assertThrows(AccesoDenegadoException.class,
                    () -> ctx.especialidadServicio.crear(intruso, new NuevaEspecialidad("Nueva", null)));
            assertThrows(AccesoDenegadoException.class,
                    () -> ctx.especialidadServicio.editar(intruso, pediatria.id(), new NuevaEspecialidad("Otra", null)));
            assertThrows(AccesoDenegadoException.class, () -> ctx.especialidadServicio.eliminar(intruso, pediatria.id()));
        }
        assertEquals(10, ctx.directorio.especialidades(admin).size());
    }
}
