package com.saludxpert.dominio;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Perfil de doctor. fechaNacimiento puede ser null. activo refleja si su cuenta puede iniciar sesión y recibir citas. */
public record Doctor(
        long id,
        long usuarioId,
        String nombre,
        String apellidos,
        Cedula cedula,
        Telefono telefono,
        Genero genero,
        LocalDate fechaNacimiento,
        Especialidad especialidad,
        Correo correo,
        boolean activo,
        LocalDateTime registradoEn) {

    public String nombreCompleto() {
        return nombre + " " + apellidos;
    }
}
