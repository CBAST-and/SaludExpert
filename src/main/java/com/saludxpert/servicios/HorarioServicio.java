package com.saludxpert.servicios;

import com.saludxpert.datos.CentroRepositorio;
import com.saludxpert.datos.CitaRepositorio;
import com.saludxpert.datos.DoctorRepositorio;
import com.saludxpert.datos.HorarioDoctorRepositorio;
import com.saludxpert.db.ClaveDuplicadaException;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.CitaDetalle;
import com.saludxpert.dominio.ConfiguracionCentro;
import com.saludxpert.dominio.DiaCerrado;
import com.saludxpert.dominio.Disponibilidad;
import com.saludxpert.dominio.EstadoCita;
import com.saludxpert.dominio.TramoHorario;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.Permiso;
import com.saludxpert.seguridad.Sesion;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Center configuration: scheduling rules, weekly schedule, closed days and each
 * doctor's own schedule. Everything is stored in the database and edited by the
 * administrator, so every medical center adapts the system to its reality
 * without touching code. Anyone with a session can read it.
 */
public final class HorarioServicio {

    private final CentroRepositorio centro;
    private final HorarioDoctorRepositorio horarioDoctor;
    private final DoctorRepositorio doctores;
    private final CitaRepositorio citas;
    private final AuditoriaServicio auditoria;
    private final Clock reloj;

    /**
     * @param centro        center configuration, schedule and closed days
     * @param horarioDoctor per-doctor schedules
     * @param doctores      doctor profiles
     * @param citas         appointment storage
     * @param auditoria     audit trail
     * @param reloj         clock (converted to the center's time zone where needed)
     */
    public HorarioServicio(final CentroRepositorio centro, final HorarioDoctorRepositorio horarioDoctor,
            final DoctorRepositorio doctores, final CitaRepositorio citas, final AuditoriaServicio auditoria,
            final Clock reloj) {
        this.centro = centro;
        this.horarioDoctor = horarioDoctor;
        this.doctores = doctores;
        this.citas = citas;
        this.auditoria = auditoria;
        this.reloj = reloj;
    }

    // ------------------------------------------------------------------ read (any session)

    /**
     * @param sesion caller session
     * @return the current center configuration
     */
    public ConfiguracionCentro configuracion(final Sesion sesion) {
        Objects.requireNonNull(sesion, "sesion").exigirContrasenaDefinitiva();
        return centro.obtenerConfiguracion();
    }

    /**
     * @param sesion caller session
     * @return the center's weekly schedule
     */
    public List<TramoHorario> horarioCentro(final Sesion sesion) {
        Objects.requireNonNull(sesion, "sesion").exigirContrasenaDefinitiva();
        return centro.listarHorario();
    }

    /**
     * @param sesion   caller session
     * @param doctorId doctor id
     * @return the doctor's own schedule; empty if they work the center schedule
     */
    public List<TramoHorario> horarioDoctor(final Sesion sesion, final long doctorId) {
        Objects.requireNonNull(sesion, "sesion").exigirContrasenaDefinitiva();
        return horarioDoctor.listar(doctorId);
    }

    /**
     * @param sesion caller session
     * @param desde  first day (inclusive)
     * @param hasta  last day (inclusive)
     * @return closed days in that range
     */
    public List<DiaCerrado> diasCerrados(final Sesion sesion, final LocalDate desde, final LocalDate hasta) {
        Objects.requireNonNull(sesion, "sesion").exigirContrasenaDefinitiva();
        return centro.listarDiasCerrados(desde, hasta);
    }

    // ------------------------------------------------------------------ edit (administrator)

    /**
     * Changes the scheduling rules. The slot length cannot change while there
     * are pending or in-progress appointments, because appointments do not store
     * their duration and could overlap.
     *
     * @param admin administrator session
     * @param nueva validated new configuration
     * @throws ValidacionException if the slot length changes with active appointments
     */
    public void actualizarConfiguracion(final Sesion admin, final ConfiguracionCentro nueva) {
        admin.exigir(Permiso.GESTIONAR_HORARIOS);
        final ConfiguracionCentro actual = centro.obtenerConfiguracion();
        if (nueva.duracionFranjaMin() != actual.duracionFranjaMin()) {
            final long activas = citas.contarActivasDesde(hoy(actual));
            if (activas > 0) {
                throw new ValidacionException("No se puede cambiar la duración de la franja mientras haya citas "
                        + "pendientes o en curso (" + activas + "). Cancélalas o espera a que se atiendan.");
            }
        }
        centro.guardarConfiguracion(nueva);
        auditoria.registrar(admin.usuarioId(), AccionAuditoria.CAMBIO_CONFIGURACION_CENTRO, "centro", 1L, null);
    }

