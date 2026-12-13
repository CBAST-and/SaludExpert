package com.saludxpert.servicios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.datos.Datos;
import com.saludxpert.db.AbstractDatabaseTest;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.Especialidad;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class DirectorioServicioTest extends AbstractDatabaseTest {

    private ContextoDePrueba ctx;
    private Sesion admin;
    private Sesion sesionAna;
    private Sesion sesionLuis;
    private Sesion sesionRita;
    private Doctor luis;
    private Doctor marta;
    private Doctor pedro;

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
        final Especialidad pediatria = ctx.especialidades.buscarPorNombre("Pediatría").orElseThrow();
        pedro = ctx.registro.registrarDoctor(admin, "pedro@doctor.saludxpert.com",
                Datos.doctor(ctx.cedulaNueva(), pediatria.id())).perfil();
        final var r = ctx.registrarRecepcionista(admin, "rita@recepcionista.saludxpert.com");
        sesionRita = ctx.activar("rita@recepcionista.saludxpert.com", r.passwordTemporal());
    }

    @Test
    void cualquierPersonaConSesionVeLasEspecialidadesYLosDoctores() {
        for (final Sesion s : List.of(sesionAna, sesionLuis, sesionRita, admin)) {
            assertEquals(10, ctx.directorio.especialidades(s).size());
            assertEquals(3, ctx.directorio.doctores(s).size());
        }
        assertEquals("Cardiología", ctx.directorio.especialidades(sesionAna).get(0).nombre());
    }

    @Test
    void elDirectorioSoloMuestraNombreYEspecialidadDeCadaDoctor() {
        assertEquals(List.of("id", "nombre", "apellidos", "especialidad"),
                Arrays.stream(DoctorPublico.class.getRecordComponents()).map(RecordComponent::getName).toList());
        final DoctorPublico d = ctx.directorio.doctor(sesionAna, luis.id()).orElseThrow();
        assertEquals("Luis Gómez", d.nombreCompleto());
        assertEquals("Cardiología", d.especialidad().nombre());
    }

    @Test
    void sePuedeFiltrarPorEspecialidad() {
        final long cardiologia = luis.especialidad().id();
        final List<Long> ids = ctx.directorio.doctoresDeEspecialidad(sesionAna, cardiologia).stream().map(DoctorPublico::id).toList();
        assertEquals(2, ids.size());
        assertTrue(ids.containsAll(List.of(luis.id(), marta.id())));
        assertEquals(List.of(pedro.id()), ctx.directorio.doctoresDeEspecialidad(sesionAna, pedro.especialidad().id())
                .stream().map(DoctorPublico::id).toList());
        assertTrue(ctx.directorio.doctoresDeEspecialidad(sesionAna, 999_999).isEmpty());
    }

    @Test
    void losDoctoresDesactivadosNoAparecenNiSePuedenConsultar() {
        ctx.cuentas.desactivar(admin, marta.usuarioId());
        final List<Long> ids = ctx.directorio.doctores(sesionAna).stream().map(DoctorPublico::id).toList();
        assertEquals(2, ids.size());
        assertFalse(ids.contains(marta.id()));
        assertEquals(1, ctx.directorio.doctoresDeEspecialidad(sesionAna, luis.especialidad().id()).size());
        assertTrue(ctx.directorio.doctor(sesionAna, marta.id()).isEmpty());
        assertTrue(ctx.directorio.doctor(sesionAna, 999_999).isEmpty());
        assertEquals(3, ctx.personal.doctores(admin).size(), "El administrador sigue viéndolos a todos");
    }

    @Test
    void conUnaContrasenaTemporalNoSeConsultaElDirectorio() {
        final var nuevo = ctx.registrarDoctorConCuenta(admin, "nuevo@doctor.saludxpert.com");
        final Sesion temporal = ctx.autenticacion.iniciarSesion("nuevo@doctor.saludxpert.com", nuevo.passwordTemporal());
        assertThrows(AccesoDenegadoException.class, () -> ctx.directorio.doctores(temporal));
        assertThrows(AccesoDenegadoException.class, () -> ctx.directorio.especialidades(temporal));
        assertThrows(NullPointerException.class, () -> ctx.directorio.doctores(null));
    }
}
