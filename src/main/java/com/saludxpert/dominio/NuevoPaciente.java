package com.saludxpert.dominio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Datos para registrar un paciente. Toda la validación vive aquí, una sola vez
 * (la v1 la tenía copiada en dos controladores). Los campos opcionales pueden ser null.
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
    private static final int ESTATURA_MIN_CM = 30;
    private static final int ESTATURA_MAX_CM = 260;
    private static final BigDecimal PESO_MIN_LB = BigDecimal.ONE;
    private static final BigDecimal PESO_MAX_LB = BigDecimal.valueOf(700);
    private static final int TEXTO_LARGO = 5000;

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
        if (estaturaCm != null && (estaturaCm < ESTATURA_MIN_CM || estaturaCm > ESTATURA_MAX_CM)) {
            throw new ValidacionException("La estatura debe estar entre " + ESTATURA_MIN_CM
                    + " y " + ESTATURA_MAX_CM + " cm.");
        }
        if (pesoLb != null) {
            pesoLb = pesoLb.setScale(2, RoundingMode.HALF_UP);
            if (pesoLb.compareTo(PESO_MIN_LB) < 0 || pesoLb.compareTo(PESO_MAX_LB) > 0) {
                throw new ValidacionException("El peso debe estar entre 1 y 700 libras.");
            }
        }
        nombreSeguro = Texto.opcional(nombreSeguro, "El seguro", 100);
        direccion = Texto.opcional(direccion, "La dirección", 255);
        enfermedades = Texto.opcional(enfermedades, "Las enfermedades", TEXTO_LARGO);
        antecedentes = Texto.opcional(antecedentes, "Los antecedentes", TEXTO_LARGO);
    }
}
