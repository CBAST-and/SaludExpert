package com.saludxpert.servicios;

import com.saludxpert.datos.CentroRepositorio;
import com.saludxpert.datos.CitaRepositorio;
import com.saludxpert.datos.DoctorRepositorio;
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
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Account administration. Accounts are never deleted: they are deactivated, so
 * the appointment history and the audit trail keep making sense.
 */
public final class CuentasServicio {

    private static final String ENTIDAD = "usuarios";

    private final UsuarioRepositorio usuarios;
    private final PasswordService passwords;
    private final AuditoriaServicio auditoria;
    private final DoctorRepositorio doctores;
    private final CitaRepositorio citas;
    private final CentroRepositorio centro;
    private final Clock reloj;

    /**
     * @param usuarios  account storage
     * @param passwords hashing service
     * @param auditoria audit trail
     * @param doctores  doctor profiles (to count unattended appointments)
     * @param citas     appointment storage
     * @param centro    center configuration (time zone for "today")
     * @param reloj     clock
     */
    public CuentasServicio(final UsuarioRepositorio usuarios, final PasswordService passwords,
            final AuditoriaServicio auditoria, final DoctorRepositorio doctores, final CitaRepositorio citas,
            final CentroRepositorio centro, final Clock reloj) {
        this.usuarios = usuarios;
        this.passwords = passwords;
        this.auditoria = auditoria;
        this.doctores = doctores;
        this.citas = citas;
        this.centro = centro;
        this.reloj = reloj;
    }

    /**
     * Deactivates an account: the person can no longer log in (and, if a doctor,
     * receives no new appointments). The last active administrator cannot be
     * deactivated, nor can the caller deactivate themselves.
     *
     * @param admin     administrator session
     * @param usuarioId account to deactivate
     * @return for a doctor, how many pending or in-progress appointments from
     *         today on remain (they must be rescheduled or cancelled); 0 otherwise
     * @throws ValidacionException if the account does not exist, is the caller's
     *         own, or is the last active administrator
     */
    public int desactivar(final Sesion admin, final long usuarioId) {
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
        return citasSinAtender(objetivo);
    }

    /**
     * Reactivates a deactivated account and clears its lockout.
     *
     * @param admin     administrator session
     * @param usuarioId account to reactivate
     * @throws ValidacionException if the account does not exist
     */
    public void reactivar(final Sesion admin, final long usuarioId) {
        admin.exigir(Permiso.GESTIONAR_CUENTAS);
        existente(usuarioId);
        usuarios.establecerActivo(usuarioId, true);
        usuarios.reiniciarIntentos(usuarioId);
        auditoria.registrar(admin.usuarioId(), AccionAuditoria.ACTIVAR_CUENTA, ENTIDAD, usuarioId, null);
    }

    /**
     * Assigns a temporary password to another account (for example, if it was
     * forgotten). It is returned once and the person must change it on login.
     * For one's own account use {@link AutenticacionServicio#cambiarPassword}.
     *
     * @param admin     administrator session
     * @param usuarioId account whose password is reset
     * @return the temporary password, to be shown once
     * @throws ValidacionException if the account does not exist or it is the caller's own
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

    /** Appointments left unattended by a doctor from today on (0 for other roles). */
    private int citasSinAtender(final Usuario objetivo) {
        if (objetivo.rol() != Rol.DOCTOR) {
            return 0;
        }
        final LocalDate hoy = LocalDateTime.ofInstant(reloj.instant(), centro.obtenerConfiguracion().zonaHoraria())
                .toLocalDate();
        return doctores.buscarPorUsuarioId(objetivo.id())
                .map(d -> (int) citas.contarActivasDeDoctorDesde(d.id(), hoy)).orElse(0);
    }

    private Usuario existente(final long usuarioId) {
        return usuarios.buscarPorId(usuarioId).orElseThrow(() -> new ValidacionException("La cuenta no existe."));
    }
}
