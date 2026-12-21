package com.saludxpert.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;

/**
 * Patient profile. {@code estaturaCm}, {@code pesoLb}, {@code tipoSangre},
 * {@code nombreSeguro}, {@code direccion}, {@code enfermedades} and
 * {@code antecedentes} may be null when not recorded.
 *
 * @param id               profile id
 * @param usuarioId        id of the owning account
 * @param nombre           first name
 * @param apellido         last name
 * @param cedula           unique cedula
 * @param telefono         contact phone
 * @param genero           gender
 * @param fechaNacimiento  birth date (always present for patients)
 * @param estaturaCm       height in centimeters, or null
 * @param pesoLb           weight in pounds, or null
 * @param tipoSangre       blood type, or null
 * @param nombreSeguro     insurance name, or null
 * @param direccion        address, or null
 * @param enfermedades     declared diseases, or null
 * @param antecedentes     medical background, or null
 * @param registradoEn     profile creation timestamp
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

    /** @return first name and last name joined by a space */
    public String nombreCompleto() {
        return nombre + " " + apellido;
    }

    /**
     * Age in whole years, computed against the supplied date (never the system
     * clock, so it is testable and consistent within one operation).
     *
     * @param hoy reference date
     * @return completed years between the birth date and {@code hoy}
     */
    public int edad(final LocalDate hoy) {
        return Period.between(fechaNacimiento, hoy).getYears();
    }
}
