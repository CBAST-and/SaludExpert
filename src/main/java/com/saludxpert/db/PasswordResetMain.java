package com.saludxpert.db;

import com.saludxpert.config.AppConfig;
import com.saludxpert.datos.UsuarioRepositorio;
import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.Usuario;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.PasswordService;
import com.saludxpert.seguridad.PoliticaPassword;

/**
 * Resets an account's password without the interface, for when nobody can log
 * in (forgotten password with no other administrator to reset it).
 * Usage: {@code mvn compile exec:java@reset-password -Dcorreo=... -Dpassword=...}
 * (requires a reachable database). The new password is temporary: the person
 * must change it on the next login.
 */
public final class PasswordResetMain {

    private PasswordResetMain() {
    }

    /**
     * @param args ignored (the email and password come as -D properties)
     */
    public static void main(final String[] args) {
        final String correo = System.getProperty("correo");
        final String password = System.getProperty("password");
        if (correo == null || correo.isBlank() || password == null || password.isEmpty()) {
            throw new IllegalArgumentException("Uso: mvn compile exec:java@reset-password "
                    + "-Dcorreo=<correo> -Dpassword=<nueva contraseña>");
        }
        final AppConfig config = AppConfig.load();
        try (Database database = Database.open(config.database())) {
            final UsuarioRepositorio usuarios = new UsuarioRepositorio(new Jdbc(database.dataSource()));
            final Usuario usuario = usuarios.buscarPorCorreo(Correo.de(correo))
                    .orElseThrow(() -> new ValidacionException("No existe una cuenta con ese correo."));
            PoliticaPassword.validar(password, usuario.correo());
            usuarios.cambiarPassword(usuario.id(), PasswordService.produccion().hash(password), true);
            System.out.println("Contraseña actualizada para la cuenta " + usuario.id() + " (" + usuario.rol()
                    + "). Debe cambiarla al iniciar sesión.");
        }
    }
}
