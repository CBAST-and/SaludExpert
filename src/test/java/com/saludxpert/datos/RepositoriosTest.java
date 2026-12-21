package com.saludxpert.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.db.AbstractDatabaseTest;
import com.saludxpert.db.ClaveDuplicadaException;
import com.saludxpert.dominio.Cedula;
import com.saludxpert.dominio.Cita;
import com.saludxpert.dominio.CitaDetalle;
import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.Especialidad;
import com.saludxpert.dominio.EstadoCita;
import com.saludxpert.dominio.NuevaCita;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.Recepcionista;
import com.saludxpert.dominio.Rol;
import com.saludxpert.dominio.TipoSangre;
import com.saludxpert.dominio.Usuario;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Prueba cada repositorio contra una base real. Ver {@link AbstractDatabaseTest}. */
class RepositoriosTest extends AbstractDatabaseTest {

    private UsuarioRepositorio usuarios;
    private EspecialidadRepositorio especialidades;
    private PacienteRepositorio pacientes;
    private DoctorRepositorio doctores;
    private RecepcionistaRepositorio recepcionistas;
    private CitaRepositorio citas;

    @BeforeEach
    void crearRepositorios() {
        usuarios = new UsuarioRepositorio(jdbc);
        especialidades = new EspecialidadRepositorio(jdbc);
        pacientes = new PacienteRepositorio(jdbc);
        doctores = new DoctorRepositorio(jdbc);
        recepcionistas = new RecepcionistaRepositorio(jdbc);
        citas = new CitaRepositorio(jdbc);
    }

    private Paciente crearPaciente(final String correo, final String cedula) {
        final Usuario u = usuarios.insertar(Datos.usuario(correo, Rol.PACIENTE));
        return pacientes.insertar(u.id(), Datos.pacienteCompleto(cedula));
    }

    private Doctor crearDoctor(final String correo, final String cedula) {
        final Usuario u = usuarios.insertar(Datos.usuario(correo, Rol.DOCTOR));
        final Especialidad cardio = especialidades.buscarPorNombre("Cardiología").orElseThrow();
        return doctores.insertar(u.id(), Datos.doctor(cedula, cardio.id()));
    }

    // ------------------------------------------------------------------ usuarios

    @Test
    void usuarioSeInsertaYSeBuscaIgnorandoMayusculas() {
        final Usuario creado = usuarios.insertar(Datos.usuario("Ana@Correo.com", Rol.PACIENTE));
        assertEquals("ana@correo.com", creado.correo().valor());
        assertEquals(Rol.PACIENTE, creado.rol());
        assertTrue(creado.activo());
        assertFalse(creado.debeCambiarPassword());
        assertEquals(0, creado.intentosFallidos());
        assertNull(creado.bloqueadoHasta());
        assertNotNull(creado.creadoEn());
        assertEquals(creado.id(), usuarios.buscarPorCorreo(Correo.de("ANA@CORREO.COM")).orElseThrow().id());
        assertEquals(creado.id(), usuarios.buscarPorId(creado.id()).orElseThrow().id());
        assertTrue(usuarios.existeCorreo(Correo.de("ana@correo.com")));
        assertFalse(usuarios.existeCorreo(Correo.de("otra@correo.com")));
        assertEquals(Optional.empty(), usuarios.buscarPorCorreo(Correo.de("nadie@correo.com")));
    }

    @Test
    void correoDuplicadoSeRechazaComoClaveDuplicada() {
        usuarios.insertar(Datos.usuario("ana@correo.com", Rol.PACIENTE));
        assertThrows(ClaveDuplicadaException.class,
                () -> usuarios.insertar(Datos.usuario("ANA@correo.com", Rol.DOCTOR)));
    }

