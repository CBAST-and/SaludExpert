package com.saludxpert.dominio;

/**
 * Data recorded in a consultation. Only the data itself is validated here; who
 * may write it and when is decided by the consultation service.
 *
 * @param notas       what the doctor found and did (required, at most 4000 characters)
 * @param indicaciones prescription or instructions for the patient (optional, at most 4000 characters)
 */
public record NuevaConsulta(String notas, String indicaciones) {

    public NuevaConsulta {
        notas = Texto.requerido(notas, "Las notas de la consulta", 4000);
        indicaciones = Texto.opcional(indicaciones, "Las indicaciones", 4000);
    }
}
