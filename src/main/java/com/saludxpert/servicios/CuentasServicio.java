package com.saludxpert.servicios;

import com.saludxpert.datos.UsuarioRepositorio;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.PasswordHash;
import com.saludxpert.dominio.Rol;
import com.saludxpert.dominio.Usuario;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.GeneradorPassword;
import com.saludxpert.seguridad.PasswordService;
import com.saludxpert.seguridad.Permiso;
import com.saludxpert.seguridad.Sesion;

/**
 * Administración de cuentas. Las cuentas no se borran: se desactivan, así el historial de
 * citas y la auditoría siguen teniendo sentido.
 */
public final class CuentasServicio {

    private static final String ENTIDAD = "usuarios";

    private final UsuarioRepositorio usuarios;
    private final PasswordService passwords;
    private final AuditoriaServicio auditoria;

    public CuentasServicio(final UsuarioRepositorio usuarios, final PasswordService passwords,
            final AuditoriaServicio auditoria) {
        this.usuarios = usuarios;
        this.passwords = passwords;
        this.auditoria = auditoria;
    }

    public void desactivar(final Sesion admin, final long usuarioId) {
        admin.exigir(Permiso.GESTIONAR_CUENTAS);
        if (usuarioId == admin.usuarioId()) {
            throw new ValidacionException("No puedes desactivar tu propia cuenta.");
        }
        final Usuario objetivo = existente(usuarioId);
        if (objetivo.rol() == Rol.ADMIN && objetivo.activo() && usuarios.contarActivosPorRol(Rol.ADMIN) <= 1) {
            throw new ValidacionException("Debe quedar al menos un administrador activo.");
        }
        usuarios.establecerActivo(usuarioId, false);
        auditoria.registrar(admin.usuarioId(), AccionAuditoria.DESACTIVAR_CUENTA, ENTIDAD, usuarioId, null);
    }

    public void reactivar(final Sesion admin, final long usuarioId) {
        admin.exigir(Permiso.GESTIONAR_CUENTAS);
        existente(usuarioId);
        usuarios.establecerActivo(usuarioId, true);
        usuarios.reiniciarIntentos(usuarioId);
        auditoria.registrar(admin.usuarioId(), AccionAuditoria.ACTIVAR_CUENTA, ENTIDAD, usuarioId, null);
    }

    /**
     * Asigna una contraseña temporal a otra cuenta (por ejemplo, si alguien la olvidó). Se devuelve una
     * sola vez; la persona deberá cambiarla al entrar. Para la cuenta propia se usa
     * {@link AutenticacionServicio#cambiarPassword}.
     */
    public String restablecerPassword(final Sesion admin, final long usuarioId) {
        admin.exigir(Permiso.GESTIONAR_CUENTAS);
        if (usuarioId == admin.usuarioId()) {
            throw new ValidacionException("Para cambiar tu propia contraseña usa la opción de cambiar contraseña.");
        }
        existente(usuarioId);
        final String temporal = GeneradorPassword.temporal();
        final PasswordHash hash = passwords.hash(temporal);
        usuarios.cambiarPassword(usuarioId, hash, true);
        auditoria.registrar(admin.usuarioId(), AccionAuditoria.RESTABLECER_PASSWORD, ENTIDAD, usuarioId, null);
        return temporal;
    }

    private Usuario existente(final long usuarioId) {
        return usuarios.buscarPorId(usuarioId).orElseThrow(() -> new ValidacionException("La cuenta no existe."));
    }
}
