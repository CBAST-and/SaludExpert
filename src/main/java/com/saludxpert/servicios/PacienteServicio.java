package com.saludxpert.servicios;

import com.saludxpert.datos.PacienteRepositorio;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.Permiso;
import com.saludxpert.seguridad.Sesion;
import java.util.List;

/**
 * Patient search for reception. It only returns basic data ({@link DatosBasicos}),
 * never clinical information, and requires a minimum text and caps the results
 * so the full list cannot be dumped.
 */
public final class PacienteServicio {

    static final int TEXTO_MINIMO = 2;
    static final int LIMITE_RESULTADOS = 50;

    private final PacienteRepositorio pacientes;

    /**
     * @param pacientes patient profiles
     */
    public PacienteServicio(final PacienteRepositorio pacientes) {
        this.pacientes = pacientes;
    }

    /**
     * Searches by full name or, if the text is only digits, by cedula (complete
     * or partial). Returns at most {@value #LIMITE_RESULTADOS} results.
     *
     * @param sesion caller session (reception)
     * @param texto  search text of at least {@value #TEXTO_MINIMO} characters
     * @return matching patients as basic data
     * @throws ValidacionException if the text is too short
     */
    public List<DatosBasicos> buscar(final Sesion sesion, final String texto) {
        sesion.exigir(Permiso.BUSCAR_PACIENTES);
        final String limpio = texto == null ? "" : texto.trim();
        if (limpio.length() < TEXTO_MINIMO) {
            throw new ValidacionException("Escribe al menos " + TEXTO_MINIMO + " caracteres para buscar.");
        }
        return pacientes.buscar(limpio, LIMITE_RESULTADOS).stream().map(DatosBasicos::de).toList();
    }
}
