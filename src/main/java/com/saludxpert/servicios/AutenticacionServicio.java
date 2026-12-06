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
 * Inicio de sesión y cambio de contraseña. Reemplaza el login de la v1, que decidía el rol por el
 * sufijo del correo, respondía distinto según el correo existiera o no, y no limitaba intentos.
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
     * Inicia sesión.
     *
     * @throws CredencialesInvalidasException correo desconocido, malformado, cuenta desactivada o contraseña incorrecta
     * @throws CuentaBloqueadaException la cuenta está bloqueada y la contraseña es la correcta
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
            // Mientras está bloqueada no se suman intentos: el bloqueo no se alarga por insistir.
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
     * Cambia la contraseña de quien tiene la sesión. Una contraseña actual incorrecta cuenta como
     * intento fallido, para que una sesión abandonada no sirva para adivinar la clave.
     *
     * @return la sesión actualizada (ya sin la obligación de cambiar contraseña)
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
     * Si el hash se hizo con parámetros más débiles que los actuales, aprovecha que ahora se conoce la
     * contraseña para reemplazarlo por uno nuevo. Si falla, no interrumpe el inicio de sesión.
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

    private Optional<Usuario> buscar(final String correoTexto) {
        try {
            return usuarios.buscarPorCorreo(Correo.de(correoTexto));
        } catch (ValidacionException e) {
            return Optional.empty();
        }
    }

    private void registrarIntentoFallido(final Usuario usuario, final LocalDateTime ahora) {
        if (usuario.bloqueadoHasta() != null) {
            // Había un bloqueo ya vencido: se empieza a contar de cero.
            usuarios.reiniciarIntentos(usuario.id());
        }
        usuarios.registrarIntentoFallido(usuario.id(), politica.maxIntentos(), ahora.plus(politica.duracion()));
    }

    /** Id del paciente, doctor o recepcionista de la cuenta; null para el administrador. */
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
