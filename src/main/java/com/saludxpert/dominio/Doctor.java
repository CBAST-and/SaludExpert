package com.saludxpert.dominio;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Doctor profile. {@code fechaNacimiento} may be null; {@code activo} reflects
 * whether the account can log in and receive appointments.
 *
 * @param id              profile id
 * @param usuarioId       id of the owning account
 * @param nombre          first name
 * @param apellidos       last names
 * @param cedula          unique cedula
 * @param telefono        contact phone
 * @param genero          gender
 * @param fechaNacimiento birth date, or null if not recorded
 * @param especialidad    medical specialty
 * @param correo          email of the owning account (login identifier)
 * @param activo          whether the account is active
 * @param registradoEn    profile creation timestamp
 */
public record Doctor(
        long id,
        long usuarioId,
        String nombre,
        String apellidos,
        Cedula cedula,
        Telefono telefono,
        Genero genero,
        LocalDate fechaNacimiento,
        Especialidad especialidad,
        Correo correo,
        boolean activo,
        LocalDateTime registradoEn) {

    /** @return first name and last names joined by a space */
    public String nombreCompleto() {
        return nombre + " " + apellidos;
    }
}
