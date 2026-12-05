package com.saludxpert.dominio;

import java.time.LocalDateTime;

/** Perfil de doctor. edad puede ser null. */
public record Doctor(
        long id,
        long usuarioId,
        String nombre,
        String apellidos,
        Cedula cedula,
        Telefono telefono,
        Genero genero,
        Integer edad,
        Especialidad especialidad,
        LocalDateTime registradoEn) {

    public String nombreCompleto() {
        return nombre + " " + apellidos;
    }
}
