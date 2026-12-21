package com.saludxpert.dominio;

/**
 * Data to add a patient to the waiting list. Only the data itself is validated
 * here; the existence of the patient and doctor is checked by the service.
 *
 * @param pacienteId     patient who waits
 * @param especialidadId specialty wanted
 * @param doctorId       preferred doctor (optional)
 * @param nota           note for the staff (optional, at most 500 characters)
 */
public record NuevaEspera(long pacienteId, long especialidadId, Long doctorId, String nota) {

    public NuevaEspera {
        nota = Texto.opcional(nota, "La nota", 500);
    }
}
