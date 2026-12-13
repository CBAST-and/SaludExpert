package com.saludxpert.servicios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.datos.Datos;
import com.saludxpert.db.AbstractDatabaseTest;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.Rol;
import com.saludxpert.dominio.Usuario;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CuentasServicioTest extends AbstractDatabaseTest {

    private ContextoDePrueba ctx;
    private Sesion admin;

    @BeforeEach
    void crearContexto() {
        ctx = new ContextoDePrueba(jdbc);
        admin = ctx.sesionAdmin();
    }

    private Usuario usuario(final String correo) {
        return ctx.usuarios.buscarPorCorreo(Correo.de(correo)).orElseThrow();
    }

    @Test
    void unaCuentaDesactivadaNoEntraYAlReactivarlaVuelveAEntrar() {
        final Paciente p = ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        ctx.cuentas.desactivar(admin, p.usuarioId());
        assertFalse(usuario("ana@correo.com").activo());
        assertThrows(CredencialesInvalidasException.class,
                () -> ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE));

        ctx.cuentas.reactivar(admin, p.usuarioId());
        assertEquals(Rol.PACIENTE, ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE).rol());
    }

    @Test
    void reactivarUnaCuentaTambienLevantaElBloqueo() {
        final Paciente p = ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        for (int i = 0; i < 5; i++) {
            assertThrows(CredencialesInvalidasException.class,
                    () -> ctx.autenticacion.iniciarSesion("ana@correo.com", "equivocada-1"));
        }
        ctx.cuentas.desactivar(admin, p.usuarioId());
        ctx.cuentas.reactivar(admin, p.usuarioId());
        assertEquals(Rol.PACIENTE, ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE).rol());
    }

    @Test
    void elAdministradorNoPuedeDesactivarseASiMismo() {
        assertThrows(ValidacionException.class, () -> ctx.cuentas.desactivar(admin, admin.usuarioId()));
        assertTrue(usuario("admin@saludxpert.com").activo());
    }

    @Test
    void siempreDebeQuedarAlMenosUnAdministradorActivo() {
        final Usuario segundo = ctx.usuarios.insertar(Datos.usuario("admin2@saludxpert.com", Rol.ADMIN));
        final Sesion sesionDelSegundo = new Sesion(segundo.id(), segundo.correo(), Rol.ADMIN, null, false,
                LocalDateTime.of(2027, 1, 10, 10, 0));

        ctx.cuentas.desactivar(admin, segundo.id());
        assertEquals(1, ctx.usuarios.contarActivosPorRol(Rol.ADMIN));

        final ValidacionException e = assertThrows(ValidacionException.class,
                () -> ctx.cuentas.desactivar(sesionDelSegundo, admin.usuarioId()));
        assertTrue(e.getMessage().contains("administrador"));
        assertTrue(usuario("admin@saludxpert.com").activo());
    }

    @Test
    void restablecerLaContrasenaDaUnaTemporalYObligaACambiarla() {
        final Paciente p = ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        final String temporal = ctx.cuentas.restablecerPassword(admin, p.usuarioId());
        assertThrows(CredencialesInvalidasException.class,
                () -> ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE));
        final Sesion entrada = ctx.autenticacion.iniciarSesion("ana@correo.com", temporal);
        assertTrue(entrada.debeCambiarPassword());
        assertTrue(ctx.auditoriaRepo.listarPorEntidad("usuarios", p.usuarioId()).stream()
                .anyMatch(l -> l.accion() == AccionAuditoria.RESTABLECER_PASSWORD));
        assertTrue(ctx.auditoriaRepo.listarRecientes(50).stream()
                .noneMatch(l -> String.valueOf(l.detalle()).contains(temporal)));
    }

    @Test
    void noSePuedeRestablecerLaPropiaContrasena() {
        assertThrows(ValidacionException.class, () -> ctx.cuentas.restablecerPassword(admin, admin.usuarioId()));
    }

    @Test
    void unaCuentaInexistenteSeRechaza() {
        assertThrows(ValidacionException.class, () -> ctx.cuentas.desactivar(admin, 999_999));
        assertThrows(ValidacionException.class, () -> ctx.cuentas.reactivar(admin, 999_999));
        assertThrows(ValidacionException.class, () -> ctx.cuentas.restablecerPassword(admin, 999_999));
    }

    @Test
    void soloElAdministradorPuedeAdministrarCuentas() {
        final Paciente p = ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        final Sesion paciente = ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE);
        final Doctor d = ctx.registrarDoctor(admin, "luis@doctor.saludxpert.com");

        assertThrows(AccesoDenegadoException.class, () -> ctx.cuentas.desactivar(paciente, d.usuarioId()));
        assertThrows(AccesoDenegadoException.class, () -> ctx.cuentas.reactivar(paciente, d.usuarioId()));
        assertThrows(AccesoDenegadoException.class, () -> ctx.cuentas.restablecerPassword(paciente, d.usuarioId()));
        assertTrue(usuario("luis@doctor.saludxpert.com").activo());
        assertEquals(p.usuarioId(), paciente.usuarioId());
    }

    @Test
    void desactivarUnDoctorAvisaCuantasCitasPendientesQuedanSinAtender() {
        final Doctor luis = ctx.registrarDoctor(admin, "luis@doctor.saludxpert.com");
        final Paciente ana = ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        final java.time.LocalDate hoy = java.time.LocalDate.of(2027, 1, 10);
        ctx.citas.insertar(new com.saludxpert.dominio.NuevaCita(ana.id(), luis.id(), hoy.plusDays(2), java.time.LocalTime.of(9, 0), "A"));
        ctx.citas.insertar(new com.saludxpert.dominio.NuevaCita(ana.id(), luis.id(), hoy.plusDays(3), java.time.LocalTime.of(9, 0), "B"));
        ctx.citas.insertar(new com.saludxpert.dominio.NuevaCita(ana.id(), luis.id(), hoy.minusDays(5), java.time.LocalTime.of(9, 0), "ya pasó"));
        final var cancelada = ctx.citas.insertar(new com.saludxpert.dominio.NuevaCita(ana.id(), luis.id(), hoy.plusDays(4), java.time.LocalTime.of(9, 0), "C"));
        ctx.citas.cambiarEstado(cancelada.id(), com.saludxpert.dominio.EstadoCita.PENDIENTE, com.saludxpert.dominio.EstadoCita.CANCELADA, "x");

        assertEquals(2, ctx.cuentas.desactivar(admin, luis.usuarioId()));
        assertFalse(usuario("luis@doctor.saludxpert.com").activo());
    }

    @Test
    void desactivarCualquierOtraCuentaDevuelveCero() {
        final Doctor sinCitas = ctx.registrarDoctor(admin, "marta@doctor.saludxpert.com");
        final Paciente ana = ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        final var rita = ctx.registrarRecepcionista(admin, "rita@recepcionista.saludxpert.com");
        assertEquals(0, ctx.cuentas.desactivar(admin, sinCitas.usuarioId()));
        assertEquals(0, ctx.cuentas.desactivar(admin, ana.usuarioId()));
        assertEquals(0, ctx.cuentas.desactivar(admin, rita.cuenta().id()));
    }
}
