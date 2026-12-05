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
 * Creación del primer administrador. El esquema no trae ninguna cuenta ni contraseña conocida:
 * al primer arranque la aplicación muestra un asistente que llama a este servicio. Solo funciona
 * mientras no exista ningún administrador.
 */
public final class PrimerArranqueServicio {

    private final Jdbc jdbc;
    private final UsuarioRepositorio usuarios;
    private final PasswordService passwords;
    private final AuditoriaServicio auditoria;

    public PrimerArranqueServicio(final Jdbc jdbc, final UsuarioRepositorio usuarios, final PasswordService passwords,
            final AuditoriaServicio auditoria) {
        this.jdbc = jdbc;
        this.usuarios = usuarios;
        this.passwords = passwords;
        this.auditoria = auditoria;
    }

    /** ¿Todavía no hay ningún administrador? */
    public boolean necesitaConfiguracionInicial() {
        return usuarios.listarPorRol(Rol.ADMIN).isEmpty();
    }

    /**
     * @throws ValidacionException si ya hay un administrador, el correo es inválido o la contraseña es débil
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
