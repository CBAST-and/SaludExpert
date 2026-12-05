package com.saludxpert.dominio;

import java.util.Objects;

/** Datos para registrar un doctor. edad puede ser null. */
public record NuevoDoctor(
        String nombre,
        String apellidos,
        Cedula cedula,
        Telefono telefono,
        Genero genero,
        Integer edad,
        long especialidadId) {

    public NuevoDoctor {
        nombre = Texto.requerido(nombre, "El nombre", 100);
        apellidos = Texto.requerido(apellidos, "Los apellidos", 100);
        Objects.requireNonNull(cedula, "cedula");
        Objects.requireNonNull(telefono, "telefono");
        Objects.requireNonNull(genero, "genero");
        if (edad != null && (edad < 18 || edad > 120)) {
            throw new ValidacionException("La edad debe estar entre 18 y 120 años.");
        }
    }
}