    @Test
    void intentosFallidosBloqueanLaCuentaAlLlegarAlMaximoYElAccesoLosBorra() {
        final Usuario u = usuarios.insertar(Datos.usuario("ana@correo.com", Rol.PACIENTE));
        final LocalDateTime ahora = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
        final LocalDateTime hasta = ahora.plusMinutes(15);

        usuarios.registrarIntentoFallido(u.id(), 3, hasta);
        usuarios.registrarIntentoFallido(u.id(), 3, hasta);
        Usuario tras2 = usuarios.buscarPorId(u.id()).orElseThrow();
        assertEquals(2, tras2.intentosFallidos());
        assertNull(tras2.bloqueadoHasta());
        assertFalse(tras2.estaBloqueado(ahora));

        usuarios.registrarIntentoFallido(u.id(), 3, hasta);
        final Usuario tras3 = usuarios.buscarPorId(u.id()).orElseThrow();
        assertEquals(3, tras3.intentosFallidos());
        assertEquals(hasta, tras3.bloqueadoHasta());
        assertTrue(tras3.estaBloqueado(ahora));

        usuarios.registrarAccesoExitoso(u.id(), ahora);
        final Usuario tras = usuarios.buscarPorId(u.id()).orElseThrow();
        assertEquals(0, tras.intentosFallidos());
        assertNull(tras.bloqueadoHasta());
        assertEquals(ahora, tras.ultimoAcceso());
    }

    @Test
    void cambiarPasswordLimpiaElBloqueoYMarcaElCambioObligatorio() {
        final Usuario u = usuarios.insertar(Datos.usuario("ana@correo.com", Rol.PACIENTE));
        usuarios.registrarIntentoFallido(u.id(), 1, LocalDateTime.now().plusMinutes(5));
        usuarios.cambiarPassword(u.id(), new com.saludxpert.dominio.PasswordHash("$argon2id$v=19$m=65536,t=3,p=1$" + "b".repeat(22) + "$" + "b".repeat(43)), true);
        final Usuario tras = usuarios.buscarPorId(u.id()).orElseThrow();
        assertEquals("$argon2id$v=19$m=65536,t=3,p=1$" + "b".repeat(22) + "$" + "b".repeat(43), tras.passwordHash().valor());
        assertTrue(tras.debeCambiarPassword());
        assertEquals(0, tras.intentosFallidos());
        assertNull(tras.bloqueadoHasta());
    }

    @Test
    void lasCuentasSeDesactivanYNoSeBorran() {
        final Usuario u = usuarios.insertar(Datos.usuario("ana@correo.com", Rol.PACIENTE));
        assertTrue(usuarios.establecerActivo(u.id(), false));
        assertFalse(usuarios.buscarPorId(u.id()).orElseThrow().activo());
        assertTrue(usuarios.establecerActivo(u.id(), true));
        assertTrue(usuarios.buscarPorId(u.id()).orElseThrow().activo());
        assertFalse(usuarios.establecerActivo(999_999, false));
    }

    @Test
    void usuariosSeListanPorRol() {
        usuarios.insertar(Datos.usuario("b@x.com", Rol.DOCTOR));
        usuarios.insertar(Datos.usuario("a@x.com", Rol.DOCTOR));
        usuarios.insertar(Datos.usuario("c@x.com", Rol.ADMIN));
        final List<Usuario> docs = usuarios.listarPorRol(Rol.DOCTOR);
        assertEquals(2, docs.size());
        assertEquals("a@x.com", docs.get(0).correo().valor());
        assertEquals(1, usuarios.listarPorRol(Rol.ADMIN).size());
        assertTrue(usuarios.listarPorRol(Rol.RECEPCIONISTA).isEmpty());
    }

    // ------------------------------------------------------------ especialidades

    @Test
    void especialidadesSembradasSeListanOrdenadasYSeBuscanSinAcentos() {
        final List<Especialidad> todas = especialidades.listar();
        assertEquals(10, todas.size());
        assertEquals("Cardiología", todas.get(0).nombre());
        assertEquals("Cardiología", especialidades.buscarPorNombre("cardiologia").orElseThrow().nombre());
        assertTrue(especialidades.buscarPorNombre("Alergología").isEmpty());
    }

    @Test
    void especialidadNuevaYDuplicada() {
        final Especialidad nueva = especialidades.insertar("  Alergología ", "  ");
        assertEquals("Alergología", nueva.nombre());
        assertNull(nueva.descripcion());
        assertThrows(ClaveDuplicadaException.class, () -> especialidades.insertar("alergologia", null));
        assertEquals(11, especialidades.listar().size());
    }

    // ------------------------------------------------------------------ pacientes

