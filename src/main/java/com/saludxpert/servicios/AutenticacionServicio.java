package com.saludxpert.servicios;

import com.saludxpert.datos.DoctorRepositorio;
import com.saludxpert.datos.PacienteRepositorio;
import com.saludxpert.datos.RecepcionistaRepositorio;
import com.saludxpert.datos.UsuarioRepositorio;
import com.saludxpert.db.DbException;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.PasswordHash;
import com.saludxpert.dominio.Recepcionista;
import com.saludxpert.dominio.Usuario;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.PasswordService;
import com.saludxpert.seguridad.Permiso;
import com.saludxpert.seguridad.PoliticaPassword;
import com.saludxpert.seguridad.Sesion;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Login and password change. Replaces v1's login, which derived the role from
 * the email suffix, answered differently depending on whether the email
 * existed, and did not limit attempts.
 */
public final class AutenticacionServicio {

    private static final Logger LOG = LoggerFactory.getLogger(AutenticacionServicio.class);
    private static final String ENTIDAD = "usuarios";

    private final UsuarioRepositorio usuarios;
    private final PacienteRepositorio pacientes;
    private final DoctorRepositorio doctores;
    private final RecepcionistaRepositorio recepcionistas;
    private final PasswordService passwords;
    private final PoliticaBloqueo politica;
    private final AuditoriaServicio auditoria;
    private final Clock reloj;

    /**
     * @param usuarios        account storage
     * @param pacientes       patient profiles (to resolve the session profile id)
     * @param doctores        doctor profiles
     * @param recepcionistas  receptionist profiles
     * @param passwords       hashing service
     * @param politica        lockout policy
     * @param auditoria       audit trail
     * @param reloj           clock used for lockout windows and timestamps
     */
    public AutenticacionServicio(final UsuarioRepositorio usuarios, final PacienteRepositorio pacientes,
            final DoctorRepositorio doctores, final RecepcionistaRepositorio recepcionistas,
            final PasswordService passwords, final PoliticaBloqueo politica, final AuditoriaServicio auditoria,
            final Clock reloj) {
        this.usuarios = usuarios;
        this.pacientes = pacientes;
        this.doctores = doctores;
        this.recepcionistas = recepcionistas;
        this.passwords = passwords;
        this.politica = politica;
        this.auditoria = auditoria;
        this.reloj = reloj;
    }

    /**
     * Logs in. Unknown, malformed email, deactivated account and wrong password
     * all produce the same generic error, and a fake verification runs when the
     * email does not exist so the response time does not reveal registered
     * emails. Five failed attempts lock the account for the policy duration.
     *
     * @param correoTexto email typed by the user
     * @param password    plain-text password
     * @return the new session
     * @throws CredencialesInvalidasException unknown or malformed email, deactivated
     *         account, or wrong password
     * @throws CuentaBloqueadaException if the account is locked and the password is correct
     */
    public Sesion iniciarSesion(final String correoTexto, final String password) {
        final LocalDateTime ahora = LocalDateTime.now(reloj);
        final Optional<Usuario> encontrado = buscar(correoTexto);
        if (encontrado.isEmpty()) {
            passwords.verificarContraFalso(password);
            auditoria.registrar(null, AccionAuditoria.INICIO_SESION_FALLIDO, ENTIDAD, null, "correo desconocido");
            throw new CredencialesInvalidasException();
        }
        final Usuario usuario = encontrado.get();
        final boolean correcta = passwords.verificar(password, usuario.passwordHash());

        if (!usuario.activo()) {
            auditoria.registrar(usuario.id(), AccionAuditoria.INICIO_SESION_FALLIDO, ENTIDAD, usuario.id(),
                    "cuenta desactivada");
            throw new CredencialesInvalidasException();
        }
        if (usuario.estaBloqueado(ahora)) {
            if (correcta) {
                auditoria.registrar(usuario.id(), AccionAuditoria.INICIO_SESION_FALLIDO, ENTIDAD, usuario.id(),
                        "cuenta bloqueada");
                throw new CuentaBloqueadaException(usuario.bloqueadoHasta());
            }
            // While locked no attempts are added: insisting does not extend the lock.
            throw new CredencialesInvalidasException();
        }
        if (!correcta) {
            registrarIntentoFallido(usuario, ahora);
            auditoria.registrar(usuario.id(), AccionAuditoria.INICIO_SESION_FALLIDO, ENTIDAD, usuario.id(),
                    "contraseña incorrecta");
            throw new CredencialesInvalidasException();
        }

        final Long perfilId = resolverPerfil(usuario);
        usuarios.registrarAccesoExitoso(usuario.id(), ahora);
        actualizarHashSiHaceFalta(usuario, password);
        auditoria.registrar(usuario.id(), AccionAuditoria.INICIO_SESION, ENTIDAD, usuario.id(), null);
        return new Sesion(usuario.id(), usuario.correo(), usuario.rol(), perfilId, usuario.debeCambiarPassword(), ahora);
    }

