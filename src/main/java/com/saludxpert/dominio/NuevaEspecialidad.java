package com.saludxpert.dominio;

/**
 * Data of a specialty. The description is optional.
 *
 * @param nombre      display name (required, at most 100 characters)
 * @param descripcion optional description (at most 500 characters); null if blank
 */
public record NuevaEspecialidad(String nombre, String descripcion) {

    public NuevaEspecialidad {
        nombre = Texto.requerido(nombre, "El nombre de la especialidad", 100);
        descripcion = Texto.opcional(descripcion, "La descripción", 500);
    }
}
