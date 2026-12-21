package com.saludxpert.dominio;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Receptionist profile. {@code fechaNacimiento} may be null.
 *
 * @param id              profile id
 * @param usuarioId       id of the owning account
 * @param nombre          first name
 * @param apellidos       last names
 * @param cedula          unique cedula
 * @param telefono        contact phone
 * @param genero          gender
 * @param fechaNacimiento birth date, or null if not recorded
 * @param correo          email of the owning account
 * @param activo          whether the account is active
 * @param registradoEn    profile creation timestamp
 */
public record Recepcionista(
        long id,
        long usuarioId,
        String nombre,
        String apellidos,
        Cedula cedula,
        Telefono telefono,
        Genero genero,
        LocalDate fechaNacimiento,
        Correo correo,
        boolean activo,
        LocalDateTime registradoEn) {

    /** @return first name and last names joined by a space */
    public String nombreCompleto() {
        return nombre + " " + apellidos;
    }
}
