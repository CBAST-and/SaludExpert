package com.saludxpert.servicios;

import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.Especialidad;

/**
 * What anyone with a session may see of a doctor when choosing whom to book
 * with: name and specialty. It does not include cedula, phone, birth date or
 * email.
 *
 * @param id          doctor id
 * @param nombre      first name
 * @param apellidos   last names
 * @param especialidad medical specialty
 */
public record DoctorPublico(long id, String nombre, String apellidos, Especialidad especialidad) {

    /**
     * Projects a full doctor profile onto its public fields.
     *
     * @param d full profile
     * @return the public view
     */
    public static DoctorPublico de(final Doctor d) {
        return new DoctorPublico(d.id(), d.nombre(), d.apellidos(), d.especialidad());
    }

    /** @return first name and last names joined by a space */
    public String nombreCompleto() {
        return nombre + " " + apellidos;
    }
}
