package com.saludxpert.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.Cedula;
import com.saludxpert.dominio.CitasPorDia;
import com.saludxpert.dominio.CitasPorDoctor;
import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.DiaCerrado;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.Especialidad;
import com.saludxpert.dominio.Genero;
import com.saludxpert.dominio.NuevaEspecialidad;
import com.saludxpert.dominio.NuevaRecepcionista;
import com.saludxpert.dominio.NuevoDoctor;
import com.saludxpert.dominio.PasswordHash;
import com.saludxpert.dominio.Recepcionista;
import com.saludxpert.dominio.RegistroAuditoria;
import com.saludxpert.dominio.Rol;
import com.saludxpert.dominio.Telefono;
import com.saludxpert.dominio.TramoHorario;
import com.saludxpert.dominio.Usuario;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.Sesion;
import com.saludxpert.servicios.CuentaCreada;
import com.saludxpert.ui.vm.AuditoriaViewModel;
import com.saludxpert.ui.vm.DiasCerradosViewModel;
import com.saludxpert.ui.vm.EspecialidadesViewModel;
import com.saludxpert.ui.vm.HorarioDoctorAdminViewModel;
import com.saludxpert.ui.vm.PersonalAdminViewModel;
import com.saludxpert.ui.vm.ReportesViewModel;
import com.saludxpert.ui.vm.Resultado;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The admin screens' logic is tested on its own, without opening any window. */
class AdminViewModelsTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2027, 1, 10, 10, 0);

    private static Sesion sesion() {
        return new Sesion(1, Correo.de("jefe@saludxpert.com"), Rol.ADMIN, null, false, AHORA);
    }

    private static String mensaje(final Resultado<?> r) {
        return assertInstanceOf(Resultado.Fallo.class, r).mensaje();
    }

    // ---------------------------------------------------------------------------- auditoría

    @Test
    void auditoriaCargaLasLineasYTraduceErrores() {
        final List<Integer> limites = new ArrayList<>();
        final AuditoriaViewModel vm = new AuditoriaViewModel(sesion(), (s, limite) -> {
            limites.add(limite);
            return List.of(new RegistroAuditoria(1, 1L, "jefe@saludxpert.com", AccionAuditoria.INICIO_SESION,
                    "usuarios", 1L, null, AHORA));
        });
        assertInstanceOf(Resultado.Exito.class, vm.cargar());
        assertEquals(1, vm.registros().size());
        assertEquals(List.of(AuditoriaViewModel.LIMITE), limites);

        final AuditoriaViewModel bd = new AuditoriaViewModel(sesion(), (s, limite) -> {
            throw new DbException("SELECT falló", null);
        });
        assertEquals("No se pudo comunicar con la base de datos. Intenta de nuevo.", mensaje(bd.cargar()));
    }

    // ------------------------------------------------------------------------ especialidades

    @Test
    void especialidadesCreaEditaYEliminaConMensajes() {
        final List<String> llamadas = new ArrayList<>();
        final List<Especialidad> actuales = new ArrayList<>(List.of(new Especialidad(1, "Cardiología", null)));
        final EspecialidadesViewModel vm = new EspecialidadesViewModel(sesion(),
                new EspecialidadesViewModel.Especialidades() {
                    @Override
                    public List<Especialidad> listar(final Sesion s) {
                        return List.copyOf(actuales);
                    }

                    @Override
                    public Especialidad crear(final Sesion s, final NuevaEspecialidad datos) {
                        llamadas.add("crear:" + datos.nombre());
                        final Especialidad nueva = new Especialidad(2, datos.nombre(), datos.descripcion());
                        actuales.add(nueva);
                        return nueva;
                    }

                    @Override
                    public Especialidad editar(final Sesion s, final long id, final NuevaEspecialidad datos) {
                        llamadas.add("editar:" + id + ":" + datos.nombre());
                        return new Especialidad(id, datos.nombre(), datos.descripcion());
                    }

                    @Override
                    public void eliminar(final Sesion s, final long id) {
                        llamadas.add("eliminar:" + id);
                    }
                });

        assertInstanceOf(Resultado.Exito.class, vm.cargar());
        assertEquals(1, vm.lista().size());

        vm.nombre().set("  Dermatología ");
        assertEquals("Especialidad creada.", assertInstanceOf(Resultado.Exito.class, vm.guardar()).valor());
        assertEquals(List.of("crear:Dermatología"), llamadas);
        assertEquals("", vm.nombre().get());

        vm.seleccionada().set(vm.lista().get(0));
        assertEquals("Cardiología", vm.nombre().get());
        vm.nombre().set("Cardiología clínica");
        assertEquals("Especialidad actualizada.", assertInstanceOf(Resultado.Exito.class, vm.guardar()).valor());
        assertEquals("editar:1:Cardiología clínica", llamadas.get(1));

        vm.seleccionada().set(vm.lista().get(0));
        assertEquals("Especialidad eliminada.", assertInstanceOf(Resultado.Exito.class, vm.eliminar()).valor());
        assertEquals("eliminar:1", llamadas.get(2));
        assertNull(vm.seleccionada().get());
    }

    @Test
    void especialidadesMuestraLosMensajesDelServicio() {
        final EspecialidadesViewModel vm = new EspecialidadesViewModel(sesion(),
                new EspecialidadesViewModel.Especialidades() {
                    @Override
                    public List<Especialidad> listar(final Sesion s) {
                        return List.of();
                    }

                    @Override
                    public Especialidad crear(final Sesion s, final NuevaEspecialidad datos) {
                        throw new ValidacionException("Ya existe una especialidad con ese nombre.");
                    }

                    @Override
                    public Especialidad editar(final Sesion s, final long id, final NuevaEspecialidad datos) {
                        throw new DbException("UPDATE falló", null);
                    }

                    @Override
                    public void eliminar(final Sesion s, final long id) {
                        throw new ValidacionException("No se puede eliminar la especialidad: la tienen 2 doctores.");
                    }
                });
        assertEquals("Selecciona la especialidad que quieres eliminar.", mensaje(vm.eliminar()));
        vm.nombre().set("X");
        assertEquals("Ya existe una especialidad con ese nombre.", mensaje(vm.guardar()));
        vm.seleccionada().set(new Especialidad(1, "X", null));
        assertEquals("No se pudo comunicar con la base de datos. Intenta de nuevo.", mensaje(vm.guardar()));
        assertEquals("No se puede eliminar la especialidad: la tienen 2 doctores.", mensaje(vm.eliminar()));
    }

    // ------------------------------------------------------------------------ días cerrados

    @Test
    void diasCerradosListaPorRangoCierraAvisandoDeCitasYReabre() {
        final List<String> llamadas = new ArrayList<>();
        final DiasCerradosViewModel vm = new DiasCerradosViewModel(sesion(), new DiasCerradosViewModel.DiasCerrados() {
            @Override
            public List<DiaCerrado> listar(final Sesion s, final LocalDate desde, final LocalDate hasta) {
                llamadas.add("listar:" + desde + ":" + hasta);
                return List.of(new DiaCerrado(LocalDate.of(2027, 1, 15), "Feriado"));
            }

            @Override
            public int cerrar(final Sesion s, final LocalDate fecha, final String motivo) {
                llamadas.add("cerrar:" + fecha + ":" + motivo);
                return 2;
            }

            @Override
            public void reabrir(final Sesion s, final LocalDate fecha) {
                llamadas.add("reabrir:" + fecha);
            }
        });

        assertEquals("Selecciona el rango de fechas.", mensaje(vm.cargar()));
        vm.desde().set(LocalDate.of(2027, 1, 1));
        vm.hasta().set(LocalDate.of(2026, 12, 31));
        assertEquals("La fecha final no puede ser anterior a la inicial.", mensaje(vm.cargar()));
        vm.hasta().set(LocalDate.of(2027, 3, 31));
        assertInstanceOf(Resultado.Exito.class, vm.cargar());
        assertEquals(1, vm.lista().size());

        assertEquals("Selecciona el día que quieres cerrar.", mensaje(vm.cerrar()));
        vm.fechaNueva().set(LocalDate.of(2027, 1, 20));
        vm.motivo().set("Mantenimiento");
        final String aviso = (String) assertInstanceOf(Resultado.Exito.class, vm.cerrar()).valor();
        assertTrue(aviso.contains("2 citas activas"));
        assertNull(vm.fechaNueva().get());
        assertEquals("", vm.motivo().get());

        assertEquals("Selecciona el día que quieres reabrir.", mensaje(vm.reabrir()));
        vm.seleccionado().set(vm.lista().get(0));
        assertEquals("Día reabierto.", assertInstanceOf(Resultado.Exito.class, vm.reabrir()).valor());
        assertEquals(List.of("listar:2027-01-01:2027-03-31", "cerrar:2027-01-20:Mantenimiento", "reabrir:2027-01-15"),
                llamadas);
    }

    @Test
    void diasCerradosMuestraLosMensajesDelServicio() {
        final DiasCerradosViewModel vm = new DiasCerradosViewModel(sesion(), new DiasCerradosViewModel.DiasCerrados() {
            @Override
            public List<DiaCerrado> listar(final Sesion s, final LocalDate desde, final LocalDate hasta) {
                throw new DbException("SELECT falló", null);
            }

            @Override
            public int cerrar(final Sesion s, final LocalDate fecha, final String motivo) {
                throw new ValidacionException("No se puede cerrar una fecha pasada.");
            }

            @Override
            public void reabrir(final Sesion s, final LocalDate fecha) {
                throw new ValidacionException("Ese día no estaba cerrado.");
            }
        });
        vm.desde().set(LocalDate.of(2027, 1, 1));
        vm.hasta().set(LocalDate.of(2027, 3, 31));
        assertEquals("No se pudo comunicar con la base de datos. Intenta de nuevo.", mensaje(vm.cargar()));
        vm.fechaNueva().set(LocalDate.of(2026, 1, 1));
        assertEquals("No se puede cerrar una fecha pasada.", mensaje(vm.cerrar()));
        vm.seleccionado().set(new DiaCerrado(LocalDate.of(2027, 1, 15), "Feriado"));
        assertEquals("Ese día no estaba cerrado.", mensaje(vm.reabrir()));
    }

    // ----------------------------------------------------------------- horario por doctor

    private static Doctor doctor() {
        return new Doctor(10, 5, "Luis", "Gómez", Cedula.de("00212345678"), Telefono.de("8091112222"),
                Genero.MASCULINO, LocalDate.of(1985, 6, 15), new Especialidad(1, "Cardiología", null),
                Correo.de("luis@doctor.saludxpert.com"), true, LocalDateTime.of(2026, 1, 1, 0, 0));
    }

    @Test
    void horarioDoctorCargaAgregaQuitaYGuarda() {
        final List<String> llamadas = new ArrayList<>();
        final HorarioDoctorAdminViewModel vm = new HorarioDoctorAdminViewModel(sesion(),
                new HorarioDoctorAdminViewModel.Horarios() {
                    @Override
                    public List<Doctor> doctores(final Sesion s) {
                        return List.of(doctor());
                    }

                    @Override
                    public List<TramoHorario> tramos(final Sesion s, final long doctorId) {
                        return List.of(new TramoHorario(DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(12, 0)));
                    }

                    @Override
                    public void guardar(final Sesion s, final long doctorId, final List<TramoHorario> tramos) {
                        llamadas.add(doctorId + ":" + tramos.size());
                    }
                });

        assertInstanceOf(Resultado.Exito.class, vm.cargarDoctores());
        assertEquals(1, vm.doctores().size());
        assertEquals("Selecciona un doctor.", mensaje(vm.cargarTramos()));
        vm.doctor().set(doctor());
        assertInstanceOf(Resultado.Exito.class, vm.cargarTramos());
        assertEquals(1, vm.tramos().size());

        vm.quitar(vm.tramos().get(0));
        assertTrue(vm.tramos().isEmpty());
        vm.dia().set(DayOfWeek.MONDAY);
        vm.desde().set(" 13:00 ");
        vm.hasta().set("17:00");
        assertEquals("Tramo agregado.", assertInstanceOf(Resultado.Exito.class, vm.agregar()).valor());

        vm.desde().set("14:00");
        vm.hasta().set("15:00");
        assertEquals("Ese tramo se solapa con otro del mismo día.", mensaje(vm.agregar()));
        vm.desde().set("25:00");
        assertEquals("Escribe las horas como HH:mm, por ejemplo 08:00 o 17:30.", mensaje(vm.agregar()));
        vm.desde().set("18:00");
        vm.hasta().set("19:00");
        assertInstanceOf(Resultado.Exito.class, vm.agregar());

        assertEquals("Horario del doctor guardado.",
                assertInstanceOf(Resultado.Exito.class, vm.guardar()).valor());
        assertEquals(List.of("10:2"), llamadas);

        vm.tramos().clear();
        final String vacio = (String) assertInstanceOf(Resultado.Exito.class, vm.guardar()).valor();
        assertTrue(vacio.contains("horario del centro"));
        assertEquals(List.of("10:2", "10:0"), llamadas);
    }

    // ------------------------------------------------------------------------------ personal

    @Test
    void personalListaGestionaCuentasYCreaPersonal() {
        final List<String> llamadas = new ArrayList<>();
        final Usuario cuenta = new Usuario(5, Correo.de("luis@doctor.saludxpert.com"),
                new PasswordHash("$argon2id$v=19$m=64,t=1,p=1$" + "a".repeat(22) + "$" + "a".repeat(43)),
                Rol.DOCTOR, true, true, 0, null, null, AHORA);
        final PersonalAdminViewModel vm = new PersonalAdminViewModel(sesion(),
                new PersonalAdminViewModel.Personal() {
                    @Override
                    public List<PersonalAdminViewModel.Fila> listar(final Sesion s) {
                        return List.of(PersonalAdminViewModel.Fila.de(doctor()));
                    }

                    @Override
                    public int desactivar(final Sesion s, final long usuarioId) {
                        llamadas.add("desactivar:" + usuarioId);
                        return 2;
                    }

                    @Override
                    public void reactivar(final Sesion s, final long usuarioId) {
                        llamadas.add("reactivar:" + usuarioId);
                    }

                    @Override
                    public String restablecerPassword(final Sesion s, final long usuarioId) {
                        llamadas.add("reset:" + usuarioId);
                        return "Temp-1234";
                    }
                },
                new PersonalAdminViewModel.Altas() {
                    @Override
                    public CuentaCreada<Doctor> crearDoctor(final Sesion s, final String correo,
                            final NuevoDoctor datos) {
                        llamadas.add("doctor:" + correo + ":" + datos.especialidadId());
                        return new CuentaCreada<>(doctor(), cuenta, "Temp-ABCD");
                    }

                    @Override
                    public CuentaCreada<Recepcionista> crearRecepcionista(final Sesion s, final String correo,
                            final NuevaRecepcionista datos) {
                        llamadas.add("recepcion:" + correo);
                        return new CuentaCreada<>(null, cuenta, "Temp-EFGH");
                    }

                    @Override
                    public List<Especialidad> especialidades(final Sesion s) {
                        return List.of(new Especialidad(1, "Cardiología", null));
                    }
                });

        assertInstanceOf(Resultado.Exito.class, vm.cargar());
        assertEquals(1, vm.filas().size());
        assertEquals("Doctor", vm.filas().get(0).tipo());
        assertEquals("Selecciona una persona de la lista.", mensaje(vm.desactivar()));

        vm.seleccionada().set(vm.filas().get(0));
        final String aviso = (String) assertInstanceOf(Resultado.Exito.class, vm.desactivar()).valor();
        assertTrue(aviso.contains("2 citas activas"));
        assertInstanceOf(Resultado.Exito.class, vm.reactivar());
        assertInstanceOf(Resultado.Exito.class, vm.restablecerPassword());
        assertEquals("Temp-1234", vm.passwordTemporal().get());
        assertEquals(List.of("desactivar:5", "reactivar:5", "reset:5"), llamadas);

        vm.correo().set("nuevo@doctor.saludxpert.com");
        vm.nombre().set("Luis");
        vm.apellidos().set("Gómez");
        vm.cedula().set("00212345678");
        vm.telefono().set("8091112222");
        assertEquals("Selecciona el género.", mensaje(vm.crear()));
        vm.genero().set(Genero.MASCULINO);
        assertEquals("Selecciona una especialidad.", mensaje(vm.crear()));
        vm.especialidad().set(new Especialidad(1, "Cardiología", null));
        final String creado = (String) assertInstanceOf(Resultado.Exito.class, vm.crear()).valor();
        assertTrue(creado.contains("Temp-ABCD"));
        assertEquals("Temp-ABCD", vm.passwordTemporal().get());
        assertEquals("", vm.correo().get());
        assertTrue(llamadas.contains("doctor:nuevo@doctor.saludxpert.com:1"));
    }

    // ------------------------------------------------------------------------------ reportes

    @Test
    void reportesCargaAmbosResumenesYTraduceErrores() {
        final List<String> llamadas = new ArrayList<>();
        final ReportesViewModel vm = new ReportesViewModel(sesion(), new ReportesViewModel.Reportes() {
            @Override
            public List<CitasPorDoctor> porDoctor(final Sesion s, final LocalDate desde, final LocalDate hasta) {
                llamadas.add("doctor:" + desde + ":" + hasta);
                return List.of(new CitasPorDoctor("Luis Gómez", "Cardiología", 3, 1, 1));
            }

            @Override
            public List<CitasPorDia> porDia(final Sesion s, final LocalDate desde, final LocalDate hasta) {
                llamadas.add("dia:" + desde + ":" + hasta);
                return List.of(new CitasPorDia(desde, 2, 0));
            }
        });
        assertEquals("Indica las dos fechas del reporte.", mensaje(vm.cargar()));
        vm.desde().set(LocalDate.of(2027, 1, 1));
        vm.hasta().set(LocalDate.of(2027, 1, 31));
        assertEquals(Integer.valueOf(1), assertInstanceOf(Resultado.Exito.class, vm.cargar()).valor());
        assertEquals(1, vm.porDoctor().size());
        assertEquals(1, vm.porDia().size());
        assertEquals(List.of("doctor:2027-01-01:2027-01-31", "dia:2027-01-01:2027-01-31"), llamadas);

        final ReportesViewModel bd = new ReportesViewModel(sesion(), new ReportesViewModel.Reportes() {
            @Override
            public List<CitasPorDoctor> porDoctor(final Sesion s, final LocalDate desde, final LocalDate hasta) {
                throw new DbException("SELECT falló", null);
            }

            @Override
            public List<CitasPorDia> porDia(final Sesion s, final LocalDate desde, final LocalDate hasta) {
                throw new IllegalStateException("detalle interno");
            }
        });
        bd.desde().set(LocalDate.of(2027, 1, 1));
        bd.hasta().set(LocalDate.of(2027, 1, 31));
        assertEquals("No se pudo comunicar con la base de datos. Intenta de nuevo.", mensaje(bd.cargar()));
        assertTrue(bd.porDoctor().isEmpty());
    }
}
