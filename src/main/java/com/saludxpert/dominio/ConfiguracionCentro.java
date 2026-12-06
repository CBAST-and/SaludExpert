package com.saludxpert.dominio;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.Objects;

/**
 * Reglas de agendamiento de un centro médico. Cada centro configura las suyas; nada de esto está
 * escrito en el código.
 *
 * @param nombre                  nombre del centro, tal como se muestra en la aplicación
 * @param duracionFranjaMin       minutos que dura cada cita (5 a 240)
 * @param antelacionMinimaMin     con cuántos minutos de anticipación como mínimo hay que pedir una cita
 * @param diasMaxAnticipacion     con cuántos días de anticipación como máximo se puede pedir una cita
 * @param horasLimiteCancelacion  hasta cuántas horas antes de la cita puede un paciente cancelarla o moverla
 * @param maxCitasPendientes      cuántas citas pendientes puede tener un paciente a la vez
 * @param zonaHoraria             zona horaria del centro: de ella salen "hoy" y "ahora"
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

    /** Interpreta el nombre de una zona horaria (por ejemplo "America/Santo_Domingo"). */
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
