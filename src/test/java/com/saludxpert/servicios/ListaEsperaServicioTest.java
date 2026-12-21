package com.saludxpert.servicios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.db.AbstractDatabaseTest;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.EsperaDetalle;
import com.saludxpert.dominio.Especialidad;
import com.saludxpert.dominio.ListaEspera;
import com.saludxpert.dominio.NuevaEspera;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.Recepcionista;
import com.saludxpert.dominio.RegistroAuditoria;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Sesion;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ListaEsperaServicioTest extends AbstractDatabaseTest {

    private ContextoDePrueba ctx;
    private Sesion admin;
    private Sesion recepcion;
    private Sesion paciente;
    private Sesion doctor;
    private Paciente ana;
    private Doctor luis;
    private Especialidad cardio;
    private Especialidad pediatria;

    @BeforeEach
    void prepararEscenario() {
        ctx = new ContextoDePrueba(jdbc);
        admin = ctx.sesionAdmin();
        ana = ctx.registrarPaciente("ana@correo.com", ContextoDePrueba.CLAVE);
        paciente = ctx.autenticacion.iniciarSesion("ana@correo.com", ContextoDePrueba.CLAVE);

        final CuentaCreada<Doctor> cuentaLuis = ctx.registrarDoctorConCuenta(admin, "luis@doctor.saludxpert.com");
        luis = cuentaLuis.perfil();
        doctor = ctx.activar("luis@doctor.saludxpert.com", cuentaLuis.passwordTemporal());
        final CuentaCreada<Recepcionista> rita = ctx.registrarRecepcionista(admin,
                "rita@recepcionista.saludxpert.com");
        recepcion = ctx.activar("rita@recepcionista.saludxpert.com", rita.passwordTemporal());

        cardio = ctx.especialidades.buscarPorNombre("Cardiología").orElseThrow();
        pediatria = ctx.especialidades.buscarPorNombre("Pediatría").orElseThrow();
    }

    private List<RegistroAuditoria> registros() {
        return ctx.auditoriaRepo.listarRecientes(100).stream()
                .filter(l -> l.accion() == AccionAuditoria.LISTA_ESPERA_AGREGAR
                        || l.accion() == AccionAuditoria.LISTA_ESPERA_QUITAR)
                .toList();
    }

    @Test
    void recepcionAgregaYListaEnOrdenDeLlegada() {
        ctx.listaEspera.agregar(recepcion, new NuevaEspera(ana.id(), cardio.id(), luis.id(), "  Prefiere mañanas "));
        final List<EsperaDetalle> lista = ctx.listaEspera.listar(recepcion);

        assertEquals(1, lista.size());
        assertEquals("Ana Pérez", lista.get(0).pacienteNombre());
        assertEquals("Cardiología", lista.get(0).especialidad());
        assertEquals("Luis Gómez", lista.get(0).doctorNombre());
        assertEquals("Prefiere mañanas", lista.get(0).espera().nota());

        assertEquals(1, registros().size());
        assertEquals(AccionAuditoria.LISTA_ESPERA_AGREGAR, registros().get(0).accion());
        assertEquals(recepcion.usuarioId(), registros().get(0).usuarioId());
    }

    @Test
    void sinDoctorPreferidoSeAceptaCualquiera() {
        ctx.listaEspera.agregar(recepcion, new NuevaEspera(ana.id(), cardio.id(), null, null));
        final EsperaDetalle entrada = ctx.listaEspera.listar(recepcion).get(0);
        assertNull(entrada.doctorNombre());
        assertNull(entrada.espera().nota());
    }

    @Test
    void noSeRepiteElPacienteEnLaLista() {
        ctx.listaEspera.agregar(recepcion, new NuevaEspera(ana.id(), cardio.id(), null, null));
        assertThrows(ValidacionException.class,
                () -> ctx.listaEspera.agregar(recepcion, new NuevaEspera(ana.id(), pediatria.id(), null, null)));
        assertEquals(1, ctx.listaEspera.listar(recepcion).size());
    }

    @Test
    void elPacienteYElDoctorDebenExistirYSerCoherentes() {
        assertThrows(ValidacionException.class,
                () -> ctx.listaEspera.agregar(recepcion, new NuevaEspera(999_999, cardio.id(), null, null)));
        assertThrows(ValidacionException.class,
                () -> ctx.listaEspera.agregar(recepcion, new NuevaEspera(ana.id(), pediatria.id(), luis.id(), null)));

        ctx.cuentas.desactivar(admin, luis.usuarioId());
        assertThrows(ValidacionException.class,
                () -> ctx.listaEspera.agregar(recepcion, new NuevaEspera(ana.id(), cardio.id(), luis.id(), null)));
        assertTrue(ctx.listaEspera.listar(recepcion).isEmpty());
        assertTrue(registros().isEmpty());
    }

    @Test
    void recepcionQuitaEntradasYNoDosVecesLaMisma() {
        final ListaEspera entrada = ctx.listaEspera.agregar(recepcion, new NuevaEspera(ana.id(), cardio.id(), null, null));
        ctx.listaEspera.quitar(recepcion, entrada.id());
        assertTrue(ctx.listaEspera.listar(recepcion).isEmpty());
        assertThrows(ValidacionException.class, () -> ctx.listaEspera.quitar(recepcion, entrada.id()));

        final List<RegistroAuditoria> lineas = registros();
        assertEquals(2, lineas.size());
        assertEquals(AccionAuditoria.LISTA_ESPERA_QUITAR, lineas.get(0).accion());
        assertEquals(entrada.id(), lineas.get(0).entidadId());
    }

    @Test
    void soloRecepcionGestionaLaLista() {
        assertThrows(AccesoDenegadoException.class,
                () -> ctx.listaEspera.agregar(paciente, new NuevaEspera(ana.id(), cardio.id(), null, null)));
        assertThrows(AccesoDenegadoException.class, () -> ctx.listaEspera.listar(doctor));
        assertThrows(AccesoDenegadoException.class, () -> ctx.listaEspera.listar(admin));
        assertThrows(AccesoDenegadoException.class, () -> ctx.listaEspera.quitar(paciente, 1));
        assertTrue(registros().isEmpty());
    }
}
