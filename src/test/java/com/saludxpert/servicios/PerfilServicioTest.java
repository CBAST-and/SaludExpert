package com.saludxpert.servicios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.datos.Datos;
import com.saludxpert.db.AbstractDatabaseTest;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.CambiosPerfilPaciente;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.Recepcionista;
import com.saludxpert.dominio.Telefono;
import com.saludxpert.dominio.TipoSangre;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PerfilServicioTest extends AbstractDatabaseTest {

    private ContextoDePrueba ctx;
    private Sesion admin;
    private Sesion sesionAna;
    private Sesion sesionLuis;
    private Sesion sesionRita;
    private Paciente ana;
    private Paciente beto;
    private Doctor luis;
    private Recepcionista rita;

    @BeforeEach
    void prepararEscenario() {
        ctx = new ContextoDePrueba(jdbc);
        admin = ctx.sesionAdmin();
        ana = ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        beto = ctx.registro.registrarPaciente("beto@correo.com", ContextoDePrueba.CLAVE, Datos.pacienteMinimo(ctx.cedulaNueva()));
        sesionAna = ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE);
        final var dl = ctx.registrarDoctorConCuenta(admin, "luis@doctor.saludxpert.com");
        luis = dl.perfil();
        sesionLuis = ctx.activar("luis@doctor.saludxpert.com", dl.passwordTemporal());
        final var r = ctx.registrarRecepcionista(admin, "rita@recepcionista.saludxpert.com");
        rita = r.perfil();
        sesionRita = ctx.activar("rita@recepcionista.saludxpert.com", r.passwordTemporal());
    }

    @Test
    void elPacienteActualizaSuPerfilSinTocarSuIdentidadNiElDeOtros() {
        final Paciente tras = ctx.perfil.actualizarPerfilPaciente(sesionAna, new CambiosPerfilPaciente(
                Telefono.de("8296667777"), 172, new BigDecimal("140.255"), TipoSangre.B_POSITIVO, "Senasa",
                "Calle Nueva #1", "Asma", null));
        assertEquals("8296667777", tras.telefono().valor());
        assertEquals(172, tras.estaturaCm());
        assertEquals(new BigDecimal("140.26"), tras.pesoLb());
        assertEquals(TipoSangre.B_POSITIVO, tras.tipoSangre());
        assertEquals("Asma", tras.enfermedades());
        assertNull(tras.antecedentes());
        assertEquals(ana.nombre(), tras.nombre());
        assertEquals(ana.cedula(), tras.cedula());
        assertEquals(ana.fechaNacimiento(), tras.fechaNacimiento());

        final Paciente deBeto = ctx.pacientes.buscarPorId(beto.id()).orElseThrow();
        assertEquals(beto.telefono(), deBeto.telefono());
        assertNull(deBeto.estaturaCm());
    }

    @Test
    void laAuditoriaAnotaElCambioPeroNuncaLosValoresDeSalud() {
        ctx.perfil.actualizarPerfilPaciente(sesionAna, new CambiosPerfilPaciente(Telefono.de("8296667777"), 172, null, null,
                null, null, "Diabetes tipo 2 diagnosticada en 2020", null));
        final var lineas = ctx.auditoriaRepo.listarPorEntidad("pacientes", ana.id());
        assertTrue(lineas.stream().anyMatch(l -> l.accion() == AccionAuditoria.EDITAR_PERFIL && l.usuarioId() == ana.usuarioId()));
        assertTrue(ctx.auditoriaRepo.listarRecientes(50).stream().noneMatch(l ->
                String.valueOf(l.detalle()).contains("Diabetes") || String.valueOf(l.detalle()).contains("8296667777")));
    }

    @Test
    void soloUnPacienteEditaElPerfilDePaciente() {
        final CambiosPerfilPaciente cambios = new CambiosPerfilPaciente(Telefono.de("8296667777"), null, null, null, null,
                null, null, null);
        for (final Sesion otro : new Sesion[] {sesionLuis, sesionRita, admin}) {
            assertThrows(AccesoDenegadoException.class, () -> ctx.perfil.actualizarPerfilPaciente(otro, cambios));
        }
        assertEquals(ana.telefono(), ctx.pacientes.buscarPorId(ana.id()).orElseThrow().telefono());
    }

    @Test
    void cadaPersonaCambiaSoloSuPropioTelefono() {
        ctx.perfil.cambiarMiTelefono(sesionAna, Telefono.de("8090000001"));
        ctx.perfil.cambiarMiTelefono(sesionLuis, Telefono.de("8090000002"));
        ctx.perfil.cambiarMiTelefono(sesionRita, Telefono.de("8090000003"));
        assertEquals("8090000001", ctx.pacientes.buscarPorId(ana.id()).orElseThrow().telefono().valor());
        assertEquals("8090000002", ctx.doctores.buscarPorId(luis.id()).orElseThrow().telefono().valor());
        assertEquals("8090000003", ctx.recepcionistas.buscarPorId(rita.id()).orElseThrow().telefono().valor());
        assertEquals(beto.telefono(), ctx.pacientes.buscarPorId(beto.id()).orElseThrow().telefono());
        assertFalse(ctx.auditoriaRepo.listarRecientes(50).stream().anyMatch(l -> String.valueOf(l.detalle()).contains("8090000")));
    }

    @Test
    void elAdministradorNoTienePerfilQueEditar() {
        assertThrows(AccesoDenegadoException.class, () -> ctx.perfil.cambiarMiTelefono(admin, Telefono.de("8090000001")));
    }

    @Test
    void conUnaContrasenaTemporalNoSeEditaElPerfil() {
        final var nuevo = ctx.registrarDoctorConCuenta(admin, "nuevo@doctor.saludxpert.com");
        final Sesion temporal = ctx.autenticacion.iniciarSesion("nuevo@doctor.saludxpert.com", nuevo.passwordTemporal());
        assertThrows(AccesoDenegadoException.class, () -> ctx.perfil.cambiarMiTelefono(temporal, Telefono.de("8090000009")));
    }
}
