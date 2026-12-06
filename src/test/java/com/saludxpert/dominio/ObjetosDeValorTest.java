package com.saludxpert.dominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class ObjetosDeValorTest {

    static final String HASH_VALIDO = "$argon2id$v=19$m=65536,t=3,p=1$" + "a".repeat(22) + "$" + "a".repeat(43);

    @Test
    void correoSeNormalizaAMinusculasYSinEspacios() {
        assertEquals("ana@correo.com", Correo.de("  Ana@Correo.COM ").valor());
    }

    @Test
    void correoRechazaFormatosInvalidos() {
        for (final String malo : new String[] {"", "  ", "sin-arroba", "usuario@servidor", "a@b.", "@x.com", "a b@x.com"}) {
            assertThrows(ValidacionException.class, () -> Correo.de(malo), "Debía rechazar: '" + malo + "'");
        }
        assertThrows(ValidacionException.class, () -> new Correo(null));
    }

    @Test
    void correoRechazaMasDe150Caracteres() {
        assertThrows(ValidacionException.class, () -> Correo.de("a".repeat(150) + "@x.com"));
    }

    @Test
    void cedulaAceptaGuionesYSeGuardaSoloConDigitos() {
        final Cedula cedula = Cedula.de("001-1234567-8");
        assertEquals("00112345678", cedula.valor());
        assertEquals("001-1234567-8", cedula.formateada());
    }

    @Test
    void cedulaRechazaLongitudOCaracteresInvalidos() {
        for (final String mala : new String[] {"", "123", "0011234567", "001123456789", "0011234567A", "00 1234567 8x"}) {
            assertThrows(ValidacionException.class, () -> Cedula.de(mala), "Debía rechazar: '" + mala + "'");
        }
    }

    @Test
    void telefonoAceptaFormatosComunesYSeGuardaSoloConDigitos() {
        assertEquals("8095551234", Telefono.de("809-555-1234").valor());
        assertEquals("8295551234", Telefono.de("(829) 555 1234").valor());
        assertEquals("809-555-1234", Telefono.de("8095551234").formateado());
    }

    @Test
    void telefonoRechazaLongitudInvalida() {
        for (final String malo : new String[] {"", "555-1234", "80955512345", "abcdefghij"}) {
            assertThrows(ValidacionException.class, () -> Telefono.de(malo), "Debía rechazar: '" + malo + "'");
        }
    }

    @Test
    void passwordHashRechazaTextoPlano() {
        assertThrows(ValidacionException.class, () -> new PasswordHash("miContraseña123"));
        assertThrows(ValidacionException.class, () -> new PasswordHash("1234"));
        assertThrows(ValidacionException.class, () -> new PasswordHash(null));
        assertThrows(ValidacionException.class, () -> new PasswordHash("$argon2id$v=19$m=65536,t=3,p=1$corto$corto"));
    }

    @Test
    void passwordHashSoloAceptaArgon2idEnSuVersionActual() {
        final String sal = "a".repeat(22);
        final String hash = "a".repeat(43);
        assertThrows(ValidacionException.class, () -> new PasswordHash("$2a$12$" + "a".repeat(53)));
        assertThrows(ValidacionException.class, () -> new PasswordHash("$argon2i$v=19$m=65536,t=3,p=1$" + sal + "$" + hash));
        assertThrows(ValidacionException.class, () -> new PasswordHash("$argon2d$v=19$m=65536,t=3,p=1$" + sal + "$" + hash));
        assertThrows(ValidacionException.class, () -> new PasswordHash("$argon2id$v=16$m=65536,t=3,p=1$" + sal + "$" + hash));
        assertThrows(ValidacionException.class, () -> new PasswordHash("$argon2id$v=19$m=65536,t=3$" + sal + "$" + hash));
        new PasswordHash("$argon2id$v=19$m=65536,t=3,p=1$" + sal + "$" + hash);
        new PasswordHash("$argon2id$v=19$m=64,t=1,p=1$" + sal + "$" + hash);
    }

    @Test
    void passwordHashValidoNuncaApareceEnToString() {
        final PasswordHash hash = new PasswordHash(HASH_VALIDO);
        assertFalse(hash.toString().contains("aaaa"));
        assertTrue(hash.toString().contains("****"));
    }

    @Test
    void usuarioNoExponeElHashAlImprimirse() {
        final Usuario usuario = new Usuario(1, Correo.de("a@x.com"), new PasswordHash(HASH_VALIDO), Rol.PACIENTE,
                true, false, 0, null, null, LocalDateTime.now());
        assertFalse(usuario.toString().contains(HASH_VALIDO));
        assertFalse(usuario.toString().contains("$argon2id$"));
    }

    @Test
    void usuarioEstaBloqueadoSoloMientrasNoPasaLaFecha() {
        final LocalDateTime ahora = LocalDateTime.of(2027, 1, 1, 10, 0);
        final Usuario bloqueado = new Usuario(1, Correo.de("a@x.com"), new PasswordHash(HASH_VALIDO), Rol.PACIENTE,
                true, false, 5, ahora.plusMinutes(10), null, ahora);
        assertTrue(bloqueado.estaBloqueado(ahora));
        assertFalse(bloqueado.estaBloqueado(ahora.plusMinutes(11)));
        final Usuario libre = new Usuario(1, Correo.de("a@x.com"), new PasswordHash(HASH_VALIDO), Rol.PACIENTE,
                true, false, 0, null, null, ahora);
        assertFalse(libre.estaBloqueado(ahora));
    }

    @Test
    void tipoDeSangreSeBuscaPorEtiqueta() {
        assertEquals(TipoSangre.AB_NEGATIVO, TipoSangre.desdeEtiqueta("AB-"));
        assertEquals("O+", TipoSangre.O_POSITIVO.etiqueta());
        assertThrows(ValidacionException.class, () -> TipoSangre.desdeEtiqueta("Z+"));
        assertThrows(ValidacionException.class, () -> TipoSangre.desdeEtiqueta("-Tipo de sangre-"));
    }

    @Test
    void soloLasCitasNoCanceladasOcupanLaFranja() {
        assertTrue(EstadoCita.PENDIENTE.ocupaFranja());
        assertTrue(EstadoCita.EN_CURSO.ocupaFranja());
        assertTrue(EstadoCita.FINALIZADA.ocupaFranja());
        assertFalse(EstadoCita.CANCELADA.ocupaFranja());
    }
}
