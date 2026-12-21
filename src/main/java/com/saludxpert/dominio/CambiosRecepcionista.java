package com.saludxpert.dominio;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Fields an administrator can change in a receptionist profile. Cedula and email
 * are immutable.
 *
 * @param nombre          new first name (required, trimmed)
 * @param apellidos       new last names (required, trimmed)
 * @param telefono        new contact phone (required)
 * @param genero          new gender (required)
 * @param fechaNacimiento new birth date, or null to clear it
 */
public record CambiosRecepcionista(
        String nombre,
        String apellidos,
        Telefono telefono,
        Genero genero,
        LocalDate fechaNacimiento) {

    public CambiosRecepcionista {
        nombre = Texto.requerido(nombre, "El nombre", 100);
        apellidos = Texto.requerido(apellidos, "Los apellidos", 100);
        Objects.requireNonNull(telefono, "telefono");
        Objects.requireNonNull(genero, "genero");
        fechaNacimiento = ValidacionesPersonal.fechaNacimiento(fechaNacimiento);
    }
}
