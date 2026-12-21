package com.saludxpert.servicios;

import com.saludxpert.datos.UsuarioRepositorio;
import com.saludxpert.db.ClaveDuplicadaException;
import com.saludxpert.db.Jdbc;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.NuevoUsuario;
import com.saludxpert.dominio.PasswordHash;
import com.saludxpert.dominio.Rol;
import com.saludxpert.dominio.Usuario;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.PasswordService;
import com.saludxpert.seguridad.PoliticaPassword;

/**
 * Creation of the first administrator. The schema ships with no account and no
 * known password: on first run the application shows a wizard that calls this
 * service. It only works while no administrator exists.
 */
public final class PrimerArranqueServicio {

    private final Jdbc jdbc;
    private final UsuarioRepositorio usuarios;
    private final PasswordService passwords;
    private final AuditoriaServicio auditoria;

    /**
     * @param jdbc      transactions
     * @param usuarios  account storage
     * @param passwords hashing service
     * @param auditoria audit trail
     */
    public PrimerArranqueServicio(final Jdbc jdbc, final UsuarioRepositorio usuarios, final PasswordService passwords,
            final AuditoriaServicio auditoria) {
        this.jdbc = jdbc;
        this.usuarios = usuarios;
        this.passwords = passwords;
        this.auditoria = auditoria;
    }

    /** @return true while no administrator exists */
    public boolean necesitaConfiguracionInicial() {
        return usuarios.listarPorRol(Rol.ADMIN).isEmpty();
    }

    /**
     * Creates the first administrator account (checked again inside the
     * transaction, so two concurrent starts cannot both create one).
     *
     * @param correoTexto administrator email
     * @param password    administrator password (validated by the policy)
     * @return the created account
     * @throws ValidacionException if an administrator already exists, the email is
     *         invalid or the password is weak
     */
    public Usuario crearPrimerAdministrador(final String correoTexto, final String password) {
        final Correo correo = Correo.de(correoTexto);
        PoliticaPassword.validar(password, correo);
        final PasswordHash hash = passwords.hash(password);
        final Usuario admin;
        try {
            admin = jdbc.inTransaction(() -> {
                if (!necesitaConfiguracionInicial()) {
                    throw new ValidacionException("Ya existe un administrador: la configuración inicial ya se hizo.");
                }
                return usuarios.insertar(new NuevoUsuario(correo, hash, Rol.ADMIN, false));
            });
        } catch (ClaveDuplicadaException e) {
            throw new ValidacionException("Ya existe una cuenta con ese correo.");
        }
        auditoria.registrar(admin.id(), AccionAuditoria.CREAR_PRIMER_ADMIN, "usuarios", admin.id(), null);
        return admin;
    }
}
