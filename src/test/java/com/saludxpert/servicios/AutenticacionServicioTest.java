package com.saludxpert.servicios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.db.AbstractDatabaseTest;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.RegistroAuditoria;
import com.saludxpert.dominio.Rol;
import com.saludxpert.dominio.Usuario;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AutenticacionServicioTest extends AbstractDatabaseTest {

    private ContextoDePrueba ctx;

    @BeforeEach
    void crearContexto() {
        ctx = new ContextoDePrueba(jdbc);
    }

    private Usuario usuario(final String correo) {
        return ctx.usuarios.buscarPorCorreo(Correo.de(correo)).orElseThrow();
    }

    private void fallar(final String correo, final int veces) {
        for (int i = 0; i < veces; i++) {
            assertThrows(CredencialesInvalidasException.class, () -> ctx.autenticacion.iniciarSesion(correo, "equivocada-1"));
        }
    }

    // ---------------------------------------------------------------- inicio de sesión

    @Test
    void pacienteRecienRegistradoPuedeIniciarSesion() {
        final Paciente p = ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        final Sesion sesion = ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE);
        assertEquals(Rol.PACIENTE, sesion.rol());
        assertEquals(p.id(), sesion.perfilId());
        assertEquals(p.usuarioId(), sesion.usuarioId());
        assertFalse(sesion.debeCambiarPassword());
        assertNotNull(usuario("ana@correo.com").ultimoAcceso());
    }

    @Test
    void elCorreoSeAceptaSinImportarMayusculasNiEspacios() {
        ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        assertEquals(Rol.PACIENTE, ctx.autenticacion.iniciarSesion("  ANA@Correo.COM ", ContextoDePrueba.CLAVE).rol());
    }

    @Test
    void doctorRecepcionistaYAdministradorIniciaSesionConSuPerfil() {
        final Sesion admin = ctx.sesionAdmin();
        assertEquals(Rol.ADMIN, admin.rol());
        assertNull(admin.perfilId());

        final CuentaCreada<Doctor> doctor = ctx.registrarDoctorConCuenta(admin, "luis@doctor.saludxpert.com");
        final Sesion sd = ctx.autenticacion.iniciarSesion("luis@doctor.saludxpert.com", doctor.passwordTemporal());
        assertEquals(Rol.DOCTOR, sd.rol());
        assertEquals(doctor.perfil().id(), sd.perfilId());
        assertTrue(sd.debeCambiarPassword());

        final var recep = ctx.registrarRecepcionista(admin, "rita@recepcionista.saludxpert.com");
        final Sesion sr = ctx.autenticacion.iniciarSesion("rita@recepcionista.saludxpert.com", recep.passwordTemporal());
        assertEquals(Rol.RECEPCIONISTA, sr.rol());
        assertEquals(recep.perfil().id(), sr.perfilId());
        assertTrue(sr.debeCambiarPassword());
    }

    @Test
    void elMensajeDeErrorEsElMismoParaCorreoInexistenteMalformadoYContrasenaIncorrecta() {
        ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        final String inexistente = assertThrows(CredencialesInvalidasException.class,
                () -> ctx.autenticacion.iniciarSesion("nadie@correo.com", ContextoDePrueba.CLAVE)).getMessage();
        final String malformado = assertThrows(CredencialesInvalidasException.class,
                () -> ctx.autenticacion.iniciarSesion("esto no es un correo", ContextoDePrueba.CLAVE)).getMessage();
        final String claveMala = assertThrows(CredencialesInvalidasException.class,
                () -> ctx.autenticacion.iniciarSesion("ana@correo.com", "otra-cosa-123")).getMessage();
        assertEquals(inexistente, malformado);
        assertEquals(inexistente, claveMala);
        assertThrows(CredencialesInvalidasException.class, () -> ctx.autenticacion.iniciarSesion(null, null));
    }

    @Test
    void unaCuentaDesactivadaNoEntraNiConLaContrasenaCorrecta() {
        final Paciente p = ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        ctx.usuarios.establecerActivo(p.usuarioId(), false);
        assertThrows(CredencialesInvalidasException.class,
                () -> ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE));
    }

    @Test
    void unaCuentaDeRolConPerfilFaltanteNoEntra() {
        // Datos inconsistentes: cuenta de paciente sin ficha de paciente.
        ctx.usuarios.insertar(new com.saludxpert.dominio.NuevoUsuario(Correo.de("huerfana@correo.com"),
                ctx.passwords.hash(ContextoDePrueba.CLAVE), Rol.PACIENTE, false));
        assertThrows(CredencialesInvalidasException.class,
                () -> ctx.autenticacion.iniciarSesion("huerfana@correo.com", ContextoDePrueba.CLAVE));
    }

    @Test
    void unHashConParametrosAntiguosSeActualizaAlIniciarSesion() {
        final Paciente p = ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        final var antiguo = new com.saludxpert.seguridad.PasswordService(new com.saludxpert.seguridad.ParametrosArgon2(32, 1, 1))
                .hash(ContextoDePrueba.CLAVE);
        ctx.usuarios.actualizarHash(p.usuarioId(), antiguo);
        assertTrue(ctx.passwords.necesitaRehash(usuario("ana@correo.com").passwordHash()));

        assertEquals(Rol.PACIENTE, ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE).rol());

        final var nuevo = usuario("ana@correo.com").passwordHash();
        assertFalse(ctx.passwords.necesitaRehash(nuevo));
        assertTrue(nuevo.valor().contains("m=64,t=1,p=1"));
        assertTrue(ctx.passwords.verificar(ContextoDePrueba.CLAVE, nuevo));
        assertEquals(Rol.PACIENTE, ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE).rol());
    }

    @Test
    void unaContrasenaIncorrectaNoActualizaElHash() {
        final Paciente p = ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        final var antiguo = new com.saludxpert.seguridad.PasswordService(new com.saludxpert.seguridad.ParametrosArgon2(32, 1, 1))
                .hash(ContextoDePrueba.CLAVE);
        ctx.usuarios.actualizarHash(p.usuarioId(), antiguo);
        fallar("ana@correo.com", 1);
        assertEquals(antiguo.valor(), usuario("ana@correo.com").passwordHash().valor());
    }

    // ----------------------------------------------------------------------- bloqueo

    @Test
    void trasCincoIntentosFallidosLaCuentaSeBloqueaYSoloAvisaSiLaClaveEsCorrecta() {
        ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        fallar("ana@correo.com", 5);
        final Usuario bloqueada = usuario("ana@correo.com");
        assertEquals(5, bloqueada.intentosFallidos());
        assertEquals(LocalDateTime.of(2027, 1, 10, 10, 15), bloqueada.bloqueadoHasta());

        final CuentaBloqueadaException e = assertThrows(CuentaBloqueadaException.class,
                () -> ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE));
        assertEquals(LocalDateTime.of(2027, 1, 10, 10, 15), e.hasta());
        assertTrue(e.getMessage().contains("10:15"));

        // Con la clave equivocada no se revela el bloqueo y no se alarga.
        fallar("ana@correo.com", 2);
        assertEquals(5, usuario("ana@correo.com").intentosFallidos());
        assertEquals(LocalDateTime.of(2027, 1, 10, 10, 15), usuario("ana@correo.com").bloqueadoHasta());
    }

    @Test
    void cuandoElBloqueoVenceLaCuentaVuelveAFuncionarYLosIntentosSeReinician() {
        ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        fallar("ana@correo.com", 5);
        ctx.avanzar(Duration.ofMinutes(16));
        final Sesion sesion = ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE);
        assertEquals(Rol.PACIENTE, sesion.rol());
        final Usuario tras = usuario("ana@correo.com");
        assertEquals(0, tras.intentosFallidos());
        assertNull(tras.bloqueadoHasta());
    }

    @Test
    void despuesDeUnBloqueoVencidoUnSoloFalloNoVuelveABloquear() {
        ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        fallar("ana@correo.com", 5);
        ctx.avanzar(Duration.ofMinutes(16));
        fallar("ana@correo.com", 1);
        final Usuario tras = usuario("ana@correo.com");
        assertEquals(1, tras.intentosFallidos());
        assertNull(tras.bloqueadoHasta());
        assertEquals(Rol.PACIENTE, ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE).rol());
    }

    @Test
    void unInicioCorrectoReiniciaLosIntentosFallidos() {
        ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        fallar("ana@correo.com", 3);
        assertEquals(3, usuario("ana@correo.com").intentosFallidos());
        ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE);
        assertEquals(0, usuario("ana@correo.com").intentosFallidos());
        fallar("ana@correo.com", 4);
        ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE);
    }

    // ---------------------------------------------------------------------- auditoría

    @Test
    void losAccesosYLosFalloQuedanRegistradosSinFiltrarElCorreoEscrito() {
        final Paciente p = ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE);
        fallar("ana@correo.com", 1);
        assertThrows(CredencialesInvalidasException.class,
                () -> ctx.autenticacion.iniciarSesion("secreto-escrito@correo.com", ContextoDePrueba.CLAVE));

        final List<RegistroAuditoria> lineas = ctx.auditoriaRepo.listarRecientes(20);
        assertTrue(lineas.stream().anyMatch(l -> l.accion() == AccionAuditoria.INICIO_SESION
                && p.usuarioId() == l.usuarioId()));
        assertTrue(lineas.stream().anyMatch(l -> l.accion() == AccionAuditoria.INICIO_SESION_FALLIDO
                && l.usuarioId() != null && p.usuarioId() == l.usuarioId()));
        final RegistroAuditoria desconocido = lineas.stream()
                .filter(l -> l.accion() == AccionAuditoria.INICIO_SESION_FALLIDO && l.usuarioId() == null)
                .findFirst().orElseThrow();
        assertFalse(String.valueOf(desconocido.detalle()).contains("secreto-escrito"));
        assertTrue(lineas.stream().noneMatch(l -> String.valueOf(l.detalle()).contains(ContextoDePrueba.CLAVE)));
    }

    @Test
    void soloElAdministradorPuedeVerLaAuditoria() {
        final Sesion admin = ctx.sesionAdmin();
        ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        final Sesion paciente = ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE);
        assertFalse(ctx.auditoria.listarRecientes(admin, 10).isEmpty());
        assertThrows(AccesoDenegadoException.class, () -> ctx.auditoria.listarRecientes(paciente, 10));
    }

    // --------------------------------------------------------------- cambio de contraseña

    @Test
    void cambiarLaContrasenaFuncionaYLaAntiguaDejaDeValer() {
        ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        final Sesion sesion = ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE);
        ctx.autenticacion.cambiarPassword(sesion, ContextoDePrueba.CLAVE, "Nueva-Clave-2028");
        assertThrows(CredencialesInvalidasException.class,
                () -> ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE));
        assertEquals(Rol.PACIENTE, ctx.autenticacion.iniciarSesion("ana@correo.com", "Nueva-Clave-2028").rol());
        assertTrue(ctx.auditoriaRepo.listarRecientes(20).stream()
                .anyMatch(l -> l.accion() == AccionAuditoria.CAMBIO_PASSWORD));
    }

    @Test
    void laContrasenaTemporalObligaACambiarYDespuesYaNo() {
        final Sesion admin = ctx.sesionAdmin();
        final CuentaCreada<Doctor> d = ctx.registrarDoctorConCuenta(admin, "luis@doctor.saludxpert.com");
        final Sesion primera = ctx.autenticacion.iniciarSesion("luis@doctor.saludxpert.com", d.passwordTemporal());
        assertTrue(primera.debeCambiarPassword());
        final Sesion actualizada = ctx.autenticacion.cambiarPassword(primera, d.passwordTemporal(), "Mi-Propia-Clave-9");
        assertFalse(actualizada.debeCambiarPassword());
        assertFalse(ctx.autenticacion.iniciarSesion("luis@doctor.saludxpert.com", "Mi-Propia-Clave-9").debeCambiarPassword());
        assertThrows(CredencialesInvalidasException.class,
                () -> ctx.autenticacion.iniciarSesion("luis@doctor.saludxpert.com", d.passwordTemporal()));
    }

    @Test
    void cambiarLaContrasenaRechazaLaActualIncorrectaLaDebilYLaIgual() {
        ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        final Sesion sesion = ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE);

        assertThrows(ValidacionException.class,
                () -> ctx.autenticacion.cambiarPassword(sesion, "no-es-la-actual-1", "Nueva-Clave-2028"));
        assertEquals(1, usuario("ana@correo.com").intentosFallidos(), "Un fallo al cambiar la clave cuenta como intento");

        assertThrows(ValidacionException.class,
                () -> ctx.autenticacion.cambiarPassword(sesion, ContextoDePrueba.CLAVE, "corta1"));
        assertThrows(ValidacionException.class,
                () -> ctx.autenticacion.cambiarPassword(sesion, ContextoDePrueba.CLAVE, ContextoDePrueba.CLAVE));
        assertEquals(Rol.PACIENTE, ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE).rol(),
                "Los rechazos no deben haber cambiado la contraseña");
    }

    @Test
    void unaSesionAbandonadaNoSirveParaAdivinarLaContrasenaActual() {
        ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        final Sesion sesion = ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE);
        for (int i = 0; i < 5; i++) {
            assertThrows(ValidacionException.class,
                    () -> ctx.autenticacion.cambiarPassword(sesion, "adivinando-" + 1, "Nueva-Clave-2028"));
        }
        assertThrows(CuentaBloqueadaException.class,
                () -> ctx.autenticacion.cambiarPassword(sesion, ContextoDePrueba.CLAVE, "Nueva-Clave-2028"));
    }
}
