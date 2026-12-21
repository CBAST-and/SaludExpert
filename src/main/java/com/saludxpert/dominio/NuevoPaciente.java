package com.saludxpert.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Data to register a patient. All validation lives in the domain, once (v1 had
 * it copied in two controllers). Optional fields may be null.
 *
 * @param nombre          first name (required, trimmed)
 * @param apellido        last name (required, trimmed)
 * @param cedula          unique cedula (required)
 * @param telefono        contact phone (required)
 * @param genero          gender (required)
 * @param fechaNacimiento birth date (required, between 1900-01-01 and today)
 * @param estaturaCm      height in centimeters, or null (30-260)
 * @param pesoLb          weight in pounds, or null (1-700, two decimals)
 * @param tipoSangre      blood type, or null
 * @param nombreSeguro    insurance name, or null
 * @param direccion       address, or null
 * @param enfermedades    declared diseases, or null
 * @param antecedentes    medical background, or null
 */
public record NuevoPaciente(
        String nombre,
        String apellido,
        Cedula cedula,
        Telefono telefono,
        Genero genero,
        LocalDate fechaNacimiento,
        Integer estaturaCm,
        BigDecimal pesoLb,
        TipoSangre tipoSangre,
        String nombreSeguro,
        String direccion,
        String enfermedades,
        String antecedentes) {

    private static final LocalDate FECHA_MINIMA = LocalDate.of(1900, 1, 1);

    public NuevoPaciente {
        nombre = Texto.requerido(nombre, "El nombre", 100);
        apellido = Texto.requerido(apellido, "El apellido", 100);
        Objects.requireNonNull(cedula, "cedula");
        Objects.requireNonNull(telefono, "telefono");
        Objects.requireNonNull(genero, "genero");
        if (fechaNacimiento == null) {
            throw new ValidacionException("La fecha de nacimiento es obligatoria.");
        }
        if (fechaNacimiento.isAfter(LocalDate.now()) || fechaNacimiento.isBefore(FECHA_MINIMA)) {
            throw new ValidacionException("La fecha de nacimiento no es válida.");
        }
        estaturaCm = ValidacionesPaciente.estatura(estaturaCm);
        pesoLb = ValidacionesPaciente.peso(pesoLb);
        nombreSeguro = Texto.opcional(nombreSeguro, "El seguro", 100);
        direccion = Texto.opcional(direccion, "La dirección", 255);
        enfermedades = Texto.opcional(enfermedades, "Las enfermedades", ValidacionesPaciente.TEXTO_LARGO);
        antecedentes = Texto.opcional(antecedentes, "Los antecedentes", ValidacionesPaciente.TEXTO_LARGO);
    }
}
