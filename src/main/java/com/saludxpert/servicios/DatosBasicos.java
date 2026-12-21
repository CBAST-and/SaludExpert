package com.saludxpert.servicios;

import com.saludxpert.dominio.Cedula;
import com.saludxpert.dominio.Genero;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.Telefono;
import java.time.LocalDate;

/**
 * Patient data reception may see: identification and contact, without clinical
 * information.
 *
 * @param id              patient id
 * @param nombre          first name
 * @param apellido        last name
 * @param cedula          cedula
 * @param telefono        phone
 * @param genero          gender
 * @param fechaNacimiento birth date
 * @param nombreSeguro    insurance name, or null
 * @param direccion       address, or null
 */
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

    /**
     * Copies only the non-clinical data of a patient.
     *
     * @param p full patient profile
     * @return the basic view
     */
    public static DatosBasicos de(final Paciente p) {
        return new DatosBasicos(p.id(), p.nombre(), p.apellido(), p.cedula(), p.telefono(), p.genero(),
                p.fechaNacimiento(), p.nombreSeguro(), p.direccion());
    }
}
