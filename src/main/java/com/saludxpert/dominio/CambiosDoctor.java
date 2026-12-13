package com.saludxpert.dominio;

import java.util.Objects;

/** Lo que el administrador puede cambiar de un doctor. La cédula y el correo no se cambian. */
public record CambiosDoctor(
        String nombre,
        String apellidos,
        Telefono telefono,
        Genero genero,
        Integer edad,
        long especialidadId) {

    public CambiosDoctor {
        nombre = Texto.requerido(nombre, "El nombre", 100);
        apellidos = Texto.requerido(apellidos, "Los apellidos", 100);
        Objects.requireNonNull(telefono, "telefono");
        Objects.requireNonNull(genero, "genero");
        edad = ValidacionesPersonal.edad(edad);
    }
}
