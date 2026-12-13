package com.saludxpert.servicios;

import com.saludxpert.datos.PacienteRepositorio;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.Permiso;
import com.saludxpert.seguridad.Sesion;
import java.util.List;

/**
 * Búsqueda de pacientes para recepción. Solo devuelve datos básicos ({@link DatosBasicos}), nunca información
 * clínica, y exige un texto mínimo y limita los resultados para que no se pueda volcar la lista completa.
 */
public final class PacienteServicio {

    static final int TEXTO_MINIMO = 2;
    static final int LIMITE_RESULTADOS = 50;

    private final PacienteRepositorio pacientes;

    public PacienteServicio(final PacienteRepositorio pacientes) {
        this.pacientes = pacientes;
    }

    /**
     * Busca por nombre completo o, si el texto son solo números, por cédula (completa o parcial). Devuelve como
     * máximo {@value #LIMITE_RESULTADOS} resultados.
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