    /**
     * Replaces the center's weekly schedule. It must have at least one shift and
     * no overlapping shifts on the same day.
     *
     * @param admin  administrator session
     * @param tramos new shifts
     * @throws ValidacionException if the list is empty or has overlaps
     */
    public void establecerHorarioCentro(final Sesion admin, final List<TramoHorario> tramos) {
        admin.exigir(Permiso.GESTIONAR_HORARIOS);
        if (tramos == null || tramos.isEmpty()) {
            throw new ValidacionException("Define al menos un tramo de atención para el centro.");
        }
        validarSinSolapes(tramos, "del centro");
        centro.reemplazarHorario(ordenados(tramos));
        auditoria.registrar(admin.usuarioId(), AccionAuditoria.CAMBIO_HORARIO_CENTRO, "centro", 1L, null);
    }

    /**
     * Sets a doctor's own schedule. Each shift must lie inside the center
     * schedule for that day. An empty list removes the own schedule: the doctor
     * works the center schedule again.
     *
     * @param admin    administrator session
     * @param doctorId doctor id
     * @param tramos   new shifts (null is treated as empty)
     * @throws ValidacionException if the doctor does not exist, shifts overlap,
     *         or a shift falls outside the center schedule
     */
    public void establecerHorarioDoctor(final Sesion admin, final long doctorId, final List<TramoHorario> tramos) {
        admin.exigir(Permiso.GESTIONAR_HORARIOS);
        if (doctores.buscarPorId(doctorId).isEmpty()) {
            throw new ValidacionException("El doctor no existe.");
        }
        final List<TramoHorario> propios = tramos == null ? List.of() : tramos;
        validarSinSolapes(propios, "del doctor");
        final List<TramoHorario> delCentro = centro.listarHorario();
        for (final TramoHorario t : propios) {
            if (delCentro.stream().noneMatch(c -> c.contiene(t))) {
                throw new ValidacionException("El horario del doctor del " + Disponibilidad.nombre(t.dia())
                        + " debe estar dentro del horario del centro.");
            }
        }
        horarioDoctor.reemplazar(doctorId, ordenados(propios));
        auditoria.registrar(admin.usuarioId(), AccionAuditoria.CAMBIO_HORARIO_DOCTOR, "doctores", doctorId, null);
    }

    /**
     * Closes a day (holiday, maintenance...).
     *
     * @param admin  administrator session
     * @param fecha  day to close (not in the past)
     * @param motivo reason
     * @return how many active appointments already existed that day: reception
     *         must warn those patients
     * @throws ValidacionException if the date is in the past or already closed
     */
    public int cerrarDia(final Sesion admin, final LocalDate fecha, final String motivo) {
        admin.exigir(Permiso.GESTIONAR_HORARIOS);
        final DiaCerrado dia = new DiaCerrado(fecha, motivo);
        if (fecha.isBefore(hoy(centro.obtenerConfiguracion()))) {
            throw new ValidacionException("No se puede cerrar una fecha pasada.");
        }
        try {
            centro.agregarDiaCerrado(dia);
        } catch (ClaveDuplicadaException e) {
            throw new ValidacionException("Ese día ya está cerrado.");
        }
        auditoria.registrar(admin.usuarioId(), AccionAuditoria.CAMBIO_DIAS_CERRADOS, "dias_cerrados", null,
                "cerrado " + fecha);
        return (int) citas.listarPorFecha(fecha).stream().map(CitaDetalle::cita)
                .filter(c -> c.estado() != EstadoCita.CANCELADA).count();
    }

    /**
     * Reopens a previously closed day.
     *
     * @param admin administrator session
     * @param fecha day to reopen
     * @throws ValidacionException if that day was not closed
     */
    public void reabrirDia(final Sesion admin, final LocalDate fecha) {
        admin.exigir(Permiso.GESTIONAR_HORARIOS);
        if (!centro.quitarDiaCerrado(fecha)) {
            throw new ValidacionException("Ese día no estaba cerrado.");
        }
        auditoria.registrar(admin.usuarioId(), AccionAuditoria.CAMBIO_DIAS_CERRADOS, "dias_cerrados", null,
                "reabierto " + fecha);
    }

    // ------------------------------------------------------------------------------ helpers

    /** Today's date in the center's time zone. */
    private LocalDate hoy(final ConfiguracionCentro configuracion) {
        return LocalDateTime.ofInstant(reloj.instant(), configuracion.zonaHoraria()).toLocalDate();
    }

    /** Rejects overlapping shifts among the given list. */
    private static void validarSinSolapes(final List<TramoHorario> tramos, final String de) {
        for (int i = 0; i < tramos.size(); i++) {
            for (int j = i + 1; j < tramos.size(); j++) {
                if (tramos.get(i).solapaCon(tramos.get(j))) {
                    throw new ValidacionException("Hay tramos que se solapan en el horario " + de + " del "
                            + Disponibilidad.nombre(tramos.get(i).dia()) + ".");
                }
            }
        }
    }

    /** Sorts by weekday and start time (the order the repositories expect). */
    private static List<TramoHorario> ordenados(final List<TramoHorario> tramos) {
        final List<TramoHorario> copia = new ArrayList<>(tramos);
        copia.sort(Comparator.comparing(TramoHorario::dia).thenComparing(TramoHorario::desde));
        return copia;
    }
}
