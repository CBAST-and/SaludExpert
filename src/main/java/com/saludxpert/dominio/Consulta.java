package com.saludxpert.dominio;

import java.time.LocalDateTime;

/**
 * A consultation recorded by the doctor for an appointment.
 *
 * @param id           database id
 * @param citaId       appointment it belongs to (one consultation per appointment)
 * @param notas        what the doctor found and did (required)
 * @param indicaciones prescription or instructions given to the patient; may be null
 * @param creadaEn     creation timestamp
 */
public record Consulta(long id, long citaId, String notas, String indicaciones, LocalDateTime creadaEn) {
}
