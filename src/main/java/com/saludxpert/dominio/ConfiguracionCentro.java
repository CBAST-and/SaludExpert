package com.saludxpert.dominio;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.Objects;

/**
 * Scheduling rules of a medical center. Each center configures its own; none of
 * this is hardcoded.
 *
 * @param nombre                 center name, as shown in the application
 * @param duracionFranjaMin      minutes each appointment lasts (5 to 240)
 * @param antelacionMinimaMin    minimum minutes of lead time required to book
 * @param diasMaxAnticipacion    maximum days ahead an appointment can be booked
 * @param horasLimiteCancelacion hours before the appointment when a patient can still cancel or move it
 * @param maxCitasPendientes     pending appointments a patient may hold at once
 * @param zonaHoraria           center time zone: "today" and "now" come from it
 */
public record ConfiguracionCentro(
        String nombre,
        int duracionFranjaMin,
        int antelacionMinimaMin,
        int diasMaxAnticipacion,
        int horasLimiteCancelacion,
        int maxCitasPendientes,
        ZoneId zonaHoraria) {

    public ConfiguracionCentro {
        nombre = Texto.requerido(nombre, "El nombre del centro", 150);
        rango(duracionFranjaMin, 5, 240, "La duración de la franja (minutos)");
        rango(antelacionMinimaMin, 0, 10_080, "La antelación mínima (minutos)");
        rango(diasMaxAnticipacion, 1, 730, "Los días máximos de anticipación");
        rango(horasLimiteCancelacion, 0, 720, "Las horas límite para cancelar");
        rango(maxCitasPendientes, 1, 50, "El máximo de citas pendientes por paciente");
        Objects.requireNonNull(zonaHoraria, "zonaHoraria");
    }

    /**
     * Parses a time-zone name (for example "America/Santo_Domingo").
     *
     * @param id IANA time-zone id
     * @return the resolved zone
     * @throws ValidacionException if the id is null, blank or unknown
     */
    public static ZoneId zona(final String id) {
        try {
            return ZoneId.of(id == null ? "" : id.trim());
        } catch (DateTimeException e) {
            throw new ValidacionException("La zona horaria no es válida: " + id);
        }
    }

    private static void rango(final int valor, final int min, final int max, final String campo) {
        if (valor < min || valor > max) {
            throw new ValidacionException(campo + " debe estar entre " + min + " y " + max + ".");
        }
    }
}
