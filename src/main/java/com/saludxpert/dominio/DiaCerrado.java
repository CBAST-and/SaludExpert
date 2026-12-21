package com.saludxpert.dominio;

import java.time.LocalDate;
import java.util.Objects;

/**
 * A day the center does not open (holiday, maintenance closure...).
 *
 * @param fecha  the closed day
 * @param motivo reason shown to users (required)
 */
public record DiaCerrado(LocalDate fecha, String motivo) {

    public DiaCerrado {
        Objects.requireNonNull(fecha, "fecha");
        motivo = Texto.requerido(motivo, "El motivo del cierre", 200);
    }
}
