package com.saludxpert.servicios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.datos.Datos;
import com.saludxpert.db.AbstractDatabaseTest;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.Recepcionista;
import com.saludxpert.dominio.RegistroAuditoria;
import com.saludxpert.dominio.Rol;
import com.saludxpert.dominio.Usuario;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Autorizacion;
import com.saludxpert.seguridad.Permiso;
import com.saludxpert.seguridad.Sesion;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RegistroServicioTest extends AbstractDatabaseTest {

    private ContextoDePrueba ctx;

    @BeforeEach
    void crearContexto() {
        ctx = new ContextoDePrueba(jdbc);
    }

    private long cuentas() {
        return ctx.usuarios.listarPorRol(Rol.PACIENTE).size() + ctx.usuarios.listarPorRol(Rol.DOCTOR).size()
                + ctx.usuarios.listarPorRol(Rol.RECEPCIONISTA).size() + ctx.usuarios.listarPorRol(Rol.ADMIN).size();
    }

    // ---------------------------------------------------------------------- pacientes

    @Test
    void elPacienteQueSeRegistraPuedeIniciarSesionDespues() {
        // Este es el recorrido que fallaba en la v1 (hallazgo H-01).
        final Paciente p = ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        final Sesion sesion = ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE);
        assertEquals(p.id(), sesion.perfilId());
        assertEquals(Rol.PACIENTE, sesion.rol());
    }

    @Test
    void laContrasenaSeGuardaCifradaYNuncaEnTextoPlano() {
        ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        final Usuario u = ctx.usuarios.buscarPorCorreo(Correo.de("ana@correo.com")).orElseThrow();
        assertNotEquals(ContextoDePrueba.CLAVE, u.passwordHash().valor());
        assertFalse(u.passwordHash().valor().contains(ContextoDePrueba.CLAVE));
        assertTrue(ctx.passwords.verificar(ContextoDePrueba.CLAVE, u.passwordHash()));
    }

    @Test
    void unaContrasenaDebilSeRechazaYNoSeCreaNada() {
        assertThrows(ValidacionException.class, () -> ctx.registrarPaciente("ana@correo.com", "corta1"));
        assertThrows(ValidacionException.class, () -> ctx.registrarPaciente("ana@correo.com", "Contraseña123"));
        assertEquals(0, cuentas());
        assertTrue(ctx.pacientes.listar().isEmpty());
    }

    @Test
    void correoOCedulaRepetidosSeRechazanConUnMensajeClaroYSinDejarCuentasSueltas() {
        ctx.registro.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE, Datos.pacienteCompleto("00112345678"));
        final long antes = cuentas();

        final ValidacionException correo = assertThrows(ValidacionException.class, () -> ctx.registro
                .registrarPaciente("ANA@correo.com", ContextoDePrueba.CLAVE, Datos.pacienteCompleto("00199999999")));
        assertTrue(correo.getMessage().contains("correo"));

        final ValidacionException cedula = assertThrows(ValidacionException.class, () -> ctx.registro
                .registrarPaciente("otra@correo.com", ContextoDePrueba.CLAVE, Datos.pacienteCompleto("00112345678")));
        assertTrue(cedula.getMessage().contains("cédula"));

        assertEquals(antes, cuentas());
        assertEquals(1, ctx.pacientes.listar().size());
    }

    @Test
    void unCorreoMalformadoSeRechaza() {
        assertThrows(ValidacionException.class, () -> ctx.registrarPaciente("usuario@servidor", ContextoDePrueba.CLAVE));
        assertEquals(0, cuentas());
    }

    @Test
    void registrarseConUnCorreoDeAdministradorNoDaPrivilegios() {
        // En la v1 el rol salía del sufijo del correo. Ahora el rol lo fija el sistema.
        ctx.registrarPaciente("falso@admin.saludxpert.com", ContextoDePrueba.CLAVE);
        final Sesion sesion = ctx.autenticacion.iniciarSesion("falso@admin.saludxpert.com", ContextoDePrueba.CLAVE);
        assertEquals(Rol.PACIENTE, sesion.rol());
        assertFalse(Autorizacion.puede(sesion.rol(), Permiso.GESTIONAR_DOCTORES));
        assertThrows(AccesoDenegadoException.class, () -> sesion.exigir(Permiso.GESTIONAR_CUENTAS));
    }

    // -------------------------------------------------------------------------- personal

    @Test
    void elAdministradorCreaUnDoctorConUnaContrasenaTemporalAleatoria() {
        final Sesion admin = ctx.sesionAdmin();
        final CuentaCreada<Doctor> a = ctx.registrarDoctorConCuenta(admin, "luis@doctor.saludxpert.com");
        final CuentaCreada<Doctor> b = ctx.registrarDoctorConCuenta(admin, "marta@doctor.saludxpert.com");
        assertEquals(Rol.DOCTOR, a.cuenta().rol());
        assertTrue(a.cuenta().debeCambiarPassword());
        assertEquals("Cardiología", a.perfil().especialidad().nombre());
        assertNotEquals(a.passwordTemporal(), b.passwordTemporal());
        assertFalse(a.toString().contains(a.passwordTemporal()));
        assertTrue(ctx.passwords.verificar(a.passwordTemporal(), a.cuenta().passwordHash()));
    }

    @Test
    void laContrasenaDeLaRecepcionistaNoEsSuTelefono() {
        final Sesion admin = ctx.sesionAdmin();
        final CuentaCreada<Recepcionista> r = ctx.registrarRecepcionista(admin, "rita@recepcionista.saludxpert.com");
        assertNotEquals(r.perfil().telefono().valor(), r.passwordTemporal());
        assertThrows(CredencialesInvalidasException.class,
                () -> ctx.autenticacion.iniciarSesion("rita@recepcionista.saludxpert.com", r.perfil().telefono().valor()));
    }

    @Test
    void soloElAdministradorPuedeCrearPersonalYNoQuedaNadaCreadoSiSeNiega() {
        final Sesion admin = ctx.sesionAdmin();
        ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        final Sesion paciente = ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE);
        final CuentaCreada<Doctor> d = ctx.registrarDoctorConCuenta(admin, "luis@doctor.saludxpert.com");
        final Sesion doctor = ctx.autenticacion.iniciarSesion("luis@doctor.saludxpert.com", d.passwordTemporal());
        final CuentaCreada<Recepcionista> r = ctx.registrarRecepcionista(admin, "rita@recepcionista.saludxpert.com");
        final Sesion recepcion = ctx.autenticacion.iniciarSesion("rita@recepcionista.saludxpert.com", r.passwordTemporal());
        final long antes = cuentas();
        final long especialidad = ctx.especialidades.listar().get(0).id();

        for (final Sesion intruso : List.of(paciente, doctor, recepcion)) {
            assertThrows(AccesoDenegadoException.class, () -> ctx.registro.registrarDoctor(intruso,
                    "nuevo@doctor.saludxpert.com", Datos.doctor(ctx.cedulaNueva(), especialidad)));
            assertThrows(AccesoDenegadoException.class, () -> ctx.registro.registrarRecepcionista(intruso,
                    "nueva@recepcionista.saludxpert.com", Datos.recepcionista(ctx.cedulaNueva())));
        }
        assertEquals(antes, cuentas());
    }

    @Test
    void unaEspecialidadInexistenteSeRechazaSinCrearLaCuenta() {
        final Sesion admin = ctx.sesionAdmin();
        final long antes = cuentas();
        assertThrows(ValidacionException.class, () -> ctx.registro.registrarDoctor(admin,
                "luis@doctor.saludxpert.com", Datos.doctor(ctx.cedulaNueva(), 999_999)));
        assertEquals(antes, cuentas());
    }

    @Test
    void correoOCedulaRepetidosAlCrearPersonalNoDejanCuentasSueltas() {
        final Sesion admin = ctx.sesionAdmin();
        final CuentaCreada<Doctor> primero = ctx.registrarDoctorConCuenta(admin, "luis@doctor.saludxpert.com");
        final long antes = cuentas();
        final long especialidad = primero.perfil().especialidad().id();

        assertThrows(ValidacionException.class, () -> ctx.registro.registrarDoctor(admin,
                "LUIS@doctor.saludxpert.com", Datos.doctor(ctx.cedulaNueva(), especialidad)));
        assertThrows(ValidacionException.class, () -> ctx.registro.registrarDoctor(admin,
                "otro@doctor.saludxpert.com", Datos.doctor(primero.perfil().cedula().valor(), especialidad)));
        assertEquals(antes, cuentas());
        assertEquals(1, ctx.doctores.listar().size());
    }

    @Test
    void lasAltasQuedanAuditadasConElAdministradorComoAutor() {
        final Sesion admin = ctx.sesionAdmin();
        final CuentaCreada<Doctor> d = ctx.registrarDoctorConCuenta(admin, "luis@doctor.saludxpert.com");
        final List<RegistroAuditoria> lineas = ctx.auditoriaRepo.listarPorEntidad("usuarios", d.cuenta().id());
        assertTrue(lineas.stream().anyMatch(l -> l.accion() == AccionAuditoria.CREAR_CUENTA
                && l.usuarioId() == admin.usuarioId() && "doctor".equals(l.detalle())));
        assertTrue(ctx.auditoriaRepo.listarRecientes(50).stream()
                .noneMatch(l -> String.valueOf(l.detalle()).contains(d.passwordTemporal())));
    }
}
