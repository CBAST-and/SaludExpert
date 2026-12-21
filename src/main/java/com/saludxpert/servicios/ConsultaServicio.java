package com.saludxpert.servicios;

import com.saludxpert.datos.CitaRepositorio;
import com.saludxpert.datos.ConsultaRepositorio;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.Cita;
import com.saludxpert.dominio.Consulta;
import com.saludxpert.dominio.ConsultaDetalle;
import com.saludxpert.dominio.EstadoCita;
import com.saludxpert.dominio.NuevaConsulta;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Permiso;
import com.saludxpert.seguridad.Sesion;
import java.util.List;
import java.util.Optional;

/**
 * Consultation notes: the doctor writes what happened in an appointment while
 * attending it, and the patient reads the notes of their own consultations.
 * Every write is audited.
 */
public final class ConsultaServicio {

    private static final String ENTIDAD = "consultas";

    private final CitaRepositorio citas;
    private final ConsultaRepositorio consultas;
    private final AuditoriaServicio auditoria;

    /**
     * @param citas     appointment storage (ownership and state)
     * @param consultas consultation notes
     * @param auditoria audit trail
     */
    public ConsultaServicio(final CitaRepositorio citas, final ConsultaRepositorio consultas,
            final AuditoriaServicio auditoria) {
        this.citas = citas;
        this.consultas = consultas;
        this.auditoria = auditoria;
    }

    /**
     * Records (or corrects) the consultation of an appointment the doctor is
     * attending right now.
     *
     * @param sesion doctor session
     * @param citaId in-progress appointment of that doctor
     * @param datos  validated notes
     * @return the stored consultation
     * @throws AccesoDenegadoException if the appointment is not theirs
     * @throws ValidacionException if the appointment is not in progress
     */
    public Consulta registrar(final Sesion sesion, final long citaId, final NuevaConsulta datos) {
        sesion.exigir(Permiso.REGISTRAR_CONSULTA);
        final Cita cita = citas.buscarPorId(citaId)
                .filter(c -> c.doctorId() == sesion.perfilIdObligatorio())
                .orElseThrow(AccesoDenegadoException::new);
        if (cita.estado() != EstadoCita.EN_CURSO) {
            throw new ValidacionException("Solo se registra la consulta mientras atiendes la cita.");
        }
        final Consulta consulta = consultas.guardar(citaId, datos);
        auditoria.registrar(sesion.usuarioId(), AccionAuditoria.REGISTRAR_CONSULTA, ENTIDAD, consulta.id(),
                "cita " + citaId);
        return consulta;
    }

    /**
     * The consultation of one appointment, for its doctor or its patient.
     *
     * @param sesion caller session
     * @param citaId appointment id
     * @return the consultation, or empty if none was recorded
     * @throws AccesoDenegadoException if the session is neither the doctor nor the patient of it
     */
    public Optional<Consulta> deCita(final Sesion sesion, final long citaId) {
        final Cita cita = citas.buscarPorId(citaId)
                .orElseThrow(() -> new ValidacionException("La cita no existe."));
        switch (sesion.rol()) {
            case DOCTOR -> {
                sesion.exigir(Permiso.REGISTRAR_CONSULTA);
                if (cita.doctorId() != sesion.perfilIdObligatorio()) {
                    throw new AccesoDenegadoException();
                }
            }
            case PACIENTE -> {
                sesion.exigir(Permiso.VER_CONSULTAS_PROPIAS);
                if (cita.pacienteId() != sesion.perfilIdObligatorio()) {
                    throw new AccesoDenegadoException();
                }
            }
            default -> throw new AccesoDenegadoException();
        }
        return consultas.buscarPorCita(citaId);
    }

    /**
     * The patient's own consultations, newest first.
     *
     * @param sesion patient session
     * @return the consultations with doctor data
     */
    public List<ConsultaDetalle> misConsultas(final Sesion sesion) {
        sesion.exigir(Permiso.VER_CONSULTAS_PROPIAS);
        return consultas.listarPorPaciente(sesion.perfilIdObligatorio());
    }
}
