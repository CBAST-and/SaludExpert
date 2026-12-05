package com.saludxpert.servicios;

/** Ficha de un paciente. clinicos es null cuando quien la pide no tiene permiso para ver datos de salud. */
public record FichaPaciente(DatosBasicos basicos, DatosClinicos clinicos) {

    public boolean incluyeDatosClinicos() {
        return clinicos != null;
    }
}
