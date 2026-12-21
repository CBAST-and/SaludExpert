package com.saludxpert.servicios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.db.AbstractDatabaseTest;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.CambiosDoctor;
import com.saludxpert.dominio.CambiosRecepcionista;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.Genero;
import com.saludxpert.dominio.Recepcionista;
import com.saludxpert.dominio.Telefono;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PersonalServicioTest extends AbstractDatabaseTest {

    private ContextoDePrueba ctx;
    private Sesion admin;
    private Sesion sesionAna;
    private Sesion sesionLuis;
    private Sesion sesionRita;
    private Doctor luis;
    private Doctor marta;
    private Recepcionista rita;

    @BeforeEach
    void prepararEscenario() {
        ctx = new ContextoDePrueba(jdbc);
        admin = ctx.sesionAdmin();
        ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        sesionAna = ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE);
        final var dl = ctx.registrarDoctorConCuenta(admin, "luis@doctor.saludxpert.com");
        luis = dl.perfil();
        sesionLuis = ctx.activar("luis@doctor.saludxpert.com", dl.passwordTemporal());
        marta = ctx.registrarDoctor(admin, "marta@doctor.saludxpert.com");
        final var r = ctx.registrarRecepcionista(admin, "rita@recepcionista.saludxpert.com");
        rita = r.perfil();
        sesionRita = ctx.activar("rita@recepcionista.saludxpert.com", r.passwordTemporal());
    }

    @Test
    void elAdministradorListaYBuscaAlPersonalIncluidosLosDesactivados() {
        ctx.cuentas.desactivar(admin, marta.usuarioId());
        final List<Doctor> todos = ctx.personal.doctores(admin);
        assertEquals(2, todos.size());
        assertTrue(todos.stream().anyMatch(d -> d.id() == marta.id() && !d.activo()));
        assertTrue(todos.stream().anyMatch(d -> d.id() == luis.id() && d.activo()));
        assertEquals("luis@doctor.saludxpert.com", todos.stream().filter(d -> d.id() == luis.id()).findFirst().orElseThrow().correo().valor());

        assertEquals(2, ctx.personal.buscarDoctores(admin, "gomez").size());
        assertEquals(0, ctx.personal.buscarDoctores(admin, "%").size());
        assertEquals(1, ctx.personal.recepcionistas(admin).size());
        assertEquals(1, ctx.personal.buscarRecepcionistas(admin, "mora").size());
        assertEquals(0, ctx.personal.buscarRecepcionistas(admin, "zzz").size());
    }

    @Test
    void elAdministradorEditaUnDoctorSinTocarCedulaNiCorreo() {
        final long pediatria = ctx.especialidades.buscarPorNombre("Pediatría").orElseThrow().id();
        final Doctor tras = ctx.personal.actualizarDoctor(admin, luis.id(), new CambiosDoctor("Luisa", "Núñez",
                Telefono.de("8297778888"), Genero.FEMENINO, LocalDate.of(1980, 1, 1), pediatria));
        assertEquals("Luisa Núñez", tras.nombreCompleto());
        assertEquals("Pediatría", tras.especialidad().nombre());
        assertEquals(LocalDate.of(1980, 1, 1), tras.fechaNacimiento());
        assertEquals(luis.cedula(), tras.cedula());
        assertEquals(luis.correo(), tras.correo());
        assertEquals(luis.usuarioId(), tras.usuarioId());
        assertTrue(ctx.auditoriaRepo.listarPorEntidad("doctores", luis.id()).stream()
                .anyMatch(l -> l.accion() == AccionAuditoria.EDITAR_PERSONAL && l.usuarioId() == admin.usuarioId()));
    }

    @Test
    void editarUnDoctorConDatosInvalidosNoCambiaNada() {
        assertEquals("La especialidad seleccionada no existe.", assertThrows(ValidacionException.class,
                () -> ctx.personal.actualizarDoctor(admin, luis.id(), new CambiosDoctor("Luis", "Gómez",
                        Telefono.de("8297778888"), Genero.MASCULINO, LocalDate.of(1985, 6, 15), 999_999))).getMessage());
        assertEquals("El doctor no existe.", assertThrows(ValidacionException.class,
                () -> ctx.personal.actualizarDoctor(admin, 999_999, new CambiosDoctor("Luis", "Gómez",
                        Telefono.de("8297778888"), Genero.MASCULINO, LocalDate.of(1985, 6, 15), luis.especialidad().id()))).getMessage());
        assertEquals(luis.nombre(), ctx.personal.doctores(admin).stream().filter(d -> d.id() == luis.id()).findFirst().orElseThrow().nombre());
    }

    @Test
    void elAdministradorEditaUnaRecepcionista() {
        final Recepcionista tras = ctx.personal.actualizarRecepcionista(admin, rita.id(),
                new CambiosRecepcionista("Rosa", "Peña", Telefono.de("8294445555"), Genero.FEMENINO, LocalDate.of(1992, 7, 20)));
        assertEquals("Rosa Peña", tras.nombreCompleto());
        assertEquals(LocalDate.of(1992, 7, 20), tras.fechaNacimiento());
        assertEquals(rita.cedula(), tras.cedula());
        assertEquals(rita.correo(), tras.correo());
        assertEquals("La recepcionista no existe.", assertThrows(ValidacionException.class,
                () -> ctx.personal.actualizarRecepcionista(admin, 999_999,
                        new CambiosRecepcionista("A", "B", Telefono.de("8294445555"), Genero.FEMENINO, null))).getMessage());
        assertTrue(ctx.auditoriaRepo.listarPorEntidad("recepcionistas", rita.id()).stream()
                .anyMatch(l -> l.accion() == AccionAuditoria.EDITAR_PERSONAL));
    }

    @Test
    void soloElAdministradorVeYEditaAlPersonal() {
        final CambiosDoctor cd = new CambiosDoctor("X", "Y", Telefono.de("8297778888"), Genero.MASCULINO, null,
                luis.especialidad().id());
        final CambiosRecepcionista cr = new CambiosRecepcionista("X", "Y", Telefono.de("8297778888"), Genero.FEMENINO, null);
        for (final Sesion intruso : List.of(sesionAna, sesionLuis, sesionRita)) {
            assertThrows(AccesoDenegadoException.class, () -> ctx.personal.doctores(intruso));
            assertThrows(AccesoDenegadoException.class, () -> ctx.personal.buscarDoctores(intruso, "Luis"));
            assertThrows(AccesoDenegadoException.class, () -> ctx.personal.recepcionistas(intruso));
            assertThrows(AccesoDenegadoException.class, () -> ctx.personal.buscarRecepcionistas(intruso, "Rita"));
            assertThrows(AccesoDenegadoException.class, () -> ctx.personal.actualizarDoctor(intruso, luis.id(), cd));
            assertThrows(AccesoDenegadoException.class, () -> ctx.personal.actualizarRecepcionista(intruso, rita.id(), cr));
        }
        assertFalse(ctx.personal.doctores(admin).isEmpty());
    }
}
