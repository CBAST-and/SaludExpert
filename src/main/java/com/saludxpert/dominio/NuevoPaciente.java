package com.saludxpert.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Datos para registrar un paciente. Toda la validación vive en el dominio, una sola vez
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
