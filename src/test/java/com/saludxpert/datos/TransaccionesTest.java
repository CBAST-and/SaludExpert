package com.saludxpert.datos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.db.AbstractDatabaseTest;
import com.saludxpert.db.ClaveDuplicadaException;
import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.Rol;
import com.saludxpert.dominio.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Registrar una cuenta y su perfil debe ser todo o nada. */
class TransaccionesTest extends AbstractDatabaseTest {

    private UsuarioRepositorio usuarios;
    private PacienteRepositorio pacientes;

    @BeforeEach
    void crearRepositorios() {
        usuarios = new UsuarioRepositorio(jdbc);
        pacientes = new PacienteRepositorio(jdbc);
    }

    private Paciente registrar(final String correo, final String cedula) {
        return jdbc.inTransaction(() -> {
            final Usuario u = usuarios.insertar(Datos.usuario(correo, Rol.PACIENTE));
            return pacientes.insertar(u.id(), Datos.pacienteCompleto(cedula));
        });
    }

    @Test
    void siTodoSaleBienSeGuardanCuentaYPerfil() {
        final Paciente p = registrar("ana@x.com", "00112345678");
        assertTrue(usuarios.existeCorreo(Correo.de("ana@x.com")));
        assertEquals(p.id(), pacientes.buscarPorUsuarioId(p.usuarioId()).orElseThrow().id());
    }

    @Test
    void siFallaElPerfilNoQuedaLaCuentaSuelta() {
        registrar("ana@x.com", "00112345678");
        assertThrows(ClaveDuplicadaException.class, () -> registrar("otra@x.com", "00112345678"));
        assertFalse(usuarios.existeCorreo(Correo.de("otra@x.com")), "La cuenta debió deshacerse junto con el perfil");
        assertEquals(1, usuarios.listarPorRol(Rol.PACIENTE).size());
        assertEquals(1, pacientes.listar().size());
    }

    @Test
    void despuesDeUnaTransaccionFallidaLasOperacionesNormalesSiguenFuncionando() {
        registrar("ana@x.com", "00112345678");
        assertThrows(ClaveDuplicadaException.class, () -> registrar("otra@x.com", "00112345678"));
        // Fuera de transacción cada operación se confirma sola.
        usuarios.insertar(Datos.usuario("suelto@x.com", Rol.ADMIN));
        assertTrue(usuarios.existeCorreo(Correo.de("suelto@x.com")));
        // Y una nueva transacción correcta funciona.
        registrar("tercera@x.com", "00155555555");
        assertEquals(2, pacientes.listar().size());
    }

    @Test
    void unaTransaccionAnidadaSeUneALaExterna() {
        assertThrows(IllegalStateException.class, () -> jdbc.runInTransaction(() -> {
            jdbc.runInTransaction(() -> usuarios.insertar(Datos.usuario("anidada@x.com", Rol.ADMIN)));
            throw new IllegalStateException("falla después de la parte anidada");
        }));
        assertFalse(usuarios.existeCorreo(Correo.de("anidada@x.com")),
                "Lo hecho en la transacción anidada debe deshacerse con la externa");
    }
}
