package com.saludxpert.dominio;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;

/**
 * Datos para reservar una cita. Aquí solo se validan los datos en sí; las reglas
 * de horario (franjas de 30 minutos, no reservar en el pasado) las aplica el
 * servicio de citas en la Etapa 5.
 */
public record NuevaCita(long pacienteId, long doctorId, LocalDate fecha, LocalTime hora, String motivo) {

    public NuevaCita {
        Objects.requireNonNull(fecha, "fecha");
        Objects.requireNonNull(hora, "hora");
        motivo = Texto.requerido(motivo, "El motivo de la consulta", 500);
    }
}
