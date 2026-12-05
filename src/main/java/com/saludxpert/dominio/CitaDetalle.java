package com.saludxpert.dominio;

/** Una cita junto con los nombres que muestran las tablas de la interfaz. */
public record CitaDetalle(Cita cita, String pacienteNombre, String doctorNombre, String especialidad) {
}
