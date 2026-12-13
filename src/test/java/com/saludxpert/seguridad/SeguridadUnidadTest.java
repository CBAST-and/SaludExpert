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
    private final PasswordService passwords = new PasswordService(ParametrosArgon2.PRUEBAS);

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
    void contrasenaNoPuedePasarDe128Caracteres() {
        PoliticaPassword.validar("a1".repeat(64), CORREO);
        PoliticaPassword.validar("ñ".repeat(127) + "1", CORREO);
        assertThrows(ValidacionException.class, () -> PoliticaPassword.validar("a1".repeat(64) + "x", CORREO));
        assertThrows(ValidacionException.class, () -> PoliticaPassword.validar("ñ".repeat(128) + "1", CORREO));
    }

    @Test
    void contrasenasDeMasDe72BytesSiSeAceptanPorqueArgon2NoLasCorta() {
        PoliticaPassword.validar("a1".repeat(50), CORREO);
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
    void hashTieneElFormatoYLosParametrosEsperados() {
        assertTrue(passwords.hash("Segura-Clave-2027").valor().startsWith("$argon2id$v=19$m=64,t=1,p=1$"));
        final PasswordService produccion = new PasswordService(ParametrosArgon2.PRODUCCION);
        assertTrue(produccion.hash("Segura-Clave-2027").valor().startsWith("$argon2id$v=19$m=65536,t=3,p=1$"));
    }

    @Test
    void parametrosFueraDeRangoYContrasenasVaciasSeRechazan() {
        assertThrows(IllegalArgumentException.class, () -> new ParametrosArgon2(7, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new ParametrosArgon2(60, 1, 8));
        assertThrows(IllegalArgumentException.class, () -> new ParametrosArgon2(64, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new ParametrosArgon2(64, 11, 1));
        assertThrows(IllegalArgumentException.class, () -> new ParametrosArgon2(64, 1, 0));
        assertThrows(IllegalArgumentException.class, () -> new ParametrosArgon2(64, 1, 9));
        assertThrows(IllegalArgumentException.class, () -> new ParametrosArgon2(ParametrosArgon2.MEMORIA_MAXIMA_KIB + 1, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> passwords.hash(""));
        assertThrows(IllegalArgumentException.class, () -> passwords.hash(null));
        assertThrows(NullPointerException.class, () -> new PasswordService(null));
    }

    /**
     * Prueba con un vector de referencia del proyecto Argon2 (phc-winner-argon2, Argon2id v1.3,
     * contraseña "password", sal "somesalt", m=65536, t=2, p=1). Comprueba que nuestra codificación y
     * verificación coinciden con la implementación de referencia.
     */
    @Test
    void coincideConElVectorDeReferenciaDeArgon2id() {
        final PasswordHash referencia = new PasswordHash(
                "$argon2id$v=19$m=65536,t=2,p=1$c29tZXNhbHQ$CTFhFdXPJO1aFaMaO6Mm5c8y7cJHAph8ArZWb2GRPPc");
        assertTrue(passwords.verificar("password", referencia));
        assertFalse(passwords.verificar("Password", referencia));
        assertFalse(passwords.verificar("password ", referencia));
    }

    @Test
    void elHashNoCortaLasContrasenasLargasComoHaciaBcrypt() {
        final String base = "a".repeat(72);
        assertFalse(passwords.verificar(base + "Y", passwords.hash(base + "X")));
        assertTrue(passwords.verificar(base + "X", passwords.hash(base + "X")));
    }

    @Test
    void necesitaRehashSoloSiLosParametrosCambian() {
        final PasswordHash hash = passwords.hash("Segura-Clave-2027");
        assertFalse(passwords.necesitaRehash(hash));
        assertTrue(new PasswordService(new ParametrosArgon2(128, 1, 1)).necesitaRehash(hash));
        assertTrue(new PasswordService(new ParametrosArgon2(64, 2, 1)).necesitaRehash(hash));
        // Un hash con otros parametros sigue verificando con los suyos.
        final PasswordService otro = new PasswordService(new ParametrosArgon2(128, 2, 1));
        assertTrue(passwords.verificar("Segura-Clave-2027", otro.hash("Segura-Clave-2027")));
    }

    @Test
    void unHashConParametrosPeligrososNoVerificaYNoGastaMemoria() {
        final String sal = "a".repeat(22);
        final String hash = "a".repeat(43);
        final PasswordHash enorme = new PasswordHash("$argon2id$v=19$m=9999999,t=3,p=1$" + sal + "$" + hash);
        final PasswordHash muchasPasadas = new PasswordHash("$argon2id$v=19$m=64,t=999,p=1$" + sal + "$" + hash);
        assertFalse(passwords.verificar("lo-que-sea", enorme));
        assertFalse(passwords.verificar("lo-que-sea", muchasPasadas));
        assertTrue(passwords.necesitaRehash(enorme));
    }

    @Test
    void verificarContraFalsoNoLanzaYNoAceptaNada() {
        passwords.verificarContraFalso("cualquier-cosa");
        passwords.verificarContraFalso(null);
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
    void losPermisosDeHorarioYDeReprogramacionVanALosRolesCorrectos() {
        assertTrue(Autorizacion.puede(Rol.ADMIN, Permiso.GESTIONAR_HORARIOS));
        for (final Rol rol : new Rol[] {Rol.PACIENTE, Rol.DOCTOR, Rol.RECEPCIONISTA}) {
            assertFalse(Autorizacion.puede(rol, Permiso.GESTIONAR_HORARIOS), rol + " no debe editar horarios");
        }
        assertTrue(Autorizacion.puede(Rol.PACIENTE, Permiso.REPROGRAMAR_CITA_PROPIA));
        assertFalse(Autorizacion.puede(Rol.PACIENTE, Permiso.REPROGRAMAR_CUALQUIER_CITA));
        assertTrue(Autorizacion.puede(Rol.RECEPCIONISTA, Permiso.REPROGRAMAR_CUALQUIER_CITA));
        assertFalse(Autorizacion.puede(Rol.RECEPCIONISTA, Permiso.REPROGRAMAR_CITA_PROPIA));
        assertFalse(Autorizacion.puede(Rol.DOCTOR, Permiso.REPROGRAMAR_CUALQUIER_CITA));
        assertFalse(Autorizacion.puede(Rol.DOCTOR, Permiso.CANCELAR_CUALQUIER_CITA));
        assertFalse(Autorizacion.puede(Rol.ADMIN, Permiso.REPROGRAMAR_CUALQUIER_CITA));
    }

    @Test
    void losPermisosDeDirectorioPerfilYCancelacionDelDoctorVanALosRolesCorrectos() {
        assertTrue(Autorizacion.puede(Rol.DOCTOR, Permiso.CANCELAR_CITA_COMO_DOCTOR));
        for (final Rol rol : new Rol[] {Rol.PACIENTE, Rol.RECEPCIONISTA, Rol.ADMIN}) {
            assertFalse(Autorizacion.puede(rol, Permiso.CANCELAR_CITA_COMO_DOCTOR), rol + " no cancela como doctor");
        }
        for (final Rol rol : new Rol[] {Rol.PACIENTE, Rol.DOCTOR, Rol.RECEPCIONISTA}) {
            assertTrue(Autorizacion.puede(rol, Permiso.EDITAR_PERFIL_PROPIO), rol + " edita su perfil");
        }
        assertFalse(Autorizacion.puede(Rol.ADMIN, Permiso.EDITAR_PERFIL_PROPIO), "El administrador no tiene perfil");
        for (final Rol rol : new Rol[] {Rol.PACIENTE, Rol.DOCTOR, Rol.ADMIN}) {
            assertFalse(Autorizacion.puede(rol, Permiso.BUSCAR_PACIENTES), rol + " no busca pacientes");
        }
        assertTrue(Autorizacion.puede(Rol.RECEPCIONISTA, Permiso.BUSCAR_PACIENTES));
        for (final Rol rol : new Rol[] {Rol.PACIENTE, Rol.DOCTOR, Rol.RECEPCIONISTA}) {
            assertFalse(Autorizacion.puede(rol, Permiso.GESTIONAR_ESPECIALIDADES));
            assertFalse(Autorizacion.puede(rol, Permiso.GESTIONAR_DOCTORES));
            assertFalse(Autorizacion.puede(rol, Permiso.GESTIONAR_RECEPCIONISTAS));
        }
        assertTrue(Autorizacion.puede(Rol.ADMIN, Permiso.GESTIONAR_ESPECIALIDADES));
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
    void conUnaContrasenaTemporalSoloSePuedeCambiarLaContrasena() {
        final Sesion temporal = new Sesion(1, CORREO, Rol.DOCTOR, 3L, true, LocalDateTime.of(2027, 1, 1, 8, 0));
        temporal.exigir(Permiso.CAMBIAR_PROPIA_PASSWORD);
        assertTrue(temporal.puede(Permiso.CAMBIAR_PROPIA_PASSWORD));
        for (final Permiso p : Autorizacion.permisosDe(Rol.DOCTOR)) {
            if (p != Permiso.CAMBIAR_PROPIA_PASSWORD) {
                assertFalse(temporal.puede(p), "No debería poder " + p);
                final AccesoDenegadoException e = assertThrows(AccesoDenegadoException.class, () -> temporal.exigir(p));
                assertTrue(e.getMessage().contains("cambiar tu contraseña"));
            }
        }
        assertThrows(AccesoDenegadoException.class, temporal::exigirContrasenaDefinitiva);
        final Sesion definitiva = temporal.conDebeCambiarPassword(false);
        definitiva.exigirContrasenaDefinitiva();
        definitiva.exigir(Permiso.VER_AGENDA_PROPIA);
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
