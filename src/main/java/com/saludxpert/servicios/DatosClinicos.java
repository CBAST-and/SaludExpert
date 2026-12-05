package com.saludxpert.servicios;

import com.saludxpert.dominio.TipoSangre;
import java.math.BigDecimal;

/** Información de salud. Solo la ve el propio paciente o un doctor con una cita con él. Puede traer campos null. */
public record DatosClinicos(
        Integer estaturaCm,
        BigDecimal pesoLb,
        TipoSangre tipoSangre,
        String enfermedades,
        String antecedentes) {
}
