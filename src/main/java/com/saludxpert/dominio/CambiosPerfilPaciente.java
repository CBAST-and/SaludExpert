package com.saludxpert.dominio;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * What a patient can edit in their own profile: contact and self-declared health
 * data. Identity data (name, cedula, birth date, gender) is not editable here.
 * Optional fields may be null, which clears the stored value.
 *
 * @param telefono      new contact phone (required)
 * @param estaturaCm    height in centimeters, or null
 * @param pesoLb        weight in pounds, or null
 * @param tipoSangre    blood type, or null
 * @param nombreSeguro  insurance name, or null
 * @param direccion     address, or null
 * @param enfermedades  declared diseases, or null
 * @param antecedentes  medical background, or null
 */
public record CambiosPerfilPaciente(
        Telefono telefono,
        Integer estaturaCm,
        BigDecimal pesoLb,
        TipoSangre tipoSangre,
        String nombreSeguro,
        String direccion,
        String enfermedades,
        String antecedentes) {

    public CambiosPerfilPaciente {
        Objects.requireNonNull(telefono, "telefono");
        estaturaCm = ValidacionesPaciente.estatura(estaturaCm);
        pesoLb = ValidacionesPaciente.peso(pesoLb);
        nombreSeguro = Texto.opcional(nombreSeguro, "El seguro", 100);
        direccion = Texto.opcional(direccion, "La dirección", 255);
        enfermedades = Texto.opcional(enfermedades, "Las enfermedades", ValidacionesPaciente.TEXTO_LARGO);
        antecedentes = Texto.opcional(antecedentes, "Los antecedentes", ValidacionesPaciente.TEXTO_LARGO);
    }
}
