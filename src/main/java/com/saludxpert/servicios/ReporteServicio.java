package com.saludxpert.servicios;

import com.saludxpert.datos.CitaRepositorio;
import com.saludxpert.dominio.CitasPorDia;
import com.saludxpert.dominio.CitasPorDoctor;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.Permiso;
import com.saludxpert.seguridad.Sesion;
import java.time.LocalDate;
import java.util.List;

/**
 * Aggregate reports of the center's appointments for the administrator. They
 * contain counts only, never patient data.
 */
public final class ReporteServicio {

    private final CitaRepositorio citas;

    /**
     * @param citas appointment storage (aggregate queries)
     */
    public ReporteServicio(final CitaRepositorio citas) {
        this.citas = citas;
    }

    /**
     * Appointments per doctor in a period.
     *
     * @param sesion administrator session
     * @param desde  first day (inclusive)
     * @param hasta  last day (inclusive)
     * @return one row per doctor with appointments
     */
    public List<CitasPorDoctor> porDoctor(final Sesion sesion, final LocalDate desde, final LocalDate hasta) {
        validar(sesion, desde, hasta);
        return citas.contarPorDoctor(desde, hasta);
    }

    /**
     * Appointments per day in a period.
     *
     * @param sesion administrator session
     * @param desde  first day (inclusive)
     * @param hasta  last day (inclusive)
     * @return one row per day with appointments
     */
    public List<CitasPorDia> porDia(final Sesion sesion, final LocalDate desde, final LocalDate hasta) {
        validar(sesion, desde, hasta);
        return citas.contarPorDia(desde, hasta);
    }

    private static void validar(final Sesion sesion, final LocalDate desde, final LocalDate hasta) {
        sesion.exigir(Permiso.VER_REPORTES);
        if (desde == null || hasta == null) {
            throw new ValidacionException("Indica las dos fechas del reporte.");
        }
        if (desde.isAfter(hasta)) {
            throw new ValidacionException("La fecha inicial no puede ser posterior a la final.");
        }
    }
}
