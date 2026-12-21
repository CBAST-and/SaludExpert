package com.saludxpert.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import com.saludxpert.db.DbException;
import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.Rol;
import com.saludxpert.dominio.Telefono;
import com.saludxpert.seguridad.Sesion;
import com.saludxpert.ui.vm.Resultado;
import com.saludxpert.ui.vm.TelefonoViewModel;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The "my phone" screen's logic is tested on its own, without opening any window. */
class TelefonoViewModelTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2027, 1, 10, 10, 0);

    private static Sesion sesion() {
        return new Sesion(2, Correo.de("luis@doctor.saludxpert.com"), Rol.DOCTOR, 10L, false, AHORA);
    }

    private static String mensaje(final Resultado<?> r) {
        return assertInstanceOf(Resultado.Fallo.class, r).mensaje();
    }

    @Test
    void cargaYGuardaElTelefono() {
        final List<String> llamadas = new ArrayList<>();
        final TelefonoViewModel vm = new TelefonoViewModel(sesion(), new TelefonoViewModel.PerfilTelefono() {
            @Override
            public Telefono actual(final Sesion s) {
                return Telefono.de("8095551234");
            }

            @Override
            public void cambiar(final Sesion s, final Telefono telefono) {
                llamadas.add(telefono.valor());
            }
        });

        assertInstanceOf(Resultado.Exito.class, vm.cargar());
        assertEquals("809-555-1234", vm.actual().get());
        vm.nuevo().set("(829) 000-1111");
        assertEquals("Teléfono actualizado.", assertInstanceOf(Resultado.Exito.class, vm.guardar()).valor());
        assertEquals(List.of("8290001111"), llamadas);
        assertEquals("829-000-1111", vm.actual().get());
        assertEquals("", vm.nuevo().get());
    }

    @Test
    void muestraLosErroresDeValidacionYNoLosTecnicos() {
        final TelefonoViewModel vm = new TelefonoViewModel(sesion(), new TelefonoViewModel.PerfilTelefono() {
            @Override
            public Telefono actual(final Sesion s) {
                throw new DbException("SELECT falló", null);
            }

            @Override
            public void cambiar(final Sesion s, final Telefono telefono) {
            }
        });
        assertEquals("No se pudo comunicar con la base de datos. Intenta de nuevo.", mensaje(vm.cargar()));

        vm.nuevo().set("123");
        assertEquals("El teléfono debe tener 10 dígitos.", mensaje(vm.guardar()));
    }
}
