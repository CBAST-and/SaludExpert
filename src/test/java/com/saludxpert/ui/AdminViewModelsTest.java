package com.saludxpert.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.Especialidad;
import com.saludxpert.dominio.NuevaEspecialidad;
import com.saludxpert.dominio.RegistroAuditoria;
import com.saludxpert.dominio.Rol;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.Sesion;
import com.saludxpert.ui.vm.AuditoriaViewModel;
import com.saludxpert.ui.vm.EspecialidadesViewModel;
import com.saludxpert.ui.vm.Resultado;
import java.time.LocalDateTime;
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
            return List.of(new RegistroAuditoria(1, 1L, AccionAuditoria.INICIO_SESION, "usuarios", 1L, null, AHORA));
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
}
