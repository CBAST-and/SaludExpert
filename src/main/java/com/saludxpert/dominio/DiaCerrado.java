package com.saludxpert.dominio;

import java.time.LocalDate;
import java.util.Objects;

/** Un día en que el centro no atiende (feriado, cierre por mantenimiento...). */
public record DiaCerrado(LocalDate fecha, String motivo) {

    public DiaCerrado {
        Objects.requireNonNull(fecha, "fecha");
        motivo = Texto.requerido(motivo, "El motivo del cierre", 200);
    }
}
