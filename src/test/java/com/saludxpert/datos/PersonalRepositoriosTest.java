package com.saludxpert.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.db.AbstractDatabaseTest;
import com.saludxpert.db.ClaveDuplicadaException;
import com.saludxpert.db.DbException;
import com.saludxpert.dominio.CambiosDoctor;
import com.saludxpert.dominio.CambiosPerfilPaciente;
import com.saludxpert.dominio.CambiosRecepcionista;
import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.Especialidad;
import com.saludxpert.dominio.Genero;
import com.saludxpert.dominio.NuevaCita;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.Recepcionista;
import com.saludxpert.dominio.Rol;
import com.saludxpert.dominio.Telefono;
import com.saludxpert.dominio.TipoSangre;
import com.saludxpert.dominio.Usuario;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Consultas y ediciones del personal, búsqueda de pacientes y mantenimiento de especialidades. */
class PersonalRepositoriosTest extends AbstractDatabaseTest {

    private UsuarioRepositorio usuarios;
    private EspecialidadRepositorio especialidades;
    private PacienteRepositorio pacientes;
    private DoctorRepositorio doctores;
    private RecepcionistaRepositorio recepcionistas;
    private CitaRepositorio citas;
    private int contador;

    @BeforeEach
    void crearRepositorios() {
        usuarios = new UsuarioRepositorio(jdbc);
        especialidades = new EspecialidadRepositorio(jdbc);
        pacientes = new PacienteRepositorio(jdbc);
        doctores = new DoctorRepositorio(jdbc);
        recepcionistas = new RecepcionistaRepositorio(jdbc);
        citas = new CitaRepositorio(jdbc);
    }

    private String cedula() {
        contador++;
        return String.format("00%09d", 300_000_000 + contador);
    }

    private Especialidad esp(final String nombre) {
        return especialidades.buscarPorNombre(nombre).orElseThrow();
    }

    private Doctor doctor(final String correo, final String nombreEspecialidad) {
        final Usuario u = usuarios.insertar(Datos.usuario(correo, Rol.DOCTOR));
        return doctores.insertar(u.id(), Datos.doctor(cedula(), esp(nombreEspecialidad).id()));
    }

    private Paciente paciente(final String correo) {
        final Usuario u = usuarios.insertar(Datos.usuario(correo, Rol.PACIENTE));
        return pacientes.insertar(u.id(), Datos.pacienteCompleto(cedula()));
    }

    // -------------------------------------------------------------------------------- doctores

    @Test
    void elDoctorTraeSuCorreoYSiLaCuentaEstaActiva() {
        final Doctor d = doctor("luis@doctor.saludxpert.com", "Cardiología");
        assertEquals(Correo.de("luis@doctor.saludxpert.com"), d.correo());
        assertTrue(d.activo());
        usuarios.establecerActivo(d.usuarioId(), false);
        assertFalse(doctores.buscarPorId(d.id()).orElseThrow().activo());
    }

    @Test
    void losListadosParaAgendarSoloIncluyenDoctoresActivos() {
        final Doctor luis = doctor("luis@doctor.saludxpert.com", "Cardiología");
        final Doctor marta = doctor("marta@doctor.saludxpert.com", "Cardiología");
        final Doctor pedro = doctor("pedro@doctor.saludxpert.com", "Pediatría");
        usuarios.establecerActivo(marta.usuarioId(), false);

        assertEquals(3, doctores.listar().size(), "El administrador ve a todos");
        assertEquals(List.of(luis.id(), pedro.id()), doctores.listarActivos().stream().map(Doctor::id).sorted().toList());
        assertEquals(List.of(luis.id()), doctores.listarActivosPorEspecialidad(esp("Cardiología").id()).stream().map(Doctor::id).toList());
        assertEquals(2, doctores.listarPorEspecialidad(esp("Cardiología").id()).size());
        assertEquals(1, doctores.listarActivosPorEspecialidad(esp("Pediatría").id()).size());
    }

    @Test
    void sePuedenContarLosDoctoresDeUnaEspecialidad() {
        doctor("luis@doctor.saludxpert.com", "Cardiología");
        doctor("marta@doctor.saludxpert.com", "Cardiología");
        assertEquals(2, doctores.contarPorEspecialidad(esp("Cardiología").id()));
        assertEquals(0, doctores.contarPorEspecialidad(esp("Pediatría").id()));
    }

