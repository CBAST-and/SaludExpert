package com.saludxpert.servicios;

import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.Especialidad;

/**
 * Lo que cualquier persona con sesión puede ver de un doctor para elegirlo al agendar: su nombre y su
 * especialidad. No incluye cédula, teléfono, edad ni correo.
 */
public record DoctorPublico(long id, String nombre, String apellidos, Especialidad especialidad) {

    public static DoctorPublico de(final Doctor d) {
        return new DoctorPublico(d.id(), d.nombre(), d.apellidos(), d.especialidad());
    }

    public String nombreCompleto() {
        return nombre + " " + apellidos;
    }
}
