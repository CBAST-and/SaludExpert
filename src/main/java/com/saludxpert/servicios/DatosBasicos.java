package com.saludxpert.servicios;

import com.saludxpert.dominio.Cedula;
import com.saludxpert.dominio.Genero;
import com.saludxpert.dominio.Telefono;
import java.time.LocalDate;

/** Datos de un paciente que puede ver recepción: identificación y contacto, sin información clínica. */
public record DatosBasicos(
        long id,
        String nombre,
        String apellido,
        Cedula cedula,
        Telefono telefono,
        Genero genero,
        LocalDate fechaNacimiento,
        String nombreSeguro,
        String direccion) {
}
