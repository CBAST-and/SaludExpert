package com.saludxpert.dominio;

/**
 * A waiting-list request together with the names shown in interface tables.
 *
 * @param espera         the request
 * @param pacienteNombre full name of the patient
 * @param especialidad   name of the specialty wanted
 * @param doctorNombre   full name of the preferred doctor, or null if any doctor is accepted
 */
public record EsperaDetalle(ListaEspera espera, String pacienteNombre, String especialidad,
        String doctorNombre) {
}
