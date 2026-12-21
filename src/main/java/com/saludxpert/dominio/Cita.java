package com.saludxpert.dominio;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * A medical appointment.
 *
 * @param id                 database id
 * @param pacienteId        id of the patient who books it
 * @param doctorId          id of the doctor who attends it
 * @param fecha             appointment date
 * @param hora              slot start time
 * @param motivo            reason for the visit
 * @param estado            current state
 * @param motivoCancelacion cancellation reason; null unless cancelled
 * @param creadaEn          creation timestamp
 */
public record Cita(
        long id,
        long pacienteId,
        long doctorId,
        LocalDate fecha,
        LocalTime hora,
        String motivo,
        EstadoCita estado,
        String motivoCancelacion,
        LocalDateTime creadaEn) {
}
