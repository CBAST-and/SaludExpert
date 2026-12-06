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
 * Configuración del centro: reglas de agendamiento, horario semanal, días cerrados y horario propio de
 * cada doctor. Todo se guarda en la base de datos y lo edita el administrador; así cada centro médico
 * adapta el sistema a su realidad sin tocar el código. Cualquier persona con sesión puede consultarlo.
 */
public final class HorarioServicio {

    private final CentroRepositorio centro;
    private final HorarioDoctorRepositorio horarioDoctor;
    private final DoctorRepositorio doctores;
    private final CitaRepositorio citas;
    private final AuditoriaServicio auditoria;
    private final Clock reloj;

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

    // ------------------------------------------------------------------ consulta (cualquier sesión)

    public ConfiguracionCentro configuracion(final Sesion sesion) {
        Objects.requireNonNull(sesion, "sesion").exigirContrasenaDefinitiva();
        return centro.obtenerConfiguracion();
    }

    public List<TramoHorario> horarioCentro(final Sesion sesion) {
        Objects.requireNonNull(sesion, "sesion").exigirContrasenaDefinitiva();
        return centro.listarHorario();
    }

    /** Horario propio del doctor; vacío si atiende en el horario del centro. */
    public List<TramoHorario> horarioDoctor(final Sesion sesion, final long doctorId) {
        Objects.requireNonNull(sesion, "sesion").exigirContrasenaDefinitiva();
        return horarioDoctor.listar(doctorId);
    }

    public List<DiaCerrado> diasCerrados(final Sesion sesion, final LocalDate desde, final LocalDate hasta) {
        Objects.requireNonNull(sesion, "sesion").exigirContrasenaDefinitiva();
        return centro.listarDiasCerrados(desde, hasta);
    }

    // ------------------------------------------------------------------ edición (administrador)

    /**
     * Cambia las reglas de agendamiento. La duración de la franja no se puede cambiar mientras haya
     * citas pendientes o en curso, porque las citas no guardan su duración y se podrían solapar.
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

    /** Reemplaza el horario semanal del centro. Debe tener al menos un tramo y no solapar tramos del mismo día. */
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
     * Fija el horario propio de un doctor. Cada tramo debe estar dentro del horario del centro ese día.
     * Una lista vacía quita el horario propio: el doctor vuelve a atender en el horario del centro.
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
     * Cierra un día (feriado, mantenimiento...).
     *
     * @return cuántas citas activas ya había ese día: recepción debe avisar a esos pacientes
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

    public void reabrirDia(final Sesion admin, final LocalDate fecha) {
        admin.exigir(Permiso.GESTIONAR_HORARIOS);
        if (!centro.quitarDiaCerrado(fecha)) {
            throw new ValidacionException("Ese día no estaba cerrado.");
        }
        auditoria.registrar(admin.usuarioId(), AccionAuditoria.CAMBIO_DIAS_CERRADOS, "dias_cerrados", null,
                "reabierto " + fecha);
    }

    // ------------------------------------------------------------------------------ utilidades

    private LocalDate hoy(final ConfiguracionCentro configuracion) {
        return LocalDateTime.ofInstant(reloj.instant(), configuracion.zonaHoraria()).toLocalDate();
    }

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

    private static List<TramoHorario> ordenados(final List<TramoHorario> tramos) {
        final List<TramoHorario> copia = new ArrayList<>(tramos);
        copia.sort(Comparator.comparing(TramoHorario::dia).thenComparing(TramoHorario::desde));
        return copia;
    }
}
