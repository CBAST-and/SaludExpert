package com.saludxpert.dominio;

/** Reglas compartidas de los datos del personal (doctores y recepcionistas). */
final class ValidacionesPersonal {

    private ValidacionesPersonal() {
    }

    static Integer edad(final Integer edad) {
        if (edad != null && (edad < 18 || edad > 120)) {
            throw new ValidacionException("La edad debe estar entre 18 y 120 años.");
        }
        return edad;
    }
}
