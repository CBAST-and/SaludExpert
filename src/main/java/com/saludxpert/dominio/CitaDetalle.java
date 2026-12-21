package com.saludxpert.dominio;

/**
 * An appointment together with the names shown in interface tables.
 *
 * @param cita           the appointment
 * @param pacienteNombre full name of the patient
 * @param doctorNombre   full name of the doctor
 * @param especialidad   name of the doctor's specialty
 */
public record CitaDetalle(Cita cita, String pacienteNombre, String doctorNombre, String especialidad) {
}
