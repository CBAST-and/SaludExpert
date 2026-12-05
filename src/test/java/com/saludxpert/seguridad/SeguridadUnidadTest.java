package com.saludxpert.seguridad;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.PasswordHash;
import com.saludxpert.dominio.Rol;
import com.saludxpert.dominio.ValidacionException;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SeguridadUnidadTest {

    private static final Correo CORREO = Correo.de("anaperez@correo.com");
    private final PasswordService passwords = new PasswordService(4);

    // ------------------------------------------------------------ política de contraseñas

    @Test
    void contrasenaValidaSeAcepta() {
        PoliticaPassword.validar("Segura-Clave-2027", CORREO);
        PoliticaPassword.validar("clave con espacios 99", CORREO);
        PoliticaPassword.validar("Contraseña-ñandú-7", CORREO);
    }

    @Test
    void contrasenaVaciaOCortaSeRechaza() {
        for (final String mala : new String[] {null, "", "   ", "Abc123", "Abcdefgh1"}) {
            assertThrows(ValidacionException.class, () -> PoliticaPassword.validar(mala, CORREO),
                    "Debía rechazar: '" + mala + "'");
        }
    }

    @Test
    void contrasenaDebeCombinarLetrasYNumeros() {
        assertThrows(ValidacionException.class, () -> PoliticaPassword.validar("soloLetrasLargas", CORREO));
        assertThrows(ValidacionException.class, () -> PoliticaPassword.validar("12345678901234", CORREO));
    }

    @Test
    void contrasenaComunSeRechazaSinImportarMayusculas() {
        assertThrows(ValidacionException.class, () -> PoliticaPassword.validar("Contraseña123", CORREO));
        assertThrows(ValidacionException.class, () -> PoliticaPassword.validar("PASSWORD123", CORREO) );
    }

    @Test
    void contrasenaNoPuedeContenerElCorreo() {
        assertThrows(ValidacionException.class, () -> PoliticaPassword.validar("MiAnaPerez-2027", CORREO));
    }

    @Test
    void contrasenaNoPuedePasarDe72Bytes() {
        // 35 "ñ" (2 bytes cada una) + "1" = 71 bytes: cabe. 36 + "1" = 73 bytes: no cabe.
        PoliticaPassword.validar("ñ".repeat(35) + "1", CORREO);
        assertThrows(ValidacionException.class, () -> PoliticaPassword.validar("ñ".repeat(36) + "1", CORREO));
        assertThrows(ValidacionException.class, () -> PoliticaPassword.validar("a1".repeat(37), CORREO));
    }

    // -------------------------------------------------------------------- PasswordService

    @Test
    void hashVerificaLaContrasenaCorrectaYRechazaLasDemas() {
        final PasswordHash hash = passwords.hash("Segura-Clave-2027");
        assertTrue(passwords.verificar("Segura-Clave-2027", hash));
        assertFalse(passwords.verificar("segura-clave-2027", hash));
        assertFalse(passwords.verificar("", hash));
        assertFalse(passwords.verificar(null, hash));
    }

    @Test
    void dosHashesDeLaMismaContrasenaSonDistintosPorLaSal() {
        assertNotEquals(passwords.hash("Segura-Clave-2027").valor(), passwords.hash("Segura-Clave-2027").valor());
    }

    @Test
    void hashTieneElFormatoYElCosteEsperados() {
        assertTrue(passwords.hash("Segura-Clave-2027").valor().startsWith("$2a$04$"));
        assertTrue(new PasswordService(10).hash("Segura-Clave-2027").valor().startsWith("$2a$10$"));
        assertEquals(12, PasswordService.COSTE_PRODUCCION);
    }

    @Test
    void costesFueraDeRangoYContrasenasVaciasSeRechazan() {
        assertThrows(IllegalArgumentException.class, () -> new PasswordService(3));
        assertThrows(IllegalArgumentException.class, () -> new PasswordService(17));
        assertThrows(IllegalArgumentException.class, () -> passwords.hash(""));
        assertThrows(IllegalArgumentException.class, () -> passwords.hash(null));
    }

    @Test
    void verificarContraFalsoNoLanzaYNoAceptaNada() {
        passwords.verificarContraFalso("cualquier-cosa");
        passwords.verificarContraFalso(null);
    }

    /**
     * Prueba de caracterización de jBCrypt: ignora todo lo que pasa del byte 72. Por eso
     * PoliticaPassword fija ese máximo; si este test deja de cumplirse, la biblioteca cambió.
     */
    @Test
    void bcryptIgnoraLosBytesPosterioresAl72() {
        final String base = "a".repeat(72);
        assertTrue(passwords.verificar(base + "Y", passwords.hash(base + "X")));
    }

    // ------------------------------------------------------------------ GeneradorPassword

    @Test
    void contrasenasTemporalesCumplenLaPoliticaYSonUnicas() {
        final Set<String> vistas = new HashSet<>();
        for (int i = 0; i < 300; i++) {
            final String temporal = GeneradorPassword.temporal();
            assertEquals(GeneradorPassword.LONGITUD, temporal.length());
            assertTrue(temporal.chars().anyMatch(Character::isUpperCase), temporal);
            assertTrue(temporal.chars().anyMatch(Character::isLowerCase), temporal);
            assertTrue(temporal.chars().anyMatch(Character::isDigit), temporal);
            assertTrue(temporal.chars().noneMatch(c -> "0O1lI".indexOf(c) >= 0), "Caracteres ambiguos en " + temporal);
            PoliticaPassword.validar(temporal, CORREO);
            vistas.add(temporal);
        }
        assertEquals(300, vistas.size());
    }

    // ---------------------------------------------------------------------- permisos

    @Test
    void cadaRolSoloTieneLosPermisosQueLeCorresponden() {
        assertTrue(Autorizacion.puede(Rol.PACIENTE, Permiso.AGENDAR_CITA_PROPIA));
        assertFalse(Autorizacion.puede(Rol.PACIENTE, Permiso.VER_TODAS_LAS_CITAS));
        assertFalse(Autorizacion.puede(Rol.PACIENTE, Permiso.GESTIONAR_DOCTORES));
        assertFalse(Autorizacion.puede(Rol.PACIENTE, Permiso.VER_AUDITORIA));

        assertTrue(Autorizacion.puede(Rol.DOCTOR, Permiso.VER_FICHA_CLINICA_DE_SUS_PACIENTES));
        assertFalse(Autorizacion.puede(Rol.DOCTOR, Permiso.AGENDAR_PARA_PACIENTES));
        assertFalse(Autorizacion.puede(Rol.DOCTOR, Permiso.GESTIONAR_CUENTAS));

        assertTrue(Autorizacion.puede(Rol.RECEPCIONISTA, Permiso.AGENDAR_PARA_PACIENTES));
        assertTrue(Autorizacion.puede(Rol.RECEPCIONISTA, Permiso.VER_FICHA_BASICA_PACIENTES));
        assertFalse(Autorizacion.puede(Rol.RECEPCIONISTA, Permiso.VER_FICHA_CLINICA_DE_SUS_PACIENTES));
        assertFalse(Autorizacion.puede(Rol.RECEPCIONISTA, Permiso.GESTIONAR_DOCTORES));

        assertTrue(Autorizacion.puede(Rol.ADMIN, Permiso.GESTIONAR_DOCTORES));
        assertTrue(Autorizacion.puede(Rol.ADMIN, Permiso.VER_AUDITORIA));
    }

    @Test
    void elAdministradorNoVeDatosDePacientesNiAgendaCitas() {
        for (final Permiso p : new Permiso[] {Permiso.VER_FICHA_PROPIA, Permiso.VER_FICHA_BASICA_PACIENTES,
                Permiso.VER_FICHA_CLINICA_DE_SUS_PACIENTES, Permiso.AGENDAR_CITA_PROPIA,
                Permiso.AGENDAR_PARA_PACIENTES, Permiso.VER_TODAS_LAS_CITAS, Permiso.BUSCAR_PACIENTES}) {
            assertFalse(Autorizacion.puede(Rol.ADMIN, p), "El administrador no debería tener " + p);
        }
    }

    @Test
    void todosPuedenCambiarSuPropiaContrasenaYNingunPermisoQuedaHuerfano() {
        for (final Rol rol : Rol.values()) {
            assertTrue(Autorizacion.puede(rol, Permiso.CAMBIAR_PROPIA_PASSWORD));
        }
        for (final Permiso permiso : Permiso.values()) {
            assertTrue(java.util.Arrays.stream(Rol.values()).anyMatch(r -> Autorizacion.puede(r, permiso)),
                    "Nadie tiene el permiso " + permiso);
        }
    }

    @Test
    void laTablaDePermisosNoSePuedeModificarDesdeFuera() {
        assertThrows(UnsupportedOperationException.class,
                () -> Autorizacion.permisosDe(Rol.PACIENTE).add(Permiso.GESTIONAR_CUENTAS));
        assertFalse(Autorizacion.puede(Rol.PACIENTE, Permiso.GESTIONAR_CUENTAS));
    }

    // ---------------------------------------------------------------------------- sesión

    private static Sesion sesion(final Rol rol, final Long perfil) {
        return new Sesion(1, CORREO, rol, perfil, false, LocalDateTime.of(2027, 1, 1, 8, 0));
    }

    @Test
    void sesionExigeElPermisoYLanzaAccesoDenegado() {
        final Sesion paciente = sesion(Rol.PACIENTE, 7L);
        paciente.exigir(Permiso.VER_CITAS_PROPIAS);
        assertThrows(AccesoDenegadoException.class, () -> paciente.exigir(Permiso.GESTIONAR_DOCTORES));
        assertTrue(paciente.puede(Permiso.VER_CITAS_PROPIAS));
        assertFalse(paciente.puede(Permiso.GESTIONAR_DOCTORES));
    }

    @Test
    void elAdministradorNoTienePerfil() {
        final Sesion admin = sesion(Rol.ADMIN, null);
        assertThrows(IllegalStateException.class, admin::perfilIdObligatorio);
        assertEquals(7L, sesion(Rol.PACIENTE, 7L).perfilIdObligatorio());
    }

    @Test
    void conDebeCambiarPasswordNoAlteraLoDemas() {
        final Sesion original = new Sesion(1, CORREO, Rol.DOCTOR, 3L, true, LocalDateTime.of(2027, 1, 1, 8, 0));
        final Sesion cambiada = original.conDebeCambiarPassword(false);
        assertFalse(cambiada.debeCambiarPassword());
        assertEquals(original.usuarioId(), cambiada.usuarioId());
        assertEquals(original.rol(), cambiada.rol());
        assertEquals(original.perfilId(), cambiada.perfilId());
        assertTrue(original.debeCambiarPassword());
    }

    @Test
    void sesionActualGuardaYOlvidaLaSesion() {
        final SesionActual actual = new SesionActual();
        assertTrue(actual.obtener().isEmpty());
        assertThrows(AccesoDenegadoException.class, actual::requerida);
        final Sesion s = sesion(Rol.PACIENTE, 7L);
        actual.iniciar(s);
        assertEquals(s, actual.requerida());
        actual.cerrar();
        assertTrue(actual.obtener().isEmpty());
    }

    @Test
    void politicaDeBloqueoValidaSusValores() {
        assertThrows(IllegalArgumentException.class,
                () -> new com.saludxpert.servicios.PoliticaBloqueo(0, java.time.Duration.ofMinutes(1)));
        assertThrows(IllegalArgumentException.class,
                () -> new com.saludxpert.servicios.PoliticaBloqueo(3, java.time.Duration.ZERO));
        assertEquals(5, com.saludxpert.servicios.PoliticaBloqueo.POR_DEFECTO.maxIntentos());
    }
}