    @Test
    void pacienteSeGuardaYSeLeeConTodosSusCampos() {
        final Paciente p = crearPaciente("ana@x.com", "00112345678");
        assertEquals("Ana", p.nombre());
        assertEquals("Pérez", p.apellido());
        assertEquals("00112345678", p.cedula().valor());
        assertEquals("8095551234", p.telefono().valor());
        assertEquals(LocalDate.of(1990, 5, 17), p.fechaNacimiento());
        assertEquals(165, p.estaturaCm());
        assertEquals(new BigDecimal("150.55"), p.pesoLb());
        assertEquals(TipoSangre.O_POSITIVO, p.tipoSangre());
        assertEquals("ARS Semma", p.nombreSeguro());
        assertEquals("Calle Duarte #5, Higüey", p.direccion());
        assertEquals("Hipertensión", p.enfermedades());
        assertEquals("Cirugía de apéndice en 2015", p.antecedentes());
        assertNotNull(p.registradoEn());
    }

    @Test
    void pacienteConSoloLosCamposObligatoriosDejaLosDemasEnNull() {
        final Usuario u = usuarios.insertar(Datos.usuario("beto@x.com", Rol.PACIENTE));
        final Paciente p = pacientes.insertar(u.id(), Datos.pacienteMinimo("00198765432"));
        assertNull(p.estaturaCm());
        assertNull(p.pesoLb());
        assertNull(p.tipoSangre());
        assertNull(p.nombreSeguro());
        assertNull(p.direccion());
        assertNull(p.enfermedades());
        assertNull(p.antecedentes());
    }

    @Test
    void pacienteSeBuscaPorUsuarioYPorCedulaYSeListaOrdenado() {
        final Paciente ana = crearPaciente("ana@x.com", "00112345678");
        final Usuario ub = usuarios.insertar(Datos.usuario("beto@x.com", Rol.PACIENTE));
        pacientes.insertar(ub.id(), Datos.pacienteMinimo("00198765432"));
        assertEquals(ana.id(), pacientes.buscarPorUsuarioId(ana.usuarioId()).orElseThrow().id());
        assertEquals(ana.id(), pacientes.buscarPorCedula(Cedula.de("001-1234567-8")).orElseThrow().id());
        assertTrue(pacientes.buscarPorCedula(Cedula.de("00100000000")).isEmpty());
        final List<Paciente> lista = pacientes.listar();
        assertEquals(2, lista.size());
        assertEquals("Díaz", lista.get(0).apellido());
    }

    @Test
    void cedulaDuplicadaYCuentaConDosPerfilesSeRechazan() {
        final Paciente ana = crearPaciente("ana@x.com", "00112345678");
        final Usuario otro = usuarios.insertar(Datos.usuario("otro@x.com", Rol.PACIENTE));
        assertThrows(ClaveDuplicadaException.class, () -> pacientes.insertar(otro.id(), Datos.pacienteMinimo("00112345678")));
        assertThrows(ClaveDuplicadaException.class, () -> pacientes.insertar(ana.usuarioId(), Datos.pacienteMinimo("00155555555")));
    }

    // ------------------------------------------------------------ doctores / recepción

    @Test
    void doctorSeGuardaConSuEspecialidad() {
        final Doctor d = crearDoctor("luis@doctor.saludxpert.com", "00212345678");
        assertEquals("Luis Gómez", d.nombreCompleto());
        assertEquals("Cardiología", d.especialidad().nombre());
        assertEquals(LocalDate.of(1985, 6, 15), d.fechaNacimiento());
        assertEquals(d.id(), doctores.buscarPorUsuarioId(d.usuarioId()).orElseThrow().id());
        assertEquals(1, doctores.listarPorEspecialidad(d.especialidad().id()).size());
        assertTrue(doctores.listarPorEspecialidad(999_999).isEmpty());
    }

    @Test
    void busquedaDeDoctorNoDistingueAcentosNiMayusculasYNoUsaComodines() {
        crearDoctor("luis@doctor.saludxpert.com", "00212345678");
        assertEquals(1, doctores.buscar("gomez").size());
        assertEquals(1, doctores.buscar("LUIS GÓ").size());
        assertEquals(1, doctores.buscar("").size());
        assertTrue(doctores.buscar("%").isEmpty());
        assertTrue(doctores.buscar("_").isEmpty());
        assertTrue(doctores.buscar("Pérez").isEmpty());
    }

    @Test
    void doctorConEspecialidadInexistenteSeRechaza() {
        final Usuario u = usuarios.insertar(Datos.usuario("luis@doctor.saludxpert.com", Rol.DOCTOR));
        assertThrows(com.saludxpert.db.DbException.class, () -> doctores.insertar(u.id(), Datos.doctor("00212345678", 999_999)));
    }

