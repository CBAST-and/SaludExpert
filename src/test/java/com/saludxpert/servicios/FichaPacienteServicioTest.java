package com.saludxpert.servicios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.db.AbstractDatabaseTest;
import com.saludxpert.db.DbException;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.Cita;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.EstadoCita;
import com.saludxpert.dominio.NuevaCita;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.RegistroAuditoria;
import com.saludxpert.dominio.TipoSangre;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FichaPacienteServicioTest extends AbstractDatabaseTest {

    private ContextoDePrueba ctx;
    private Sesion admin;
    private Paciente ana;
    private Paciente beto;
    private Sesion sesionAna;
    private Sesion sesionBeto;
    private Sesion doctorConCita;
    private Sesion doctorSinCita;
    private Sesion recepcion;
    private Cita citaDeAna;

    @BeforeEach
    void prepararEscenario() {
        ctx = new ContextoDePrueba(jdbc);
        admin = ctx.sesionAdmin();
        ana = ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        beto = ctx.registrarPaciente("beto@correo.com", ContextoDePrueba.CLAVE);
        sesionAna = ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE);
        sesionBeto = ctx.autenticacion.iniciarSesion("beto@correo.com", ContextoDePrueba.CLAVE);

        final CuentaCreada<Doctor> d1 = ctx.registrarDoctorConCuenta(admin, "luis@doctor.saludxpert.com");
        final CuentaCreada<Doctor> d2 = ctx.registrarDoctorConCuenta(admin, "marta@doctor.saludxpert.com");
        doctorConCita = ctx.autenticacion.iniciarSesion("luis@doctor.saludxpert.com", d1.passwordTemporal());
        doctorSinCita = ctx.autenticacion.iniciarSesion("marta@doctor.saludxpert.com", d2.passwordTemporal());
        final var r = ctx.registrarRecepcionista(admin, "rita@recepcionista.saludxpert.com");
        recepcion = ctx.autenticacion.iniciarSesion("rita@recepcionista.saludxpert.com", r.passwordTemporal());

        citaDeAna = ctx.citas.insertar(new NuevaCita(ana.id(), d1.perfil().id(), LocalDate.of(2027, 2, 1),
                LocalTime.of(10, 0), "Control"));
    }

    private List<RegistroAuditoria> consultas() {
        return ctx.auditoriaRepo.listarRecientes(100).stream()
                .filter(l -> l.accion() == AccionAuditoria.CONSULTA_FICHA_CLINICA).toList();
    }

    @Test
    void elPacienteVeSuFichaCompletaSinQueQuedeAuditado() {
        final FichaPaciente ficha = ctx.fichas.ver(sesionAna, ana.id());
        assertTrue(ficha.incluyeDatosClinicos());
        assertEquals("Ana", ficha.basicos().nombre());
        assertEquals(TipoSangre.O_POSITIVO, ficha.clinicos().tipoSangre());
        assertEquals("Hipertensión", ficha.clinicos().enfermedades());
        assertEquals(165, ficha.clinicos().estaturaCm());
        assertTrue(consultas().isEmpty());
    }

    @Test
    void unPacienteNoPuedeVerLaFichaDeOtro() {
        assertThrows(AccesoDenegadoException.class, () -> ctx.fichas.ver(sesionBeto, ana.id()));
        assertThrows(AccesoDenegadoException.class, () -> ctx.fichas.ver(sesionAna, beto.id()));
        assertThrows(AccesoDenegadoException.class, () -> ctx.fichas.ver(sesionAna, 999_999));
    }

    @Test
    void elDoctorConUnaCitaVeLaFichaCompletaYLaConsultaQuedaAuditada() {
        final FichaPaciente ficha = ctx.fichas.ver(doctorConCita, ana.id());
        assertTrue(ficha.incluyeDatosClinicos());
        assertEquals("Cirugía de apéndice en 2015", ficha.clinicos().antecedentes());

        final List<RegistroAuditoria> lineas = consultas();
        assertEquals(1, lineas.size());
        assertEquals(doctorConCita.usuarioId(), lineas.get(0).usuarioId());
        assertEquals(ana.id(), lineas.get(0).entidadId());
        assertEquals("pacientes", lineas.get(0).entidad());
        assertNull(lineas.get(0).detalle(), "La auditoría no debe copiar datos de salud");
    }

    @Test
    void cadaConsultaDelDoctorDejaSuPropiaLineaDeAuditoria() {
        ctx.fichas.ver(doctorConCita, ana.id());
        ctx.fichas.ver(doctorConCita, ana.id());
        assertEquals(2, consultas().size());
    }

    @Test
    void unDoctorSinCitaConElPacienteNoVeNada() {
        assertThrows(AccesoDenegadoException.class, () -> ctx.fichas.ver(doctorSinCita, ana.id()));
        assertThrows(AccesoDenegadoException.class, () -> ctx.fichas.ver(doctorConCita, beto.id()));
        assertTrue(consultas().isEmpty());
    }

    @Test
    void elDoctorRecibeElMismoErrorSiElPacienteExisteOno() {
        final String existente = assertThrows(AccesoDenegadoException.class,
                () -> ctx.fichas.ver(doctorSinCita, ana.id())).getMessage();
        final String inexistente = assertThrows(AccesoDenegadoException.class,
                () -> ctx.fichas.ver(doctorSinCita, 999_999)).getMessage();
        assertEquals(existente, inexistente);
    }

    @Test
    void unaCitaCanceladaYaNoDaAccesoALaFicha() {
        ctx.citas.actualizarEstado(citaDeAna.id(), EstadoCita.CANCELADA, "El paciente no asistirá");
        assertThrows(AccesoDenegadoException.class, () -> ctx.fichas.ver(doctorConCita, ana.id()));
    }

    @Test
    void recepcionSoloVeLosDatosBasicos() {
        final FichaPaciente ficha = ctx.fichas.ver(recepcion, ana.id());
        assertFalse(ficha.incluyeDatosClinicos());
        assertNull(ficha.clinicos());
        assertEquals("Ana", ficha.basicos().nombre());
        assertEquals("ARS Semma", ficha.basicos().nombreSeguro());
        assertEquals(ana.cedula(), ficha.basicos().cedula());
        assertThrows(ValidacionException.class, () -> ctx.fichas.ver(recepcion, 999_999));
    }

    @Test
    void elAdministradorNoVeDatosDePacientes() {
        assertThrows(AccesoDenegadoException.class, () -> ctx.fichas.ver(admin, ana.id()));
    }

    @Test
    void siNoSePuedeAuditarNoSeEntreganLosDatosClinicos() {
        jdbc.update("DROP TABLE auditoria", ps -> { });
        assertThrows(DbException.class, () -> ctx.fichas.ver(doctorConCita, ana.id()));
        // Quien ve su propia ficha no depende de la auditoría.
        assertTrue(ctx.fichas.ver(sesionAna, ana.id()).incluyeDatosClinicos());
    }
}
