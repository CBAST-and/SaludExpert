package com.saludxpert.dominio;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Perfil de recepcionista. fechaNacimiento puede ser null. */
public record Recepcionista(
        long id,
        long usuarioId,
        String nombre,
        String apellidos,
        Cedula cedula,
        Telefono telefono,
        Genero genero,
        LocalDate fechaNacimiento,
        Correo correo,
        boolean activo,
        LocalDateTime registradoEn) {

    public String nombreCompleto() {
        return nombre + " " + apellidos;
    }
}
