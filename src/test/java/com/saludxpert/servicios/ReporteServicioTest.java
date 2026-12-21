package com.saludxpert.servicios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.datos.Datos;
import com.saludxpert.db.AbstractDatabaseTest;
import com.saludxpert.dominio.Cita;
import com.saludxpert.dominio.CitasPorDia;
import com.saludxpert.dominio.CitasPorDoctor;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.EstadoCita;
import com.saludxpert.dominio.NuevaCita;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.Recepcionista;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ReporteServicioTest extends AbstractDatabaseTest {

    private static final LocalDate DIA_1 = LocalDate.of(2027, 2, 1);
    private static final LocalDate DIA_2 = LocalDate.of(2027, 2, 2);

    private ContextoDePrueba ctx;
    private Sesion admin;
    private Sesion doctor;
    private Sesion recepcion;
    private Sesion paciente;

    @BeforeEach
    void prepararEscenario() {
        ctx = new ContextoDePrueba(jdbc);
        admin = ctx.sesionAdmin();
        final Paciente ana = ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        paciente = ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE);

        final CuentaCreada<Doctor> luis = ctx.registrarDoctorConCuenta(admin, "luis@doctor.saludxpert.com");
        // A different specialty, so the two doctors are distinguishable in the report
        // (the test data helper gives every doctor the same name).
        final CuentaCreada<Doctor> marta = ctx.registro.registrarDoctor(admin, "marta@doctor.saludxpert.com",
                Datos.doctor(ctx.cedulaNueva(), ctx.especialidades.buscarPorNombre("Pediatría").orElseThrow().id()));
        doctor = ctx.activar("luis@doctor.saludxpert.com", luis.passwordTemporal());
        final CuentaCreada<Recepcionista> rita = ctx.registrarRecepcionista(admin,
                "rita@recepcionista.saludxpert.com");
        recepcion = ctx.activar("rita@recepcionista.saludxpert.com", rita.passwordTemporal());

        final Cita pendiente = ctx.citas.insertar(new NuevaCita(ana.id(), luis.perfil().id(), DIA_1,
                LocalTime.of(9, 0), "Control"));
        final Cita cancelada = ctx.citas.insertar(new NuevaCita(ana.id(), luis.perfil().id(), DIA_1,
                LocalTime.of(10, 0), "Control"));
        ctx.citas.cambiarEstado(cancelada.id(), EstadoCita.PENDIENTE, EstadoCita.CANCELADA, "No puede ir");
        final Cita atendida = ctx.citas.insertar(new NuevaCita(ana.id(), marta.perfil().id(), DIA_2,
                LocalTime.of(9, 0), "Control"));
        ctx.citas.cambiarEstado(atendida.id(), EstadoCita.PENDIENTE, EstadoCita.EN_CURSO, null);
        ctx.citas.cambiarEstado(atendida.id(), EstadoCita.EN_CURSO, EstadoCita.FINALIZADA, null);
        assertEquals(EstadoCita.PENDIENTE, pendiente.estado());
    }

    @Test
    void elAdministradorVeLasCitasPorDoctorYPorDia() {
        final List<CitasPorDoctor> doctores = ctx.reporteServicio.porDoctor(admin, DIA_1, DIA_2);
        assertEquals(2, doctores.size());
        final CitasPorDoctor luis = doctores.stream()
                .filter(d -> d.especialidad().equals("Cardiología")).findFirst().orElseThrow();
        assertEquals(2, luis.total());
        assertEquals(1, luis.canceladas());
        assertEquals(0, luis.atendidas());
        final CitasPorDoctor marta = doctores.stream()
                .filter(d -> d.especialidad().equals("Pediatría")).findFirst().orElseThrow();
        assertEquals(1, marta.total());
        assertEquals(0, marta.canceladas());
        assertEquals(1, marta.atendidas());

        final List<CitasPorDia> dias = ctx.reporteServicio.porDia(admin, DIA_1, DIA_2);
        assertEquals(List.of(new CitasPorDia(DIA_1, 2, 1), new CitasPorDia(DIA_2, 1, 0)), dias);
    }

    @Test
    void elRangoSeFiltra() {
        final List<CitasPorDoctor> soloDia2 = ctx.reporteServicio.porDoctor(admin, DIA_2, DIA_2);
        assertEquals(1, soloDia2.size());
        assertEquals(1, soloDia2.get(0).total());
        assertTrue(ctx.reporteServicio.porDia(admin, DIA_2.plusDays(5), DIA_2.plusDays(6)).isEmpty());
    }

    @Test
    void soloElAdministradorVeLosReportes() {
        assertThrows(AccesoDenegadoException.class, () -> ctx.reporteServicio.porDoctor(doctor, DIA_1, DIA_2));
        assertThrows(AccesoDenegadoException.class, () -> ctx.reporteServicio.porDia(recepcion, DIA_1, DIA_2));
        assertThrows(AccesoDenegadoException.class, () -> ctx.reporteServicio.porDia(paciente, DIA_1, DIA_2));
    }

    @Test
    void elRangoInvalidoSeRechazaConMensaje() {
        assertThrows(ValidacionException.class, () -> ctx.reporteServicio.porDoctor(admin, null, DIA_2));
        assertThrows(ValidacionException.class, () -> ctx.reporteServicio.porDia(admin, DIA_2, DIA_1));
    }
}
