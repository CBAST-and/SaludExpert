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
 * Agendamiento y seguimiento de citas. Reemplaza a CitasDAO y a la lógica suelta de las pantallas de la v1.
 *
 * <p>Las reglas de horario (franjas, días cerrados, antelación, horario de cada doctor) salen de la
 * configuración del centro guardada en la base de datos, no del código. "Hoy" y "ahora" se calculan en la
 * zona horaria del centro.
 *
 * <p>Estados: pendiente pasa a en curso (el doctor, el día de la cita) o a cancelada; en curso pasa a
 * finalizada. Cada cambio se hace de forma condicional, para que dos personas actuando a la vez no se pisen.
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

    // ----------------------------------------------------------------------------- disponibilidad

    /** Horas que se pueden reservar con ese doctor ese día. Lo usan pacientes y recepción al agendar. */
    public List<LocalTime> franjasDisponibles(final Sesion sesion, final long doctorId, final LocalDate fecha) {
        if (!sesion.puede(Permiso.AGENDAR_CITA_PROPIA) && !sesion.puede(Permiso.AGENDAR_PARA_PACIENTES)) {
            throw new AccesoDenegadoException();
        }
        exigirDoctor(doctorId);
        final ConfiguracionCentro cfg = centro.obtenerConfiguracion();
        return Disponibilidad.franjasLibres(entrada(cfg, doctorId, fecha, ahora(cfg)));
    }

    // ------------------------------------------------------------------------------------ agendar

    /** Un paciente agenda una cita para sí mismo. */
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

    /** Recepción agenda una cita para un paciente. Recepción no tiene límite de citas pendientes. */
    public Cita agendarParaPaciente(final Sesion sesion, final long pacienteId, final long doctorId,
            final LocalDate fecha, final LocalTime hora, final String motivo) {
        sesion.exigir(Permiso.AGENDAR_PARA_PACIENTES);
        if (pacientes.buscarPorId(pacienteId).isEmpty()) {
            throw new ValidacionException("El paciente no existe.");
        }
        return reservar(sesion, pacienteId, doctorId, fecha, hora, motivo, centro.obtenerConfiguracion());
    }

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

    // ------------------------------------------------------------------------------- consultar

    /** Las citas del paciente que tiene la sesión; nunca las de otros. */
    public List<CitaDetalle> misCitas(final Sesion sesion) {
        sesion.exigir(Permiso.VER_CITAS_PROPIAS);
        return citas.listarPorPaciente(sesion.perfilIdObligatorio());
    }

    /** La agenda del doctor que tiene la sesión un día concreto. */
    public List<CitaDetalle> agendaDelDoctor(final Sesion sesion, final LocalDate fecha) {
        sesion.exigir(Permiso.VER_AGENDA_PROPIA);
        return citas.listarPorDoctorYFecha(sesion.perfilIdObligatorio(), fecha);
    }

    /** Todas las citas de un día (recepción). */
    public List<CitaDetalle> citasDelDia(final Sesion sesion, final LocalDate fecha) {
        sesion.exigir(Permiso.VER_TODAS_LAS_CITAS);
        return citas.listarPorFecha(fecha);
    }

    // ------------------------------------------------------------------------------- cancelar

    /**
     * Cancela una cita pendiente. Un paciente solo puede cancelar las suyas y hasta cierto número de horas
     * antes; un doctor, las suyas; recepción, cualquiera. Doctores y recepción pueden hacerlo en cualquier
     * momento, pero deben indicar el motivo.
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

    // ------------------------------------------------------------------------------ reprogramar

    /**
     * Mueve una cita pendiente a otra fecha y hora, con las mismas reglas de disponibilidad que al agendar.
     * Un paciente solo puede mover las suyas y hasta cierto número de horas antes de la cita original.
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

    // ---------------------------------------------------------------------------- atención (doctor)

    /** El doctor empieza a atender una cita suya, el día de la cita. */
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

    /** El doctor termina de atender una cita suya que estaba en curso. */
    public void finalizarAtencion(final Sesion sesion, final long citaId) {
        sesion.exigir(Permiso.ATENDER_CITAS);
        final Cita cita = citaDelDoctor(sesion, citaId);
        exigirTransicion(cita, EstadoCita.FINALIZADA, "finalizar");
        if (!citas.cambiarEstado(cita.id(), EstadoCita.EN_CURSO, EstadoCita.FINALIZADA, null)) {
            throw new ValidacionException("La cita cambió de estado mientras tanto. Actualiza la lista.");
        }
    }

    // ------------------------------------------------------------------------------- utilidades

    /** El doctor debe existir y tener la cuenta activa: a un doctor desactivado no se le agendan citas. */
    private void exigirDoctor(final long doctorId) {
        final Doctor doctor = doctores.buscarPorId(doctorId)
                .orElseThrow(() -> new ValidacionException("El doctor no existe."));
        if (!doctor.activo()) {
            throw new ValidacionException("El doctor no está disponible.");
        }
    }

    private void validarFranja(final ConfiguracionCentro cfg, final long doctorId, final LocalDate fecha,
            final LocalTime hora) {
        final Disponibilidad.Entrada entrada = entrada(cfg, doctorId, fecha, ahora(cfg));
        Disponibilidad.motivoDeRechazo(entrada, hora).ifPresent(motivo -> {
            throw new ValidacionException(motivo);
        });
    }

    private Disponibilidad.Entrada entrada(final ConfiguracionCentro cfg, final long doctorId, final LocalDate fecha,
            final LocalDateTime ahora) {
        final List<TramoHorario> delCentro = centro.listarHorario();
        final boolean propio = horarioDoctor.tieneHorarioPropio(doctorId);
        final List<TramoHorario> delDoctor = propio ? horarioDoctor.listar(doctorId) : List.of();
        final String cierre = centro.buscarDiaCerrado(fecha).map(DiaCerrado::motivo).orElse(null);
        final Set<LocalTime> ocupadas = Set.copyOf(citas.horasOcupadas(doctorId, fecha));
        return new Disponibilidad.Entrada(fecha, cfg, delCentro, propio, delDoctor, cierre, ocupadas, ahora);
    }

    private LocalDateTime ahora(final ConfiguracionCentro cfg) {
        return LocalDateTime.ofInstant(reloj.instant(), cfg.zonaHoraria());
    }

    /**
     * Carga la cita si la sesión puede tocarla. Un paciente que pide una cita ajena o inexistente recibe el
     * mismo error, para no revelar qué citas existen.
     */
    private Cita citaAccesible(final Sesion sesion, final long citaId, final boolean esPersonal) {
        final var encontrada = citas.buscarPorId(citaId);
        if (esPersonal) {
            return encontrada.orElseThrow(() -> new ValidacionException("La cita no existe."));
        }
        return encontrada.filter(c -> c.pacienteId() == sesion.perfilIdObligatorio())
                .orElseThrow(AccesoDenegadoException::new);
    }

    private Cita citaDelDoctor(final Sesion sesion, final long citaId) {
        return citas.buscarPorId(citaId).filter(c -> c.doctorId() == sesion.perfilIdObligatorio())
                .orElseThrow(AccesoDenegadoException::new);
    }

    private static void exigirTransicion(final Cita cita, final EstadoCita destino, final String verbo) {
        if (!cita.estado().puedePasarA(destino)) {
            throw new ValidacionException("No se puede " + verbo + " una cita que ya está "
                    + cita.estado().etiqueta().toLowerCase(Locale.ROOT) + ".");
        }
    }

    /** Un paciente solo puede cancelar o mover su cita con cierta antelación; pasada la hora, ya no. */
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
