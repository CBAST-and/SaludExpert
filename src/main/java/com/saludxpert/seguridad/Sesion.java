package com.saludxpert.seguridad;

import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.Rol;
import java.time.LocalDateTime;

/**
 * Quién ha iniciado sesión. Se pasa a cada operación de los servicios, que verifican el
 * permiso; la pantalla nunca decide por su cuenta qué está permitido.
 *
 * <p>perfilId es el id del paciente, doctor o recepcionista de la cuenta, y es null
 * para el administrador, que no tiene perfil.
 *
 * <p>Mientras {@code debeCambiarPassword} sea verdadero (contraseña temporal), lo único permitido es
 * cambiar la contraseña. Se hace cumplir aquí, en el servidor, y no solo en la pantalla.
 */
public record Sesion(
        long usuarioId,
        Correo correo,
        Rol rol,
        Long perfilId,
        boolean debeCambiarPassword,
        LocalDateTime inicio) {

    static final String MENSAJE_CAMBIAR_PASSWORD = "Debes cambiar tu contraseña antes de continuar.";

    public boolean puede(final Permiso permiso) {
        if (debeCambiarPassword && permiso != Permiso.CAMBIAR_PROPIA_PASSWORD) {
            return false;
        }
        return Autorizacion.puede(rol, permiso);
    }

    /** @throws AccesoDenegadoException si el rol no tiene ese permiso o falta cambiar la contraseña temporal */
    public void exigir(final Permiso permiso) {
        if (permiso != Permiso.CAMBIAR_PROPIA_PASSWORD) {
            exigirContrasenaDefinitiva();
        }
        if (!puede(permiso)) {
            throw new AccesoDenegadoException();
        }
    }

    /** Para operaciones sin permiso específico (por ejemplo, consultar la configuración del centro). */
    public void exigirContrasenaDefinitiva() {
        if (debeCambiarPassword) {
            throw new AccesoDenegadoException(MENSAJE_CAMBIAR_PASSWORD);
        }
    }

    /** Id del perfil propio (paciente, doctor o recepcionista). */
    public long perfilIdObligatorio() {
        if (perfilId == null) {
            throw new IllegalStateException("La cuenta " + rol + " no tiene perfil.");
        }
        return perfilId;
    }

    public Sesion conDebeCambiarPassword(final boolean valor) {
        return new Sesion(usuarioId, correo, rol, perfilId, valor, inicio);
    }
}