    @Test
    void sePuedenActualizarLosDatosDeUnDoctorSinTocarSuIdentidad() {
        final Doctor d = doctor("luis@doctor.saludxpert.com", "Cardiología");
        final boolean hecho = doctores.actualizar(d.id(), new CambiosDoctor("Luisa", "Gómez Ñ", Telefono.de("8297778888"),
                Genero.FEMENINO, null, esp("Pediatría").id()));
        assertTrue(hecho);
        final Doctor tras = doctores.buscarPorId(d.id()).orElseThrow();
        assertEquals("Luisa", tras.nombre());
        assertEquals("Gómez Ñ", tras.apellidos());
        assertEquals("8297778888", tras.telefono().valor());
        assertEquals(Genero.FEMENINO, tras.genero());
        assertEquals(null, tras.fechaNacimiento());
        assertEquals("Pediatría", tras.especialidad().nombre());
        assertEquals(d.cedula(), tras.cedula());
        assertEquals(d.correo(), tras.correo());
        assertFalse(doctores.actualizar(999_999, new CambiosDoctor("A", "B", Telefono.de("8297778888"), Genero.FEMENINO, null, 1)));
    }

    @Test
    void sePuedeActualizarSoloElTelefonoDeUnDoctor() {
        final Doctor d = doctor("luis@doctor.saludxpert.com", "Cardiología");
        assertTrue(doctores.actualizarTelefono(d.id(), Telefono.de("8090001111")));
        assertEquals("8090001111", doctores.buscarPorId(d.id()).orElseThrow().telefono().valor());
        assertEquals(d.nombre(), doctores.buscarPorId(d.id()).orElseThrow().nombre());
        assertFalse(doctores.actualizarTelefono(999_999, Telefono.de("8090001111")));
    }

    // ----------------------------------------------------------------------------- recepcionistas

    @Test
    void laRecepcionistaTraeCorreoYEstadoYSePuedeEditar() {
        final Usuario u = usuarios.insertar(Datos.usuario("rita@recepcionista.saludxpert.com", Rol.RECEPCIONISTA));
        final Recepcionista r = recepcionistas.insertar(u.id(), Datos.recepcionista(cedula()));
        assertEquals(Correo.de("rita@recepcionista.saludxpert.com"), r.correo());
        assertTrue(r.activo());

        assertTrue(recepcionistas.actualizar(r.id(), new CambiosRecepcionista("Rosa", "Mora", Telefono.de("8294445555"),
                Genero.FEMENINO, LocalDate.of(1994, 1, 10))));
        final Recepcionista tras = recepcionistas.buscarPorId(r.id()).orElseThrow();
        assertEquals("Rosa", tras.nombre());
        assertEquals(LocalDate.of(1994, 1, 10), tras.fechaNacimiento());
        assertEquals(r.cedula(), tras.cedula());
        assertTrue(recepcionistas.actualizarTelefono(r.id(), Telefono.de("8091112222")));
        assertEquals("8091112222", recepcionistas.buscarPorId(r.id()).orElseThrow().telefono().valor());
        assertFalse(recepcionistas.actualizar(999_999, new CambiosRecepcionista("A", "B", Telefono.de("8291112222"), Genero.FEMENINO, null)));

        usuarios.establecerActivo(u.id(), false);
        assertFalse(recepcionistas.buscarPorId(r.id()).orElseThrow().activo());
        assertEquals(1, recepcionistas.listar().size());
    }

    // ------------------------------------------------------------------- búsqueda de pacientes

    @Test
    void sePuedeBuscarUnPacientePorNombreSinAcentosNiMayusculas() {
        final Paciente ana = paciente("ana@x.com");
        final Usuario ub = usuarios.insertar(Datos.usuario("beto@x.com", Rol.PACIENTE));
        final Paciente beto = pacientes.insertar(ub.id(), Datos.pacienteMinimo(cedula()));

        assertEquals(List.of(ana.id()), pacientes.buscar("perez", 50).stream().map(Paciente::id).toList());
        assertEquals(List.of(ana.id()), pacientes.buscar("  ANA pé ", 50).stream().map(Paciente::id).toList());
        assertEquals(List.of(beto.id()), pacientes.buscar("beto diaz", 50).stream().map(Paciente::id).toList());
        assertTrue(pacientes.buscar("nadie", 50).isEmpty());
    }

