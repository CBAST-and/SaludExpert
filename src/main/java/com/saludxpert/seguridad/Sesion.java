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
 */
public record Sesion(
        long usuarioId,
        Correo correo,
        Rol rol,
        Long perfilId,
        boolean debeCambiarPassword,
        LocalDateTime inicio) {

    public boolean puede(final Permiso permiso) {
        return Autorizacion.puede(rol, permiso);
    }

    /** @throws AccesoDenegadoException si el rol no tiene ese permiso */
    public void exigir(final Permiso permiso) {
        if (!puede(permiso)) {
            throw new AccesoDenegadoException();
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