    @Test
    void recepcionistaSeGuardaYSeBusca() {
        final Usuario u = usuarios.insertar(Datos.usuario("rita@recepcionista.saludxpert.com", Rol.RECEPCIONISTA));
        final Recepcionista r = recepcionistas.insertar(u.id(), Datos.recepcionista("00312345678"));
        assertEquals("Rita Mora", r.nombreCompleto());
        assertEquals(r.id(), recepcionistas.buscarPorUsuarioId(u.id()).orElseThrow().id());
        assertEquals(1, recepcionistas.listar().size());
        assertEquals(1, recepcionistas.buscar("mora").size());
        assertTrue(recepcionistas.buscar("%").isEmpty());
    }

    // ---------------------------------------------------------------------- citas

    private static final LocalDate DIA = LocalDate.of(2027, 1, 15);

    private NuevaCita cita(final Paciente p, final Doctor d, final LocalDate fecha, final LocalTime hora) {
        return new NuevaCita(p.id(), d.id(), fecha, hora, "Control");
    }

    @Test
    void citaNuevaQuedaPendiente() {
        final Paciente p = crearPaciente("ana@x.com", "00112345678");
        final Doctor d = crearDoctor("luis@doctor.saludxpert.com", "00212345678");
        final Cita c = citas.insertar(cita(p, d, DIA, LocalTime.of(10, 0)));
        assertEquals(EstadoCita.PENDIENTE, c.estado());
        assertEquals(DIA, c.fecha());
        assertEquals(LocalTime.of(10, 0), c.hora());
        assertEquals("Control", c.motivo());
        assertNull(c.motivoCancelacion());
        assertNotNull(c.creadaEn());
    }

    @Test
    void laMismaFranjaNoSePuedeReservarDosVecesPeroSiTrasCancelar() {
        final Paciente p1 = crearPaciente("ana@x.com", "00112345678");
        final Usuario u2 = usuarios.insertar(Datos.usuario("beto@x.com", Rol.PACIENTE));
        final Paciente p2 = pacientes.insertar(u2.id(), Datos.pacienteMinimo("00198765432"));
        final Doctor d = crearDoctor("luis@doctor.saludxpert.com", "00212345678");

        final Cita primera = citas.insertar(cita(p1, d, DIA, LocalTime.of(10, 0)));
        assertThrows(ClaveDuplicadaException.class, () -> citas.insertar(cita(p2, d, DIA, LocalTime.of(10, 0))));

        assertTrue(citas.actualizarEstado(primera.id(), EstadoCita.CANCELADA, "  El paciente no puede asistir "));
        final Cita cancelada = citas.buscarPorId(primera.id()).orElseThrow();
        assertEquals(EstadoCita.CANCELADA, cancelada.estado());
        assertEquals("El paciente no puede asistir", cancelada.motivoCancelacion());

        citas.insertar(cita(p2, d, DIA, LocalTime.of(10, 0)));
        assertTrue(citas.franjaOcupada(d.id(), DIA, LocalTime.of(10, 0)));
    }

    @Test
    void unPacienteNoPuedeTenerDosCitasALaMismaHora() {
        final Paciente p = crearPaciente("ana@x.com", "00112345678");
        final Doctor d1 = crearDoctor("luis@doctor.saludxpert.com", "00212345678");
        final Usuario u2 = usuarios.insertar(Datos.usuario("marta@doctor.saludxpert.com", Rol.DOCTOR));
        final Doctor d2 = doctores.insertar(u2.id(), Datos.doctor("00255555555", d1.especialidad().id()));
        citas.insertar(cita(p, d1, DIA, LocalTime.of(10, 0)));
        assertThrows(ClaveDuplicadaException.class, () -> citas.insertar(cita(p, d2, DIA, LocalTime.of(10, 0))));
        citas.insertar(cita(p, d2, DIA, LocalTime.of(10, 30)));
    }

