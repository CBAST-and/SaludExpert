package com.saludxpert.dominio;

/** Datos de una especialidad. La descripción es opcional. */
public record NuevaEspecialidad(String nombre, String descripcion) {

    public NuevaEspecialidad {
        nombre = Texto.requerido(nombre, "El nombre de la especialidad", 100);
        descripcion = Texto.opcional(descripcion, "La descripción", 500);
    }
}
