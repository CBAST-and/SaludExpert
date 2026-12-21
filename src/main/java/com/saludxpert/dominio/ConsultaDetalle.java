package com.saludxpert.dominio;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * A consultation together with the appointment and doctor data shown in the
 * patient's list.
 *
 * @param consulta     the consultation
 * @param fecha        appointment date
 * @param hora         appointment start
 * @param doctorNombre full name of the doctor
 * @param especialidad name of the doctor's specialty
 */
public record ConsultaDetalle(Consulta consulta, LocalDate fecha, LocalTime hora, String doctorNombre,
        String especialidad) {
}
