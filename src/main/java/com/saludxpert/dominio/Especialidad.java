package com.saludxpert.dominio;

/** Especialidad médica. La descripción es opcional (null si no tiene). */
public record Especialidad(long id, String nombre, String descripcion) {
}