    @Test
    void horasOcupadasIgnoranLasCanceladasYEstanOrdenadas() {
        final Paciente p = crearPaciente("ana@x.com", "00112345678");
        final Doctor d = crearDoctor("luis@doctor.saludxpert.com", "00212345678");
        citas.insertar(cita(p, d, DIA, LocalTime.of(14, 30)));
        final Cita aCancelar = citas.insertar(cita(p, d, DIA, LocalTime.of(9, 0)));
        citas.insertar(cita(p, d, DIA, LocalTime.of(7, 30)));
        citas.insertar(cita(p, d, DIA.plusDays(1), LocalTime.of(8, 0)));
        citas.actualizarEstado(aCancelar.id(), EstadoCita.CANCELADA, null);

        assertEquals(List.of(LocalTime.of(7, 30), LocalTime.of(14, 30)), citas.horasOcupadas(d.id(), DIA));
        assertFalse(citas.franjaOcupada(d.id(), DIA, LocalTime.of(9, 0)));
        assertFalse(citas.franjaOcupada(d.id(), DIA, LocalTime.of(11, 0)));
    }

    @Test
    void listadosTraenLosNombresQueMuestraLaInterfaz() {
        final Paciente p = crearPaciente("ana@x.com", "00112345678");
        final Doctor d = crearDoctor("luis@doctor.saludxpert.com", "00212345678");
        citas.insertar(cita(p, d, DIA, LocalTime.of(10, 0)));
        citas.insertar(cita(p, d, DIA.plusDays(7), LocalTime.of(8, 0)));
        citas.insertar(cita(p, d, DIA, LocalTime.of(9, 0)));

        final List<CitaDetalle> delPaciente = citas.listarPorPaciente(p.id());
        assertEquals(3, delPaciente.size());
        assertEquals(DIA.plusDays(7), delPaciente.get(0).cita().fecha());
        assertEquals("Ana Pérez", delPaciente.get(0).pacienteNombre());
        assertEquals("Luis Gómez", delPaciente.get(0).doctorNombre());
        assertEquals("Cardiología", delPaciente.get(0).especialidad());

        final List<CitaDetalle> agenda = citas.listarPorDoctorYFecha(d.id(), DIA);
        assertEquals(List.of(LocalTime.of(9, 0), LocalTime.of(10, 0)),
                agenda.stream().map(x -> x.cita().hora()).toList());
        assertEquals(2, citas.listarPorFecha(DIA).size());
        assertTrue(citas.listarPorFecha(DIA.minusDays(1)).isEmpty());
        assertTrue(citas.listarPorPaciente(999_999).isEmpty());
    }

    @Test
    void elMotivoSoloSeGuardaAlCancelarYElEstadoDeUnaCitaInexistenteDevuelveFalse() {
        final Paciente p = crearPaciente("ana@x.com", "00112345678");
        final Doctor d = crearDoctor("luis@doctor.saludxpert.com", "00212345678");
        final Cita c = citas.insertar(cita(p, d, DIA, LocalTime.of(10, 0)));
        assertTrue(citas.actualizarEstado(c.id(), EstadoCita.EN_CURSO, "esto no se guarda"));
        final Cita enCurso = citas.buscarPorId(c.id()).orElseThrow();
        assertEquals(EstadoCita.EN_CURSO, enCurso.estado());
        assertNull(enCurso.motivoCancelacion());
        assertFalse(citas.actualizarEstado(999_999, EstadoCita.FINALIZADA, null));
    }

    @Test
    void reprogramarMueveSoloCitasPendientesYRespetaLasFranjasOcupadas() {
        final Paciente p = crearPaciente("ana@x.com", "00112345678");
        final Doctor d = crearDoctor("luis@doctor.saludxpert.com", "00212345678");
        final Cita a = citas.insertar(cita(p, d, DIA, LocalTime.of(10, 0)));
        citas.insertar(cita(p, d, DIA, LocalTime.of(11, 0)));

        assertTrue(citas.reprogramar(a.id(), DIA.plusDays(1), LocalTime.of(8, 0)));
        final Cita movida = citas.buscarPorId(a.id()).orElseThrow();
        assertEquals(DIA.plusDays(1), movida.fecha());
        assertEquals(LocalTime.of(8, 0), movida.hora());
        assertFalse(citas.franjaOcupada(d.id(), DIA, LocalTime.of(10, 0)));

        assertThrows(ClaveDuplicadaException.class, () -> citas.reprogramar(a.id(), DIA, LocalTime.of(11, 0)));

        citas.actualizarEstado(a.id(), EstadoCita.FINALIZADA, null);
        assertFalse(citas.reprogramar(a.id(), DIA.plusDays(2), LocalTime.of(9, 0)));
        assertFalse(citas.reprogramar(999_999, DIA, LocalTime.of(9, 0)));
    }

