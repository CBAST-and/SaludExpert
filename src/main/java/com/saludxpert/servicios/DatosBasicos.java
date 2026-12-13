package com.saludxpert.servicios;

import com.saludxpert.dominio.Cedula;
import com.saludxpert.dominio.Genero;
import com.saludxpert.dominio.Paciente;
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

    /** Copia solo los datos no clínicos de un paciente. */
    public static DatosBasicos de(final Paciente p) {
        return new DatosBasicos(p.id(), p.nombre(), p.apellido(), p.cedula(), p.telefono(), p.genero(),
                p.fechaNacimiento(), p.nombreSeguro(), p.direccion());
    }
}
