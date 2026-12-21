package com.saludxpert.servicios;

import com.saludxpert.dominio.TipoSangre;
import java.math.BigDecimal;

/**
 * Health information. Only the patient themselves or a doctor with an
 * appointment with them may see it. Fields may be null when not recorded.
 *
 * @param estaturaCm    height in centimeters, or null
 * @param pesoLb        weight in pounds, or null
 * @param tipoSangre    blood type, or null
 * @param enfermedades  declared diseases, or null
 * @param antecedentes  medical background, or null
 */
public record DatosClinicos(
        Integer estaturaCm,
        BigDecimal pesoLb,
        TipoSangre tipoSangre,
        String enfermedades,
        String antecedentes) {
}