    @Test
    void elPacienteNoPuedeTenerOtraCitaActivaALaMismaHoraPeroUnaCanceladaNoCuenta() {
        final Paciente p = crearPaciente("ana@x.com", "00112345678");
        final Doctor d = crearDoctor("luis@doctor.saludxpert.com", "00212345678");
        final Cita c = citas.insertar(cita(p, d, DIA, LocalTime.of(10, 0)));
        assertTrue(citas.franjaOcupadaPorPaciente(p.id(), DIA, LocalTime.of(10, 0), 0));
        assertFalse(citas.franjaOcupadaPorPaciente(p.id(), DIA, LocalTime.of(10, 0), c.id()),
                "La propia cita se puede excluir (al reprogramarla)");
        assertFalse(citas.franjaOcupadaPorPaciente(p.id(), DIA, LocalTime.of(10, 30), 0));
        citas.cambiarEstado(c.id(), EstadoCita.PENDIENTE, EstadoCita.CANCELADA, "x");
        assertFalse(citas.franjaOcupadaPorPaciente(p.id(), DIA, LocalTime.of(10, 0), 0));
    }

    @Test
    void sePuedenContarLasCitasPendientesDeUnPacienteYLasActivasDelCentro() {
        final Paciente p = crearPaciente("ana@x.com", "00112345678");
        final Doctor d = crearDoctor("luis@doctor.saludxpert.com", "00212345678");
        final Cita a = citas.insertar(cita(p, d, DIA, LocalTime.of(10, 0)));
        final Cita b = citas.insertar(cita(p, d, DIA.plusDays(1), LocalTime.of(10, 0)));
        final Cita vieja = citas.insertar(cita(p, d, DIA.minusDays(10), LocalTime.of(10, 0)));
        final Cita cancelada = citas.insertar(cita(p, d, DIA.plusDays(2), LocalTime.of(10, 0)));
        citas.cambiarEstado(cancelada.id(), EstadoCita.PENDIENTE, EstadoCita.CANCELADA, "x");

        assertEquals(2, citas.contarPendientesDePaciente(p.id(), DIA));
        assertEquals(3, citas.contarPendientesDePaciente(p.id(), DIA.minusDays(30)));
        assertEquals(0, citas.contarPendientesDePaciente(999_999, DIA));

        assertEquals(2, citas.contarActivasDesde(DIA));
        citas.cambiarEstado(a.id(), EstadoCita.PENDIENTE, EstadoCita.EN_CURSO, null);
        assertEquals(2, citas.contarActivasDesde(DIA), "En curso sigue siendo activa");
        citas.cambiarEstado(a.id(), EstadoCita.EN_CURSO, EstadoCita.FINALIZADA, null);
        assertEquals(1, citas.contarActivasDesde(DIA));
        assertEquals(b.id(), citas.listarPorDoctorYFecha(d.id(), DIA.plusDays(1)).get(0).cita().id());
        assertNotNull(vieja);
    }

    @Test
    void cambiarEstadoSoloActuaSiLaCitaSigueEnElEstadoEsperado() {
        final Paciente p = crearPaciente("ana@x.com", "00112345678");
        final Doctor d = crearDoctor("luis@doctor.saludxpert.com", "00212345678");
        final Cita c = citas.insertar(cita(p, d, DIA, LocalTime.of(10, 0)));

        assertFalse(citas.cambiarEstado(c.id(), EstadoCita.EN_CURSO, EstadoCita.FINALIZADA, null),
                "Estaba pendiente, no en curso");
        assertEquals(EstadoCita.PENDIENTE, citas.buscarPorId(c.id()).orElseThrow().estado());

        assertTrue(citas.cambiarEstado(c.id(), EstadoCita.PENDIENTE, EstadoCita.CANCELADA, "  Motivo "));
        assertEquals("Motivo", citas.buscarPorId(c.id()).orElseThrow().motivoCancelacion());
        assertFalse(citas.cambiarEstado(c.id(), EstadoCita.PENDIENTE, EstadoCita.EN_CURSO, null),
                "Ya no estaba pendiente");
        assertEquals(EstadoCita.CANCELADA, citas.buscarPorId(c.id()).orElseThrow().estado());
        assertFalse(citas.cambiarEstado(999_999, EstadoCita.PENDIENTE, EstadoCita.EN_CURSO, null));
    }
}