    @Test
    void laBusquedaNoTrataLosComodinesComoComodines() {
        paciente("ana@x.com");
        assertTrue(pacientes.buscar("%", 50).isEmpty());
        assertTrue(pacientes.buscar("_", 50).isEmpty());
        assertTrue(pacientes.buscar("A_a", 50).isEmpty());
        assertTrue(pacientes.buscar("|", 50).isEmpty());
    }

    @Test
    void siElTextoSonNumerosSeBuscaPorCedulaParcialConOSinGuiones() {
        final Usuario ua = usuarios.insertar(Datos.usuario("ana@x.com", Rol.PACIENTE));
        final Paciente ana = pacientes.insertar(ua.id(), Datos.pacienteCompleto("00112345678"));
        final Usuario ub = usuarios.insertar(Datos.usuario("beto@x.com", Rol.PACIENTE));
        final Paciente beto = pacientes.insertar(ub.id(), Datos.pacienteCompleto("00198765432"));

        assertEquals(List.of(ana.id()), pacientes.buscar("001-1234567-8", 50).stream().map(Paciente::id).toList());
        assertEquals(List.of(ana.id()), pacientes.buscar("12345", 50).stream().map(Paciente::id).toList());
        assertEquals(2, pacientes.buscar("001", 50).size());
        assertEquals(List.of(beto.id()), pacientes.buscar("98765432", 50).stream().map(Paciente::id).toList());
        assertTrue(pacientes.buscar("12", 50).isEmpty(), "Con menos de 3 dígitos no es una cédula: se busca por nombre");
    }

    @Test
    void laBusquedaRespetaElLimiteDeResultados() {
        for (int i = 0; i < 5; i++) {
            paciente("ana" + i + "@x.com");
        }
        assertEquals(5, pacientes.buscar("Ana", 50).size());
        assertEquals(2, pacientes.buscar("Ana", 2).size());
    }

    // ---------------------------------------------------------------------- perfil del paciente

    @Test
    void sePuedeActualizarElPerfilDelPacienteSinTocarSuIdentidad() {
        final Paciente p = paciente("ana@x.com");
        final boolean hecho = pacientes.actualizarPerfil(p.id(), new CambiosPerfilPaciente(Telefono.de("8296667777"), 172,
                new BigDecimal("140.25"), TipoSangre.AB_NEGATIVO, "Senasa", "Calle Nueva #1", "Asma", "Ninguno"));
        assertTrue(hecho);
        final Paciente tras = pacientes.buscarPorId(p.id()).orElseThrow();
        assertEquals("8296667777", tras.telefono().valor());
        assertEquals(172, tras.estaturaCm());
        assertEquals(new BigDecimal("140.25"), tras.pesoLb());
        assertEquals(TipoSangre.AB_NEGATIVO, tras.tipoSangre());
        assertEquals("Senasa", tras.nombreSeguro());
        assertEquals("Calle Nueva #1", tras.direccion());
        assertEquals("Asma", tras.enfermedades());
        assertEquals("Ninguno", tras.antecedentes());
        assertEquals(p.nombre(), tras.nombre());
        assertEquals(p.apellido(), tras.apellido());
        assertEquals(p.cedula(), tras.cedula());
        assertEquals(p.fechaNacimiento(), tras.fechaNacimiento());
        assertEquals(p.genero(), tras.genero());
    }

    @Test
    void actualizarElPerfilConCamposVaciosBorraEsosDatos() {
        final Paciente p = paciente("ana@x.com");
        pacientes.actualizarPerfil(p.id(), new CambiosPerfilPaciente(p.telefono(), null, null, null, null, null, null, null));
        final Paciente tras = pacientes.buscarPorId(p.id()).orElseThrow();
        assertEquals(null, tras.estaturaCm());
        assertEquals(null, tras.pesoLb());
        assertEquals(null, tras.tipoSangre());
        assertEquals(null, tras.enfermedades());
    }

