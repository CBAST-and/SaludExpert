package com.saludxpert.dominio;

/**
 * Medical specialty.
 *
 * @param id          database id
 * @param nombre      unique display name
 * @param descripcion optional description; null if none
 */
public record Especialidad(long id, String nombre, String descripcion) {
}
