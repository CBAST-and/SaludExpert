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
 * Administración de cuentas. Las cuentas no se borran: se desactivan, así el historial de
 * citas y la auditoría siguen teniendo sentido.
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
     * Desactiva una cuenta: la persona deja de poder iniciar sesión (y, si es doctor, de recibir citas).
     *
     * @return si es un doctor, cuántas citas pendientes o en curso tenía de hoy en adelante, que habrá que
     *         reprogramar o cancelar; 0 en cualquier otro caso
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
