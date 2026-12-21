package com.saludxpert.dominio;

/**
 * Appointments of one doctor in a period, for the administrator's report.
 *
 * @param doctorNombre full name of the doctor
 * @param especialidad name of the doctor's specialty
 * @param total        appointments booked
 * @param canceladas   how many were cancelled
 * @param atendidas    how many were finished
 */
public record CitasPorDoctor(String doctorNombre, String especialidad, long total, long canceladas,
        long atendidas) {
}
