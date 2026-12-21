package com.saludxpert.seguridad;

import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.Rol;
import java.time.LocalDateTime;

/**
 * Who is logged in. It is passed to every service operation, which checks the
 * permission; the screen never decides on its own what is allowed.
 *
 * <p>{@code perfilId} is the id of the account's patient, doctor or
 * receptionist profile, and null for the administrator, who has no profile.
 *
 * <p>While {@code debeCambiarPassword} is true (temporary password), the only
 * thing allowed is changing the password. This is enforced here, on the server,
 * not only in the screen.
 *
 * @param usuarioId           account id
 * @param correo              account email
 * @param rol                 role
 * @param perfilId            profile id, or null for accounts without profile (admin)
 * @param debeCambiarPassword true while a temporary password must be changed
 * @param inicio              when the session started
 */
public record Sesion(
        long usuarioId,
        Correo correo,
        Rol rol,
        Long perfilId,
        boolean debeCambiarPassword,
        LocalDateTime inicio) {

    static final String MENSAJE_CAMBIAR_PASSWORD = "Debes cambiar tu contraseña antes de continuar.";

    /**
     * @param permiso permission requested
     * @return true if the role has it and no mandatory password change is pending
     */
    public boolean puede(final Permiso permiso) {
        if (debeCambiarPassword && permiso != Permiso.CAMBIAR_PROPIA_PASSWORD) {
            return false;
        }
        return Autorizacion.puede(rol, permiso);
    }

    /**
     * @param permiso permission required
     * @throws AccesoDenegadoException if the role lacks the permission or a temporary password must be changed first
     */
    public void exigir(final Permiso permiso) {
        if (permiso != Permiso.CAMBIAR_PROPIA_PASSWORD) {
            exigirContrasenaDefinitiva();
        }
        if (!puede(permiso)) {
            throw new AccesoDenegadoException();
        }
    }

    /**
     * For operations without a specific permission (for example, reading the
     * center configuration).
     *
     * @throws AccesoDenegadoException if a temporary password must be changed first
     */
    public void exigirContrasenaDefinitiva() {
        if (debeCambiarPassword) {
            throw new AccesoDenegadoException(MENSAJE_CAMBIAR_PASSWORD);
        }
    }

    /**
     * @return the id of the caller's own profile (patient, doctor or receptionist)
     * @throws IllegalStateException if the account has no profile (administrator)
     */
    public long perfilIdObligatorio() {
        if (perfilId == null) {
            throw new IllegalStateException("La cuenta " + rol + " no tiene perfil.");
        }
        return perfilId;
    }

    /**
     * @param valor new value of the temporary-password flag
     * @return a copy of this session with that flag set
     */
    public Sesion conDebeCambiarPassword(final boolean valor) {
        return new Sesion(usuarioId, correo, rol, perfilId, valor, inicio);
    }
}
