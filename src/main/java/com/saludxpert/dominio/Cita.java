package com.saludxpert.dominio;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** Cita médica. motivoCancelacion es null salvo en citas canceladas. */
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