    /**
     * Changes the password of the session owner. A wrong current password counts
     * as a failed attempt, so an abandoned session cannot be used to guess it.
     *
     * @param sesion caller session
     * @param actual current password
     * @param nueva  new password (validated by {@link PoliticaPassword})
     * @return the updated session (no longer flagged to change password)
     * @throws ValidacionException if the current password is wrong, the new one
     *         breaks the policy, or it equals the current one
     * @throws CuentaBloqueadaException if the account is locked
     */
    public Sesion cambiarPassword(final Sesion sesion, final String actual, final String nueva) {
        sesion.exigir(Permiso.CAMBIAR_PROPIA_PASSWORD);
        final LocalDateTime ahora = LocalDateTime.now(reloj);
        final Usuario usuario = usuarios.buscarPorId(sesion.usuarioId())
                .orElseThrow(() -> new ValidacionException("La cuenta ya no existe."));
        if (usuario.estaBloqueado(ahora)) {
            throw new CuentaBloqueadaException(usuario.bloqueadoHasta());
        }
        if (!passwords.verificar(actual, usuario.passwordHash())) {
            registrarIntentoFallido(usuario, ahora);
            auditoria.registrar(usuario.id(), AccionAuditoria.INICIO_SESION_FALLIDO, ENTIDAD, usuario.id(),
                    "contraseña actual incorrecta al cambiar contraseña");
            throw new ValidacionException("La contraseña actual no es correcta.");
        }
        PoliticaPassword.validar(nueva, usuario.correo());
        if (nueva.equals(actual)) {
            throw new ValidacionException("La contraseña nueva debe ser distinta de la actual.");
        }
        final PasswordHash hash = passwords.hash(nueva);
        usuarios.cambiarPassword(usuario.id(), hash, false);
        auditoria.registrar(usuario.id(), AccionAuditoria.CAMBIO_PASSWORD, ENTIDAD, usuario.id(), null);
        return sesion.conDebeCambiarPassword(false);
    }

    /**
     * If the stored hash used weaker parameters than the current ones, replaces
     * it now that the password is known. A failure does not interrupt the login.
     */
    private void actualizarHashSiHaceFalta(final Usuario usuario, final String password) {
        try {
            if (passwords.necesitaRehash(usuario.passwordHash())) {
                usuarios.actualizarHash(usuario.id(), passwords.hash(password));
            }
        } catch (DbException e) {
            LOG.warn("No se pudo actualizar el hash de la cuenta {}", usuario.id(), e);
        }
    }

    /** Looks up the account; a malformed email counts as unknown. */
    private Optional<Usuario> buscar(final String correoTexto) {
        try {
            return usuarios.buscarPorCorreo(Correo.de(correoTexto));
        } catch (ValidacionException e) {
            return Optional.empty();
        }
    }

    private void registrarIntentoFallido(final Usuario usuario, final LocalDateTime ahora) {
        if (usuario.bloqueadoHasta() != null) {
            // An already expired lock existed: counting starts from zero.
            usuarios.reiniciarIntentos(usuario.id());
        }
        usuarios.registrarIntentoFallido(usuario.id(), politica.maxIntentos(), ahora.plus(politica.duracion()));
    }

    /** Id of the account's patient, doctor or receptionist profile; null for the administrator. */
    private Long resolverPerfil(final Usuario usuario) {
        final Optional<Long> perfil = switch (usuario.rol()) {
            case PACIENTE -> pacientes.buscarPorUsuarioId(usuario.id()).map(Paciente::id);
            case DOCTOR -> doctores.buscarPorUsuarioId(usuario.id()).map(Doctor::id);
            case RECEPCIONISTA -> recepcionistas.buscarPorUsuarioId(usuario.id()).map(Recepcionista::id);
            case ADMIN -> Optional.empty();
        };
        if (perfil.isEmpty() && usuario.rol() != com.saludxpert.dominio.Rol.ADMIN) {
            LOG.error("La cuenta {} con rol {} no tiene perfil: datos inconsistentes.", usuario.id(), usuario.rol());
            auditoria.registrar(usuario.id(), AccionAuditoria.INICIO_SESION_FALLIDO, ENTIDAD, usuario.id(),
                    "cuenta sin perfil");
            throw new CredencialesInvalidasException();
        }
        return perfil.orElse(null);
    }
}
