package com.saludxpert.servicios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.saludxpert.db.AbstractDatabaseTest;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.Rol;
import com.saludxpert.dominio.Usuario;
import com.saludxpert.dominio.ValidacionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PrimerArranqueServicioTest extends AbstractDatabaseTest {

    private ContextoDePrueba ctx;

    @BeforeEach
    void crearContexto() {
        ctx = new ContextoDePrueba(jdbc);
    }

    @Test
    void laBaseNuevaNoTieneNingunaCuentaConocida() {
        assertTrue(ctx.primerArranque.necesitaConfiguracionInicial());
        assertTrue(ctx.usuarios.listarPorRol(Rol.ADMIN).isEmpty());
        assertThrows(CredencialesInvalidasException.class, () -> ctx.autenticacion.iniciarSesion("admin", "admin123"));
    }

    @Test
    void sePuedeCrearElPrimerAdministradorYDespuesYaNo() {
        final Usuario admin = ctx.primerArranque.crearPrimerAdministrador("jefe@saludxpert.com", ContextoDePrueba.CLAVE_ADMIN);
        assertEquals(Rol.ADMIN, admin.rol());
        assertTrue(admin.activo());
        assertFalse(admin.debeCambiarPassword());
        assertFalse(ctx.primerArranque.necesitaConfiguracionInicial());

        assertThrows(ValidacionException.class,
                () -> ctx.primerArranque.crearPrimerAdministrador("otro@saludxpert.com", ContextoDePrueba.CLAVE_ADMIN));
        assertEquals(1, ctx.usuarios.listarPorRol(Rol.ADMIN).size());
    }

    @Test
    void elPrimerAdministradorPuedeIniciarSesion() {
        ctx.primerArranque.crearPrimerAdministrador("jefe@saludxpert.com", ContextoDePrueba.CLAVE_ADMIN);
        assertEquals(Rol.ADMIN, ctx.autenticacion.iniciarSesion("jefe@saludxpert.com", ContextoDePrueba.CLAVE_ADMIN).rol());
        assertTrue(ctx.auditoriaRepo.listarRecientes(10).stream()
                .anyMatch(l -> l.accion() == AccionAuditoria.CREAR_PRIMER_ADMIN));
    }

    @Test
    void unaContrasenaDebilOUnCorreoInvalidoNoCreanNada() {
        assertThrows(ValidacionException.class, () -> ctx.primerArranque.crearPrimerAdministrador("jefe@saludxpert.com", "admin123"));
        assertThrows(ValidacionException.class, () -> ctx.primerArranque.crearPrimerAdministrador("jefe@saludxpert.com", "Contraseña123"));
        assertThrows(ValidacionException.class, () -> ctx.primerArranque.crearPrimerAdministrador("sin-arroba", ContextoDePrueba.CLAVE_ADMIN));
        assertTrue(ctx.primerArranque.necesitaConfiguracionInicial());
    }
}
