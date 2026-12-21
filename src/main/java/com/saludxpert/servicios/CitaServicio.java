package com.saludxpert.servicios;

import com.saludxpert.datos.CentroRepositorio;
import com.saludxpert.datos.CitaRepositorio;
import com.saludxpert.datos.DoctorRepositorio;
import com.saludxpert.datos.HorarioDoctorRepositorio;
import com.saludxpert.datos.PacienteRepositorio;
import com.saludxpert.db.ClaveDuplicadaException;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.Cita;
import com.saludxpert.dominio.CitaDetalle;
import com.saludxpert.dominio.ConfiguracionCentro;
import com.saludxpert.dominio.DiaCerrado;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.Disponibilidad;
import com.saludxpert.dominio.EstadoCita;
import com.saludxpert.dominio.NuevaCita;
import com.saludxpert.dominio.TramoHorario;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Permiso;
import com.saludxpert.seguridad.Sesion;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Booking and tracking of appointments. Replaces v1's CitasDAO and the loose
 * appointment logic inside its screens.
 *
 * <p>Schedule rules (slots, closed days, lead time, each doctor's schedule) come
 * from the center configuration stored in the database, not from code. "Today"
 * and "now" are computed in the center's time zone.
 *
 * <p>States: pending goes to in progress (by the doctor, on the appointment day)
 * or to cancelled; in progress goes to finished. Every change is conditional so
 * two people acting at the same time do not overwrite each other.
 */
public final class CitaServicio {

    private static final String ENTIDAD = "citas";

    private final CentroRepositorio centro;
    private final HorarioDoctorRepositorio horarioDoctor;
    private final DoctorRepositorio doctores;
    private final PacienteRepositorio pacientes;
    private final CitaRepositorio citas;
    private final AuditoriaServicio auditoria;
    private final Clock reloj;

    /**
     * @param centro        center configuration and schedule
     * @param horarioDoctor per-doctor schedules
     * @param doctores      doctor profiles
     * @param pacientes     patient profiles
     * @param citas         appointment storage
     * @param auditoria     audit trail
     * @param reloj         clock (converted to the center's time zone where needed)
     */
    public CitaServicio(final CentroRepositorio centro, final HorarioDoctorRepositorio horarioDoctor,
            final DoctorRepositorio doctores, final PacienteRepositorio pacientes, final CitaRepositorio citas,
            final AuditoriaServicio auditoria, final Clock reloj) {
        this.centro = centro;
        this.horarioDoctor = horarioDoctor;
        this.doctores = doctores;
        this.pacientes = pacientes;
        this.citas = citas;
        this.auditoria = auditoria;
        this.reloj = reloj;
    }

    // ----------------------------------------------------------------------------- availability

    /**
     * Hours that can be booked with that doctor on that day. Used by patients
     * and reception when booking.
     *
     * @param sesion   caller session (must be able to book, for themselves or others)
     * @param doctorId doctor whose availability is requested
     * @param fecha    day
     * @return bookable slot start times
     * @throws AccesoDenegadoException if the session can neither book for itself nor for patients
     * @throws ValidacionException     if the doctor does not exist or is inactive
     */
    public List<LocalTime> franjasDisponibles(final Sesion sesion, final long doctorId, final LocalDate fecha) {
        if (!sesion.puede(Permiso.AGENDAR_CITA_PROPIA) && !sesion.puede(Permiso.AGENDAR_PARA_PACIENTES)) {
            throw new AccesoDenegadoException();
        }
        exigirDoctor(doctorId);
        final ConfiguracionCentro cfg = centro.obtenerConfiguracion();
        return Disponibilidad.franjasLibres(entrada(cfg, doctorId, fecha, ahora(cfg)));
    }

    // ------------------------------------------------------------------------------------ book

    /**
     * A patient books an appointment for themselves. The center's pending limit
     * applies.
     *
     * @param sesion   patient session
     * @param doctorId doctor to book
     * @param fecha    day
     * @param hora     slot start
     * @param motivo   reason for the visit
     * @return the booked appointment
     * @throws ValidacionException if the pending limit is reached or the slot is not bookable
     */
    public Cita agendarComoPaciente(final Sesion sesion, final long doctorId, final LocalDate fecha,
            final LocalTime hora, final String motivo) {
        sesion.exigir(Permiso.AGENDAR_CITA_PROPIA);
        final long pacienteId = sesion.perfilIdObligatorio();
        final ConfiguracionCentro cfg = centro.obtenerConfiguracion();
        final long pendientes = citas.contarPendientesDePaciente(pacienteId, ahora(cfg).toLocalDate());
        if (pendientes >= cfg.maxCitasPendientes()) {
            throw new ValidacionException("Ya tienes " + pendientes + " citas pendientes (el máximo es "
                    + cfg.maxCitasPendientes() + "). Cancela una o espera a que se atienda antes de agendar otra.");
        }
        return reservar(sesion, pacienteId, doctorId, fecha, hora, motivo, cfg);
    }

    /**
     * Reception books an appointment for a patient. Reception has no pending
     * limit.
     *
     * @param sesion     reception session
     * @param pacienteId patient the appointment is for
     * @param doctorId   doctor to book
     * @param fecha      day
     * @param hora       slot start
     * @param motivo     reason for the visit
     * @return the booked appointment
     * @throws ValidacionException if the patient does not exist or the slot is not bookable
     */
    public Cita agendarParaPaciente(final Sesion sesion, final long pacienteId, final long doctorId,
            final LocalDate fecha, final LocalTime hora, final String motivo) {
        sesion.exigir(Permiso.AGENDAR_PARA_PACIENTES);
        if (pacientes.buscarPorId(pacienteId).isEmpty()) {
            throw new ValidacionException("El paciente no existe.");
        }
        return reservar(sesion, pacienteId, doctorId, fecha, hora, motivo, centro.obtenerConfiguracion());
    }

    /** Shared booking path: validates the slot and audits the result. */
    private Cita reservar(final Sesion sesion, final long pacienteId, final long doctorId, final LocalDate fecha,
            final LocalTime hora, final String motivo, final ConfiguracionCentro cfg) {
        exigirDoctor(doctorId);
        final NuevaCita nueva = new NuevaCita(pacienteId, doctorId, fecha, hora, motivo);
        validarFranja(cfg, doctorId, fecha, hora);
        if (citas.franjaOcupadaPorPaciente(pacienteId, fecha, hora, 0)) {
            throw new ValidacionException("El paciente ya tiene otra cita a esa hora.");
        }
        final Cita cita;
        try {
            cita = citas.insertar(nueva);
        } catch (ClaveDuplicadaException e) {
            throw new ValidacionException("Esa franja acaba de ser reservada. Elige otra.");
        }
        auditoria.registrar(sesion.usuarioId(), AccionAuditoria.AGENDAR_CITA, ENTIDAD, cita.id(),
                "paciente " + pacienteId + ", doctor " + doctorId);
        return cita;
    }

    // ------------------------------------------------------------------------------- query

    /**
     * The session owner's own appointments; never other patients'.
     *
     * @param sesion patient session
     * @return the appointments, newest first
     */
    public List<CitaDetalle> misCitas(final Sesion sesion) {
        sesion.exigir(Permiso.VER_CITAS_PROPIAS);
        return citas.listarPorPaciente(sesion.perfilIdObligatorio());
    }

    /**
     * The session doctor's agenda on one day.
     *
     * @param sesion doctor session
     * @param fecha  day
     * @return the appointments, by hour
     */
    public List<CitaDetalle> agendaDelDoctor(final Sesion sesion, final LocalDate fecha) {
        sesion.exigir(Permiso.VER_AGENDA_PROPIA);
        return citas.listarPorDoctorYFecha(sesion.perfilIdObligatorio(), fecha);
    }

    /**
     * Every appointment of a day (reception view).
     *
     * @param sesion reception session
     * @param fecha  day
     * @return the appointments, by hour and doctor
     */
    public List<CitaDetalle> citasDelDia(final Sesion sesion, final LocalDate fecha) {
        sesion.exigir(Permiso.VER_TODAS_LAS_CITAS);
        return citas.listarPorFecha(fecha);
    }

    // ------------------------------------------------------------------------------- cancel

    /**
     * Cancels a pending appointment. A patient can only cancel their own and
     * only up to a number of hours before it; a doctor, their own; reception,
     * any. Doctors and reception may do it at any time but must give a reason.
     *
     * @param sesion caller session
     * @param citaId appointment to cancel
     * @param motivo cancellation reason
     * @throws ValidacionException if the appointment cannot be cancelled (state,
     *         deadline) or a required reason is missing
     * @throws AccesoDenegadoException if the session does not own the appointment
     *         and has no role that allows touching it
     */
    public void cancelar(final Sesion sesion, final long citaId, final String motivo) {
        final boolean esPersonal = sesion.puede(Permiso.CANCELAR_CUALQUIER_CITA);
        final boolean esDoctor = !esPersonal && sesion.puede(Permiso.CANCELAR_CITA_COMO_DOCTOR);
        if (!esPersonal && !esDoctor) {
            sesion.exigir(Permiso.CANCELAR_CITA_PROPIA);
        }
        final ConfiguracionCentro cfg = centro.obtenerConfiguracion();
        final Cita cita = esDoctor ? citaDelDoctor(sesion, citaId) : citaAccesible(sesion, citaId, esPersonal);
        exigirTransicion(cita, EstadoCita.CANCELADA, "cancelar");
        final String motivoFinal;
        if (esPersonal || esDoctor) {
            if (motivo == null || motivo.isBlank()) {
                throw new ValidacionException("Indica el motivo de la cancelación.");
            }
            motivoFinal = motivo;
        } else {
            exigirPlazo(cfg, cita, "cancelar");
            motivoFinal = motivo == null || motivo.isBlank() ? "Cancelada por el paciente." : motivo;
        }
        if (!citas.cambiarEstado(cita.id(), EstadoCita.PENDIENTE, EstadoCita.CANCELADA, motivoFinal)) {
            throw new ValidacionException("La cita cambió de estado mientras tanto. Actualiza la lista.");
        }
        auditoria.registrar(sesion.usuarioId(), AccionAuditoria.CANCELAR_CITA, ENTIDAD, cita.id(),
                esPersonal ? "por el personal" : esDoctor ? "por el doctor" : "por el paciente");
    }

    // ------------------------------------------------------------------------------ reschedule

    /**
     * Moves a pending appointment to another date and time, with the same
     * availability rules as booking. A patient can only move their own and only
     * up to a number of hours before the original appointment.
     *
     * @param sesion     caller session
     * @param citaId     appointment to move
     * @param nuevaFecha new date
     * @param nuevaHora  new slot start
     * @return the updated appointment
     * @throws ValidacionException if it is not pending, the deadline passed, or
     *         the new slot is not bookable
     * @throws AccesoDenegadoException if the session does not own the appointment
     *         and has no role that allows touching it
     */
    public Cita reprogramar(final Sesion sesion, final long citaId, final LocalDate nuevaFecha,
            final LocalTime nuevaHora) {
        final boolean esPersonal = sesion.puede(Permiso.REPROGRAMAR_CUALQUIER_CITA);
        if (!esPersonal) {
            sesion.exigir(Permiso.REPROGRAMAR_CITA_PROPIA);
        }
        final ConfiguracionCentro cfg = centro.obtenerConfiguracion();
        final Cita cita = citaAccesible(sesion, citaId, esPersonal);
        if (cita.estado() != EstadoCita.PENDIENTE) {
            throw new ValidacionException("Solo se pueden mover citas pendientes.");
        }
        if (!esPersonal) {
            exigirPlazo(cfg, cita, "mover");
        }
        if (cita.fecha().equals(nuevaFecha) && cita.hora().equals(nuevaHora)) {
            throw new ValidacionException("La cita ya está en esa fecha y hora.");
        }
        exigirDoctor(cita.doctorId());
        validarFranja(cfg, cita.doctorId(), nuevaFecha, nuevaHora);
        if (citas.franjaOcupadaPorPaciente(cita.pacienteId(), nuevaFecha, nuevaHora, cita.id())) {
            throw new ValidacionException("El paciente ya tiene otra cita a esa hora.");
        }
        final boolean movida;
        try {
            movida = citas.reprogramar(cita.id(), nuevaFecha, nuevaHora);
        } catch (ClaveDuplicadaException e) {
            throw new ValidacionException("Esa franja acaba de ser reservada. Elige otra.");
        }
        if (!movida) {
            throw new ValidacionException("La cita cambió de estado mientras tanto. Actualiza la lista.");
        }
        auditoria.registrar(sesion.usuarioId(), AccionAuditoria.REPROGRAMAR_CITA, ENTIDAD, cita.id(),
                esPersonal ? "por el personal" : "por el paciente");
        return citas.buscarPorId(cita.id()).orElseThrow(() -> new IllegalStateException("La cita no se encuentra."));
    }

    // --------------------------------------------------------------------------- care (doctor)

    /**
     * The doctor starts attending one of their appointments, on the
     * appointment day.
     *
     * @param sesion doctor session
     * @param citaId appointment to start
     * @throws ValidacionException if it is not pending or is not today
     * @throws AccesoDenegadoException if the appointment belongs to another doctor
     */
    public void iniciarAtencion(final Sesion sesion, final long citaId) {
        sesion.exigir(Permiso.ATENDER_CITAS);
        final ConfiguracionCentro cfg = centro.obtenerConfiguracion();
        final Cita cita = citaDelDoctor(sesion, citaId);
        exigirTransicion(cita, EstadoCita.EN_CURSO, "iniciar");
        if (!cita.fecha().equals(ahora(cfg).toLocalDate())) {
            throw new ValidacionException("Solo se puede iniciar la atención el día de la cita.");
        }
        if (!citas.cambiarEstado(cita.id(), EstadoCita.PENDIENTE, EstadoCita.EN_CURSO, null)) {
            throw new ValidacionException("La cita cambió de estado mientras tanto. Actualiza la lista.");
        }
    }

    /**
     * The doctor finishes attending one of their in-progress appointments.
     *
     * @param sesion doctor session
     * @param citaId appointment to finish
     * @throws ValidacionException if it is not in progress
     * @throws AccesoDenegadoException if the appointment belongs to another doctor
     */
    public void finalizarAtencion(final Sesion sesion, final long citaId) {
        sesion.exigir(Permiso.ATENDER_CITAS);
        final Cita cita = citaDelDoctor(sesion, citaId);
        exigirTransicion(cita, EstadoCita.FINALIZADA, "finalizar");
        if (!citas.cambiarEstado(cita.id(), EstadoCita.EN_CURSO, EstadoCita.FINALIZADA, null)) {
            throw new ValidacionException("La cita cambió de estado mientras tanto. Actualiza la lista.");
        }
    }

    // ------------------------------------------------------------------------------- helpers

    /** The doctor must exist and be active: no appointments are booked with a deactivated doctor. */
    private void exigirDoctor(final long doctorId) {
        final Doctor doctor = doctores.buscarPorId(doctorId)
                .orElseThrow(() -> new ValidacionException("El doctor no existe."));
        if (!doctor.activo()) {
            throw new ValidacionException("El doctor no está disponible.");
        }
    }

    /** Checks the requested slot against the schedule rules and throws with the user-facing reason. */
    private void validarFranja(final ConfiguracionCentro cfg, final long doctorId, final LocalDate fecha,
            final LocalTime hora) {
        final Disponibilidad.Entrada entrada = entrada(cfg, doctorId, fecha, ahora(cfg));
        Disponibilidad.motivoDeRechazo(entrada, hora).ifPresent(motivo -> {
            throw new ValidacionException(motivo);
        });
    }

    /** Collects everything {@link Disponibilidad} needs for one doctor and day. */
    private Disponibilidad.Entrada entrada(final ConfiguracionCentro cfg, final long doctorId, final LocalDate fecha,
            final LocalDateTime ahora) {
        final List<TramoHorario> delCentro = centro.listarHorario();
        final boolean propio = horarioDoctor.tieneHorarioPropio(doctorId);
        final List<TramoHorario> delDoctor = propio ? horarioDoctor.listar(doctorId) : List.of();
        final String cierre = centro.buscarDiaCerrado(fecha).map(DiaCerrado::motivo).orElse(null);
        final Set<LocalTime> ocupadas = Set.copyOf(citas.horasOcupadas(doctorId, fecha));
        return new Disponibilidad.Entrada(fecha, cfg, delCentro, propio, delDoctor, cierre, ocupadas, ahora);
    }

    /** Current date and time in the center's time zone. */
    private LocalDateTime ahora(final ConfiguracionCentro cfg) {
        return LocalDateTime.ofInstant(reloj.instant(), cfg.zonaHoraria());
    }

    /**
     * Loads the appointment if the session may touch it. A patient asking for
     * someone else's or a nonexistent appointment gets the same error, so which
     * appointments exist is not revealed.
     */
    private Cita citaAccesible(final Sesion sesion, final long citaId, final boolean esPersonal) {
        final var encontrada = citas.buscarPorId(citaId);
        if (esPersonal) {
            return encontrada.orElseThrow(() -> new ValidacionException("La cita no existe."));
        }
        return encontrada.filter(c -> c.pacienteId() == sesion.perfilIdObligatorio())
                .orElseThrow(AccesoDenegadoException::new);
    }

    /** Loads the appointment only if it belongs to the session doctor. */
    private Cita citaDelDoctor(final Sesion sesion, final long citaId) {
        return citas.buscarPorId(citaId).filter(c -> c.doctorId() == sesion.perfilIdObligatorio())
                .orElseThrow(AccesoDenegadoException::new);
    }

    /** Rejects a state change the domain does not allow, with a user-facing message. */
    private static void exigirTransicion(final Cita cita, final EstadoCita destino, final String verbo) {
        if (!cita.estado().puedePasarA(destino)) {
            throw new ValidacionException("No se puede " + verbo + " una cita que ya está "
                    + cita.estado().etiqueta().toLowerCase(Locale.ROOT) + ".");
        }
    }

    /** A patient can only cancel or move their appointment with some lead time, not after the deadline. */
    private void exigirPlazo(final ConfiguracionCentro cfg, final Cita cita, final String verbo) {
        final Duration faltan = Duration.between(ahora(cfg), LocalDateTime.of(cita.fecha(), cita.hora()));
        if (faltan.isNegative()) {
            throw new ValidacionException("La cita ya pasó.");
        }
        if (faltan.compareTo(Duration.ofHours(cfg.horasLimiteCancelacion())) < 0) {
            throw new ValidacionException("Solo puedes " + verbo + " la cita hasta " + cfg.horasLimiteCancelacion()
                    + (cfg.horasLimiteCancelacion() == 1 ? " hora" : " horas")
                    + " antes. Comunícate con el centro.");
        }
    }
}
