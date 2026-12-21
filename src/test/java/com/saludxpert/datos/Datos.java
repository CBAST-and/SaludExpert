package com.saludxpert.datos;

import com.saludxpert.dominio.Cedula;
import com.saludxpert.dominio.Correo;
import com.saludxpert.dominio.Genero;
import com.saludxpert.dominio.NuevaRecepcionista;
import com.saludxpert.dominio.NuevoDoctor;
import com.saludxpert.dominio.NuevoPaciente;
import com.saludxpert.dominio.NuevoUsuario;
import com.saludxpert.dominio.PasswordHash;
import com.saludxpert.dominio.Rol;
import com.saludxpert.dominio.Telefono;
import com.saludxpert.dominio.TipoSangre;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Datos de ejemplo para las pruebas. */
public final class Datos {

    public static final PasswordHash HASH = new PasswordHash("$argon2id$v=19$m=65536,t=3,p=1$" + "a".repeat(22) + "$" + "a".repeat(43));

    private Datos() {
    }

    public static NuevoUsuario usuario(final String correo, final Rol rol) {
        return new NuevoUsuario(Correo.de(correo), HASH, rol, false);
    }

    /** Paciente con todos los campos. La cédula debe tener 11 dígitos. */
    public static NuevoPaciente pacienteCompleto(final String cedula) {
        return new NuevoPaciente("Ana", "Pérez", Cedula.de(cedula), Telefono.de("809-555-1234"), Genero.FEMENINO,
                LocalDate.of(1990, 5, 17), 165, new BigDecimal("150.55"), TipoSangre.O_POSITIVO, "ARS Semma",
                "Calle Duarte #5, Higüey", "Hipertensión", "Cirugía de apéndice en 2015");
    }

    /** Paciente con solo los campos obligatorios. */
    public static NuevoPaciente pacienteMinimo(final String cedula) {
        return new NuevoPaciente("Beto", "Díaz", Cedula.de(cedula), Telefono.de("8295550000"), Genero.MASCULINO,
                LocalDate.of(1985, 1, 2), null, null, null, null, null, null, null);
    }

    public static NuevoDoctor doctor(final String cedula, final long especialidadId) {
        return new NuevoDoctor("Luis", "Gómez", Cedula.de(cedula), Telefono.de("8091112222"), Genero.MASCULINO,
                LocalDate.of(1985, 6, 15), especialidadId);
    }

    public static NuevaRecepcionista recepcionista(final String cedula) {
        return new NuevaRecepcionista("Rita", "Mora", Cedula.de(cedula), Telefono.de("8093334444"), Genero.FEMENINO,
                LocalDate.of(1996, 3, 2));
    }
}
