package com.saludxpert.dominio;

import java.time.LocalDateTime;

/**
 * A patient's request to be called when a slot is available.
 *
 * @param id             database id
 * @param pacienteId     patient waiting
 * @param especialidadId specialty wanted
 * @param doctorId       preferred doctor, or null for any doctor of the specialty
 * @param nota           note for the staff; may be null
 * @param creadaEn       request timestamp
 */
public record ListaEspera(long id, long pacienteId, long especialidadId, Long doctorId, String nota,
        LocalDateTime creadaEn) {
}
