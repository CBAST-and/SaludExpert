package com.saludxpert.servicios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.db.AbstractDatabaseTest;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.Cita;
import com.saludxpert.dominio.Consulta;
import com.saludxpert.dominio.ConsultaDetalle;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.EstadoCita;
import com.saludxpert.dominio.NuevaCita;
import com.saludxpert.dominio.NuevaConsulta;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.Recepcionista;
import com.saludxpert.dominio.RegistroAuditoria;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ConsultaServicioTest extends AbstractDatabaseTest {

    private ContextoDePrueba ctx;
    private Sesion admin;
    private Paciente ana;
    private Sesion sesionAna;
    private Sesion sesionBeto;
    private Sesion doctor;
    private Sesion otroDoctor;
    private Sesion recepcion;
    private Cita cita;

    @BeforeEach
    void prepararEscenario() {
        ctx = new ContextoDePrueba(jdbc);
        admin = ctx.sesionAdmin();
        ana = ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        ctx.registrarPaciente("beto@correo.com", ContextoDePrueba.CLAVE);
        sesionAna = ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE);
        sesionBeto = ctx.autenticacion.iniciarSesion("beto@correo.com", ContextoDePrueba.CLAVE);

        final CuentaCreada<Doctor> luis = ctx.registrarDoctorConCuenta(admin, "luis@doctor.saludxpert.com");
        final CuentaCreada<Doctor> marta = ctx.registrarDoctorConCuenta(admin, "marta@doctor.saludxpert.com");
        doctor = ctx.activar("luis@doctor.saludxpert.com", luis.passwordTemporal());
        otroDoctor = ctx.activar("marta@doctor.saludxpert.com", marta.passwordTemporal());
        final CuentaCreada<Recepcionista> rita = ctx.registrarRecepcionista(admin,
                "rita@recepcionista.saludxpert.com");
        recepcion = ctx.activar("rita@recepcionista.saludxpert.com", rita.passwordTemporal());

        cita = ctx.citas.insertar(new NuevaCita(ana.id(), luis.perfil().id(), LocalDate.of(2027, 2, 1),
                LocalTime.of(10, 0), "Control"));
        ctx.citas.cambiarEstado(cita.id(), EstadoCita.PENDIENTE, EstadoCita.EN_CURSO, null);
    }

    private List<RegistroAuditoria> registros() {
        return ctx.auditoriaRepo.listarRecientes(100).stream()
                .filter(l -> l.accion() == AccionAuditoria.REGISTRAR_CONSULTA).toList();
    }

    @Test
    void elDoctorRegistraLaConsultaDeUnaCitaEnCursoYQuedaAuditada() {
        final Consulta guardada = ctx.consultaServicio.registrar(doctor, cita.id(),
                new NuevaConsulta("Dolor de cabeza", "Reposo"));

        assertEquals(cita.id(), guardada.citaId());
        assertEquals("Dolor de cabeza", guardada.notas());
        assertEquals("Reposo", guardada.indicaciones());
        assertEquals(guardada, ctx.consultasRepo.buscarPorCita(cita.id()).orElseThrow());

        final List<RegistroAuditoria> lineas = registros();
        assertEquals(1, lineas.size());
        assertEquals(doctor.usuarioId(), lineas.get(0).usuarioId());
        assertEquals(guardada.id(), lineas.get(0).entidadId());
        assertEquals("consultas", lineas.get(0).entidad());
    }

    @Test
    void guardarDeNuevoReemplazaElTextoDeLaConsulta() {
        ctx.consultaServicio.registrar(doctor, cita.id(), new NuevaConsulta("Primera versión", null));
        final Consulta corregida = ctx.consultaServicio.registrar(doctor, cita.id(),
                new NuevaConsulta("Versión corregida", "Tomar agua"));

        assertEquals("Versión corregida", corregida.notas());
        assertEquals("Tomar agua", corregida.indicaciones());
        assertEquals(corregida, ctx.consultasRepo.buscarPorCita(cita.id()).orElseThrow());
        assertEquals(1, ctx.consultasRepo.listarPorPaciente(ana.id()).size());
        assertEquals(2, registros().size(), "cada escritura deja su línea de auditoría");
    }

    @Test
    void soloSeRegistraMientrasSeAtiendeLaCita() {
        final Cita pendiente = ctx.citas.insertar(new NuevaCita(ana.id(), otroDoctor.perfilIdObligatorio(),
                LocalDate.of(2027, 2, 2), LocalTime.of(9, 0), "Otra"));
        assertThrows(ValidacionException.class,
                () -> ctx.consultaServicio.registrar(otroDoctor, pendiente.id(), new NuevaConsulta("Notas", null)));

        ctx.citas.cambiarEstado(cita.id(), EstadoCita.EN_CURSO, EstadoCita.FINALIZADA, null);
        assertThrows(ValidacionException.class,
                () -> ctx.consultaServicio.registrar(doctor, cita.id(), new NuevaConsulta("Tarde", null)));
    }

    @Test
    void otroDoctorNoPuedeRegistrarNiLeerLaConsulta() {
        assertThrows(AccesoDenegadoException.class,
                () -> ctx.consultaServicio.registrar(otroDoctor, cita.id(), new NuevaConsulta("Ajeno", null)));
        assertThrows(AccesoDenegadoException.class, () -> ctx.consultaServicio.deCita(otroDoctor, cita.id()));
        assertThrows(AccesoDenegadoException.class,
                () -> ctx.consultaServicio.registrar(doctor, 999_999, new NuevaConsulta("Fantasma", null)));
        assertTrue(registros().isEmpty());
    }

    @Test
    void elPacienteLeeSusConsultasYSoloLasSuyas() {
        ctx.consultaServicio.registrar(doctor, cita.id(), new NuevaConsulta("Dolor de cabeza", "Reposo"));

        final List<ConsultaDetalle> propias = ctx.consultaServicio.misConsultas(sesionAna);
        assertEquals(1, propias.size());
        assertEquals("Dolor de cabeza", propias.get(0).consulta().notas());
        assertEquals("Luis Gómez", propias.get(0).doctorNombre());
        assertEquals("Cardiología", propias.get(0).especialidad());
        assertEquals(LocalDate.of(2027, 2, 1), propias.get(0).fecha());

        assertTrue(ctx.consultaServicio.deCita(sesionAna, cita.id()).isPresent());
        assertThrows(AccesoDenegadoException.class, () -> ctx.consultaServicio.deCita(sesionBeto, cita.id()));
        assertTrue(ctx.consultaServicio.misConsultas(sesionBeto).isEmpty());
    }

    @Test
    void recepcionYAdministradorNoVenConsultas() {
        ctx.consultaServicio.registrar(doctor, cita.id(), new NuevaConsulta("Dolor de cabeza", null));

        assertThrows(AccesoDenegadoException.class, () -> ctx.consultaServicio.misConsultas(recepcion));
        assertThrows(AccesoDenegadoException.class, () -> ctx.consultaServicio.deCita(admin, cita.id()));
        assertThrows(AccesoDenegadoException.class,
                () -> ctx.consultaServicio.registrar(recepcion, cita.id(), new NuevaConsulta("No", null)));
        assertThrows(AccesoDenegadoException.class, () -> ctx.consultaServicio.misConsultas(admin));
    }
}
