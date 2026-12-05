package com.saludxpert.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;

/**
 * Perfil de paciente. estaturaCm, pesoLb, tipoSangre, nombreSeguro, direccion,
 * enfermedades y antecedentes pueden ser null cuando no se registraron.
 */
public record Paciente(
        long id,
        long usuarioId,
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
        String antecedentes,
        LocalDateTime registradoEn) {

    public String nombreCompleto() {
        return nombre + " " + apellido;
    }

    public int edad(final LocalDate hoy) {
        return Period.between(fechaNacimiento, hoy).getYears();
    }
}
