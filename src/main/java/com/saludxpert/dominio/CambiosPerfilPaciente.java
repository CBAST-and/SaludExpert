package com.saludxpert.dominio;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Lo que un paciente puede editar de su propio perfil: contacto y datos de salud declarados.
 * Los datos de identidad (nombre, cédula, fecha de nacimiento, género) no se editan desde aquí.
 * Los campos opcionales pueden ser null (borran el dato).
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
