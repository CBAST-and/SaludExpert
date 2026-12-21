package com.saludxpert.dominio;

import java.time.LocalDate;
import java.util.Objects;

/** Datos para registrar una recepcionista. fechaNacimiento puede ser null. */
public record NuevaRecepcionista(
        String nombre,
        String apellidos,
        Cedula cedula,
        Telefono telefono,
        Genero genero,
        LocalDate fechaNacimiento) {

    public NuevaRecepcionista {
        nombre = Texto.requerido(nombre, "El nombre", 100);
        apellidos = Texto.requerido(apellidos, "Los apellidos", 100);
        Objects.requireNonNull(cedula, "cedula");
        Objects.requireNonNull(telefono, "telefono");
        Objects.requireNonNull(genero, "genero");
        fechaNacimiento = ValidacionesPersonal.fechaNacimiento(fechaNacimiento);
    }
}