    @Test
    void laEdicionDeUnPacienteNoAfectaAOtro() {
        final Paciente a = paciente("ana@x.com");
        final Paciente b = paciente("ana2@x.com");
        pacientes.actualizarTelefono(a.id(), Telefono.de("8090009999"));
        assertEquals("8090009999", pacientes.buscarPorId(a.id()).orElseThrow().telefono().valor());
        assertEquals(b.telefono(), pacientes.buscarPorId(b.id()).orElseThrow().telefono());
        assertFalse(pacientes.actualizarTelefono(999_999, Telefono.de("8090009999")));
        assertFalse(pacientes.actualizarPerfil(999_999, new CambiosPerfilPaciente(Telefono.de("8090009999"), null, null, null, null, null, null, null)));
    }

    // -------------------------------------------------------------------------- especialidades

    @Test
    void sePuedeCambiarElNombreYLaDescripcionDeUnaEspecialidad() {
        final Especialidad pediatria = esp("Pediatría");
        assertTrue(especialidades.actualizar(pediatria.id(), "  Pediatría general ", "  Niños y adolescentes "));
        final Especialidad tras = especialidades.buscarPorId(pediatria.id()).orElseThrow();
        assertEquals("Pediatría general", tras.nombre());
        assertEquals("Niños y adolescentes", tras.descripcion());
        assertTrue(especialidades.actualizar(pediatria.id(), "Pediatría general", null));
        assertEquals(null, especialidades.buscarPorId(pediatria.id()).orElseThrow().descripcion());
        assertFalse(especialidades.actualizar(999_999, "X", null));
    }

    @Test
    void noSePuedePonerUnNombreQueYaTieneOtraEspecialidad() {
        assertThrows(ClaveDuplicadaException.class, () -> especialidades.actualizar(esp("Pediatría").id(), "cardiologia", null));
    }

    @Test
    void unaEspecialidadSinDoctoresSeEliminaPeroUnaEnUsoNo() {
        final Especialidad nueva = especialidades.insertar("Alergología", null);
        assertTrue(especialidades.eliminar(nueva.id()));
        assertFalse(especialidades.eliminar(nueva.id()));
        assertTrue(especialidades.buscarPorId(nueva.id()).isEmpty());

        doctor("luis@doctor.saludxpert.com", "Cardiología");
        assertThrows(DbException.class, () -> especialidades.eliminar(esp("Cardiología").id()));
        assertTrue(especialidades.buscarPorNombre("Cardiología").isPresent());
    }

    // ----------------------------------------------------------------- citas activas de un doctor

    @Test
    void seCuentanLasCitasActivasDeUnDoctorDesdeUnaFecha() {
        final Doctor luis = doctor("luis@doctor.saludxpert.com", "Cardiología");
        final Doctor marta = doctor("marta@doctor.saludxpert.com", "Cardiología");
        final Paciente p = paciente("ana@x.com");
        final LocalDate hoy = LocalDate.of(2027, 1, 11);
        citas.insertar(new NuevaCita(p.id(), luis.id(), hoy, LocalTime.of(9, 0), "A"));
        citas.insertar(new NuevaCita(p.id(), luis.id(), hoy.plusDays(1), LocalTime.of(9, 0), "B"));
        citas.insertar(new NuevaCita(p.id(), luis.id(), hoy.minusDays(3), LocalTime.of(9, 0), "pasada"));
        final var cancelada = citas.insertar(new NuevaCita(p.id(), luis.id(), hoy.plusDays(2), LocalTime.of(9, 0), "C"));
        citas.cambiarEstado(cancelada.id(), com.saludxpert.dominio.EstadoCita.PENDIENTE,
                com.saludxpert.dominio.EstadoCita.CANCELADA, "x");
        citas.insertar(new NuevaCita(p.id(), marta.id(), hoy, LocalTime.of(10, 0), "otra doctora"));

        assertEquals(2, citas.contarActivasDeDoctorDesde(luis.id(), hoy));
        assertEquals(3, citas.contarActivasDeDoctorDesde(luis.id(), hoy.minusDays(10)));
        assertEquals(1, citas.contarActivasDeDoctorDesde(marta.id(), hoy));
        assertEquals(0, citas.contarActivasDeDoctorDesde(999_999, hoy));
    }
}
