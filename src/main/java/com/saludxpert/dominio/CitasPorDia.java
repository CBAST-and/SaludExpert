package com.saludxpert.dominio;

import java.time.LocalDate;

/**
 * Appointments of one day, for the administrator's report.
 *
 * @param fecha      day
 * @param total      appointments booked
 * @param canceladas how many were cancelled
 */
public record CitasPorDia(LocalDate fecha, long total, long canceladas) {
}
