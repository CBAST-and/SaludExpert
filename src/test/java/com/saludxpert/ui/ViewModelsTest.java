package com.saludxpert.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.Cedula;
import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.Genero;
import com.saludxpert.dominio.NuevoPaciente;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.PasswordHash;
import com.saludxpert.dominio.Rol;
import com.saludxpert.dominio.Telefono;
import com.saludxpert.dominio.TipoSangre;
import com.saludxpert.dominio.Usuario;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.Sesion;
import com.saludxpert.servicios.CredencialesInvalidasException;
import com.saludxpert.servicios.CuentaBloqueadaException;
import com.saludxpert.ui.vm.CambioPasswordViewModel;
import com.saludxpert.ui.vm.LoginViewModel;
import com.saludxpert.ui.vm.PrimerArranqueViewModel;
import com.saludxpert.ui.vm.RegistroViewModel;
import com.saludxpert.ui.vm.Resultado;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** La lógica de las pantallas se prueba sola, sin abrir ninguna ventana. */
class ViewModelsTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2027, 1, 10, 10, 0);

    private static Sesion sesion(final boolean debeCambiar) {
        return new Sesion(1, Correo.de("ana@correo.com"), Rol.PACIENTE, 7L, debeCambiar, AHORA);
    }

    private static String mensaje(final Resultado<?> r) {
        return assertInstanceOf(Resultado.Fallo.class, r).mensaje();
    }

    // ------------------------------------------------------------------------------ login

    @Test
    void elLoginExigeCorreoYContrasenaSinLlamarAlServicio() {
        final List<String> llamadas = new ArrayList<>();
        final LoginViewModel vm = new LoginViewModel((c, p) -> {
            llamadas.add(c);
            return sesion(false);
        });
        assertEquals("Escribe tu correo y tu contraseña.", mensaje(vm.iniciar()));
        vm.correo().set("ana@correo.com");
        assertEquals("Escribe tu correo y tu contraseña.", mensaje(vm.iniciar()));
        vm.correo().set("   ");
        vm.password().set("algo");
        assertEquals("Escribe tu correo y tu contraseña.", mensaje(vm.iniciar()));
        assertTrue(llamadas.isEmpty());
    }

    @Test
    void elLoginRecortaElCorreoPeroNoLaContrasena() {
        final List<String> recibido = new ArrayList<>();
        final LoginViewModel vm = new LoginViewModel((c, p) -> {
            recibido.add(c);
            recibido.add(p);
            return sesion(false);
        });
        vm.correo().set("  ana@correo.com ");
        vm.password().set(" clave con espacios ");
        final Resultado<Sesion> r = vm.iniciar();
        assertEquals(sesion(false), assertInstanceOf(Resultado.Exito.class, r).valor());
        assertEquals(List.of("ana@correo.com", " clave con espacios "), recibido);
    }

    @Test
    void elLoginMuestraElMensajeDelServicioParaCredencialesYBloqueo() {
        final LoginViewModel malas = new LoginViewModel((c, p) -> {
            throw new CredencialesInvalidasException();
        });
        malas.correo().set("ana@correo.com");
        malas.password().set("x");
        assertEquals("Correo o contraseña incorrectos.", mensaje(malas.iniciar()));

        final LoginViewModel bloqueada = new LoginViewModel((c, p) -> {
            throw new CuentaBloqueadaException(AHORA.plusMinutes(15));
        });
        bloqueada.correo().set("ana@correo.com");
        bloqueada.password().set("x");
        assertTrue(mensaje(bloqueada.iniciar()).contains("10:15"));
    }

    @Test
    void elLoginNuncaMuestraDetallesTecnicosAlUsuario() {
        final LoginViewModel bd = new LoginViewModel((c, p) -> {
            throw new DbException("SELECT secreto FROM usuarios falló", new RuntimeException("jdbc:mysql://servidor"));
        });
        bd.correo().set("ana@correo.com");
        bd.password().set("x");
        final String m1 = mensaje(bd.iniciar());
        assertFalse(m1.contains("SELECT") || m1.contains("jdbc"));
        assertTrue(m1.contains("base de datos"));

        final LoginViewModel raro = new LoginViewModel((c, p) -> {
            throw new IllegalStateException("detalle interno");
        });
        raro.correo().set("ana@correo.com");
        raro.password().set("x");
        final String m2 = mensaje(raro.iniciar());
        assertFalse(m2.contains("detalle interno"));
        assertEquals("Ocurrió un error inesperado. Intenta de nuevo.", m2);
    }

    // ------------------------------------------------------------------ primer arranque

    private static Usuario admin() {
        return new Usuario(1, Correo.de("jefe@saludxpert.com"),
                new PasswordHash("$argon2id$v=19$m=64,t=1,p=1$" + "a".repeat(22) + "$" + "a".repeat(43)),
                Rol.ADMIN, true, false, 0, null, null, AHORA);
    }

    @Test
    void elPrimerArranqueValidaLoBasicoAntesDeLlamarAlServicio() {
        final List<String> llamadas = new ArrayList<>();
        final PrimerArranqueViewModel vm = new PrimerArranqueViewModel((c, p) -> {
            llamadas.add(c);
            return admin();
        });
        assertEquals("Escribe el correo del administrador.", mensaje(vm.crear()));
        vm.correo().set("jefe@saludxpert.com");
        assertEquals("Escribe una contraseña.", mensaje(vm.crear()));
        vm.password().set("Jefatura-Segura-2027");
        assertEquals("Las contraseñas no coinciden.", mensaje(vm.crear()));
        vm.confirmacion().set("Jefatura-Segura-2028");
        assertEquals("Las contraseñas no coinciden.", mensaje(vm.crear()));
        assertTrue(llamadas.isEmpty());

        vm.confirmacion().set("Jefatura-Segura-2027");
        assertEquals(admin(), assertInstanceOf(Resultado.Exito.class, vm.crear()).valor());
        assertEquals(List.of("jefe@saludxpert.com"), llamadas);
    }

    @Test
    void elPrimerArranqueMuestraLosMensajesDeValidacionDelDominio() {
        final PrimerArranqueViewModel vm = new PrimerArranqueViewModel((c, p) -> {
            throw new ValidacionException("La contraseña debe combinar letras y números.");
        });
        vm.correo().set("jefe@saludxpert.com");
        vm.password().set("12345678901");
        vm.confirmacion().set("12345678901");
        assertEquals("La contraseña debe combinar letras y números.", mensaje(vm.crear()));
        assertTrue(PrimerArranqueViewModel.REQUISITOS_PASSWORD.contains("10 caracteres"));
    }

    @Test
    void elPrimerArranqueNoFiltraErroresTecnicos() {
        final PrimerArranqueViewModel vm = new PrimerArranqueViewModel((c, p) -> {
            throw new DbException("detalle", null);
        });
        vm.correo().set("jefe@saludxpert.com");
        vm.password().set("Jefatura-Segura-2027");
        vm.confirmacion().set("Jefatura-Segura-2027");
        final String m = mensaje(vm.crear());
        assertFalse(m.contains("detalle"));
        assertTrue(m.contains("base de datos"));
    }

    // -------------------------------------------------------------------- cambio de clave

    @Test
    void elCambioDeContrasenaValidaLoBasicoYDevuelveLaSesionActualizada() {
        final Sesion temporal = sesion(true);
        final List<String> recibido = new ArrayList<>();
        final CambioPasswordViewModel vm = new CambioPasswordViewModel(temporal, (s, actual, nueva) -> {
            recibido.add(actual);
            recibido.add(nueva);
            return s.conDebeCambiarPassword(false);
        });
        assertEquals("Escribe tu contraseña actual.", mensaje(vm.cambiar()));
        vm.actual().set("Temporal-123");
        assertEquals("Escribe la contraseña nueva.", mensaje(vm.cambiar()));
        vm.nueva().set("Nueva-Clave-2028");
        assertEquals("Las contraseñas nuevas no coinciden.", mensaje(vm.cambiar()));
        assertTrue(recibido.isEmpty());

        vm.confirmacion().set("Nueva-Clave-2028");
        final Sesion tras = (Sesion) assertInstanceOf(Resultado.Exito.class, vm.cambiar()).valor();
        assertFalse(tras.debeCambiarPassword());
        assertEquals(List.of("Temporal-123", "Nueva-Clave-2028"), recibido);
    }

    @Test
    void elCambioDeContrasenaMuestraLosMensajesDelServicioYNoLosTecnicos() {
        final CambioPasswordViewModel debil = new CambioPasswordViewModel(sesion(true), (s, a, n) -> {
            throw new ValidacionException("La contraseña es demasiado común. Elige otra.");
        });
        debil.actual().set("a");
        debil.nueva().set("b");
        debil.confirmacion().set("b");
        assertEquals("La contraseña es demasiado común. Elige otra.", mensaje(debil.cambiar()));

        final CambioPasswordViewModel roto = new CambioPasswordViewModel(sesion(true), (s, a, n) -> {
            throw new IllegalStateException("detalle interno");
        });
        roto.actual().set("a");
        roto.nueva().set("b");
        roto.confirmacion().set("b");
        assertEquals("Ocurrió un error inesperado. Intenta de nuevo.", mensaje(roto.cambiar()));
    }

    // ------------------------------------------------------------------------- registro

    private static Paciente paciente() {
        return new Paciente(1L, 2L, "Ana", "Pérez", Cedula.de("00112345678"), Telefono.de("8095551234"),
                Genero.FEMENINO, LocalDate.of(1990, 5, 20), null, null, null, null, null, null, null, AHORA);
    }

    /** Un registro con todo lo obligatorio completo; cada prueba cambia solo lo que quiere comprobar. */
    private static RegistroViewModel registroListo(final RegistroViewModel.RegistroPaciente servicio) {
        final RegistroViewModel vm = new RegistroViewModel(servicio);
        vm.correo().set("  ana@correo.com ");
        vm.password().set("Clave-Segura-2027");
        vm.confirmacion().set("Clave-Segura-2027");
        vm.nombre().set("  Ana ");
        vm.apellido().set("Pérez");
        vm.cedula().set("001-1234567-8");
        vm.telefono().set("(809) 555-1234");
        vm.genero().set(Genero.FEMENINO);
        vm.fechaNacimiento().set(LocalDate.of(1990, 5, 20));
        return vm;
    }

    @Test
    void elRegistroExigeCorreoContrasenaYConfirmacionSinLlamarAlServicio() {
        final List<String> llamadas = new ArrayList<>();
        final RegistroViewModel vm = new RegistroViewModel((c, p, d) -> {
            llamadas.add(c);
            return paciente();
        });
        assertEquals("Escribe tu correo.", mensaje(vm.registrar()));
        vm.correo().set("   ");
        assertEquals("Escribe tu correo.", mensaje(vm.registrar()));
        vm.correo().set("ana@correo.com");
        assertEquals("Escribe una contraseña.", mensaje(vm.registrar()));
        vm.password().set("Clave-Segura-2027");
        assertEquals("Las contraseñas no coinciden.", mensaje(vm.registrar()));
        vm.confirmacion().set("Clave-Segura-2028");
        assertEquals("Las contraseñas no coinciden.", mensaje(vm.registrar()));
        assertTrue(llamadas.isEmpty());
    }

    @Test
    void elRegistroConvierteLoEscritoEnLosTiposDelDominio() {
        final List<String> textos = new ArrayList<>();
        final List<NuevoPaciente> recibidos = new ArrayList<>();
        final RegistroViewModel vm = registroListo((c, p, d) -> {
            textos.add(c);
            textos.add(p);
            recibidos.add(d);
            return paciente();
        });
        vm.estatura().set(" 165 ");
        vm.peso().set("154,5");
        vm.tipoSangre().set(TipoSangre.O_POSITIVO);
        vm.seguro().set("  Senasa ");
        vm.direccion().set("Calle 1, Santo Domingo");
        vm.enfermedades().set("Asma");
        vm.antecedentes().set("Ninguno");

        assertEquals(paciente(), assertInstanceOf(Resultado.Exito.class, vm.registrar()).valor());
        assertEquals(List.of("ana@correo.com", "Clave-Segura-2027"), textos);
        final NuevoPaciente datos = recibidos.get(0);
        assertEquals("Ana", datos.nombre());
        assertEquals("Pérez", datos.apellido());
        assertEquals("00112345678", datos.cedula().valor());
        assertEquals("8095551234", datos.telefono().valor());
        assertEquals(Genero.FEMENINO, datos.genero());
        assertEquals(LocalDate.of(1990, 5, 20), datos.fechaNacimiento());
        assertEquals(Integer.valueOf(165), datos.estaturaCm());
        assertEquals(new BigDecimal("154.50"), datos.pesoLb());
        assertEquals(TipoSangre.O_POSITIVO, datos.tipoSangre());
        assertEquals("Senasa", datos.nombreSeguro());
        assertEquals("Calle 1, Santo Domingo", datos.direccion());
        assertEquals("Asma", datos.enfermedades());
        assertEquals("Ninguno", datos.antecedentes());
    }

    @Test
    void elRegistroEnviaLosDatosOpcionalesVaciosComoNulos() {
        final List<NuevoPaciente> recibido = new ArrayList<>();
        final RegistroViewModel vm = registroListo((c, p, d) -> {
            recibido.add(d);
            return paciente();
        });
        vm.estatura().set("   ");
        vm.seguro().set("");
        assertInstanceOf(Resultado.Exito.class, vm.registrar());
        final NuevoPaciente datos = recibido.get(0);
        assertNull(datos.estaturaCm());
        assertNull(datos.pesoLb());
        assertNull(datos.tipoSangre());
        assertNull(datos.nombreSeguro());
        assertNull(datos.direccion());
        assertNull(datos.enfermedades());
        assertNull(datos.antecedentes());
    }

    @Test
    void elRegistroPideElGeneroYLaFechaSinLlamarAlServicio() {
        final List<String> llamadas = new ArrayList<>();
        final RegistroViewModel vm = registroListo((c, p, d) -> {
            llamadas.add(c);
            return paciente();
        });
        vm.genero().set(null);
        assertEquals("Selecciona tu género.", mensaje(vm.registrar()));
        vm.genero().set(Genero.MASCULINO);
        vm.fechaNacimiento().set(null);
        assertEquals("La fecha de nacimiento es obligatoria.", mensaje(vm.registrar()));
        assertTrue(llamadas.isEmpty());
    }

    @Test
    void elRegistroMuestraLosMensajesDelDominioParaCedulaTelefonoYMedidas() {
        final List<String> llamadas = new ArrayList<>();
        final RegistroViewModel vm = registroListo((c, p, d) -> {
            llamadas.add(c);
            return paciente();
        });
        vm.cedula().set("123");
        assertEquals("La cédula debe tener 11 dígitos.", mensaje(vm.registrar()));
        vm.cedula().set("00112345678");
        vm.telefono().set("");
        assertEquals("El teléfono es obligatorio.", mensaje(vm.registrar()));
        vm.telefono().set("8095551234");
        vm.estatura().set("alto");
        assertEquals("La estatura debe ser un número entero, en centímetros.", mensaje(vm.registrar()));
        vm.estatura().set("500");
        assertEquals("La estatura debe estar entre 30 y 260 cm.", mensaje(vm.registrar()));
        vm.estatura().set("");
        vm.peso().set("pesado");
        assertEquals("El peso debe ser un número, en libras.", mensaje(vm.registrar()));
        vm.peso().set("5000");
        assertEquals("El peso debe estar entre 1 y 700 libras.", mensaje(vm.registrar()));
        assertTrue(llamadas.isEmpty());
    }

    @Test
    void elRegistroMuestraLosMensajesDelServicioYNoLosTecnicos() {
        final RegistroViewModel repetido = registroListo((c, p, d) -> {
            throw new ValidacionException("Ya existe una cuenta con ese correo.");
        });
        assertEquals("Ya existe una cuenta con ese correo.", mensaje(repetido.registrar()));

        final RegistroViewModel bd = registroListo((c, p, d) -> {
            throw new DbException("INSERT INTO usuarios falló", null);
        });
        final String m1 = mensaje(bd.registrar());
        assertFalse(m1.contains("INSERT"));
        assertTrue(m1.contains("base de datos"));

        final RegistroViewModel roto = registroListo((c, p, d) -> {
            throw new IllegalStateException("detalle interno");
        });
        assertEquals("Ocurrió un error inesperado. Intenta de nuevo.", mensaje(roto.registrar()));
    }
}
