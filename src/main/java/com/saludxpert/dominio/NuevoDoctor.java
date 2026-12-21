package com.saludxpert.dominio;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Data to register a doctor. {@code fechaNacimiento} may be null.
 *
 * @param nombre          first name (required, trimmed)
 * @param apellidos       last names (required, trimmed)
 * @param cedula          unique cedula (required)
 * @param telefono        contact phone (required)
 * @param genero          gender (required)
 * @param fechaNacimiento birth date, or null; must correspond to 18-120 years
 * @param especialidadId  id of the doctor's specialty
 */
public record NuevoDoctor(
        String nombre,
        String apellidos,
        Cedula cedula,
        Telefono telefono,
        Genero genero,
        LocalDate fechaNacimiento,
        long especialidadId) {

    public NuevoDoctor {
        nombre = Texto.requerido(nombre, "El nombre", 100);
        apellidos = Texto.requerido(apellidos, "Los apellidos", 100);
        Objects.requireNonNull(cedula, "cedula");
        Objects.requireNonNull(telefono, "telefono");
        Objects.requireNonNull(genero, "genero");
        fechaNacimiento = ValidacionesPersonal.fechaNacimiento(fechaNacimiento);
    }
}
