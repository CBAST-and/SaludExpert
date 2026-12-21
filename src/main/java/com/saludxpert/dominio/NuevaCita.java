package com.saludxpert.dominio;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;

/**
 * Data to book an appointment. Only the data itself is validated here; the
 * schedule rules (slot grid, no booking in the past) are applied by the
 * appointment service.
 *
 * @param pacienteId id of the patient
 * @param doctorId   id of the doctor
 * @param fecha      appointment date (required)
 * @param hora       slot start time (required)
 * @param motivo     reason for the visit (required, at most 500 characters)
 */
public record NuevaCita(long pacienteId, long doctorId, LocalDate fecha, LocalTime hora, String motivo) {

    public NuevaCita {
        Objects.requireNonNull(fecha, "fecha");
        Objects.requireNonNull(hora, "hora");
        motivo = Texto.requerido(motivo, "El motivo de la consulta", 500);
    }
}
