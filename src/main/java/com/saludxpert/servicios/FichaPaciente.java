package com.saludxpert.servicios;

/**
 * A patient's record. {@code clinicos} is null when the requester has no
 * permission to see health data.
 *
 * @param basicos  identification and contact data
 * @param clinicos health data, or null if not allowed
 */
public record FichaPaciente(DatosBasicos basicos, DatosClinicos clinicos) {

    /** @return true if the record includes health data */
    public boolean incluyeDatosClinicos() {
        return clinicos != null;
    }
}
