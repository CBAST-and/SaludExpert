package com.saludxpert.servicios;

import com.saludxpert.datos.CitaRepositorio;
import com.saludxpert.datos.PacienteRepositorio;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Permiso;
import com.saludxpert.seguridad.Sesion;

/**
 * Access to a patient's record, with least privilege:
 * <ul>
 *   <li>the patient sees their own, complete;</li>
 *   <li>a doctor sees the complete record only if they have a non-cancelled
 *       appointment with that patient, and every read is recorded before the
 *       data is delivered;</li>
 *   <li>reception sees only the basic data;</li>
 *   <li>the administrator sees no patient data.</li>
 * </ul>
 */
public final class FichaPacienteServicio {

    private static final String ENTIDAD = "pacientes";

    private final PacienteRepositorio pacientes;
    private final CitaRepositorio citas;
    private final AuditoriaServicio auditoria;

    /**
     * @param pacientes patient profiles
     * @param citas     appointment storage (doctor-patient relationship)
     * @param auditoria audit trail
     */
    public FichaPacienteServicio(final PacienteRepositorio pacientes, final CitaRepositorio citas,
            final AuditoriaServicio auditoria) {
        this.pacientes = pacientes;
        this.citas = citas;
        this.auditoria = auditoria;
    }

    /**
     * Returns the record the session is allowed to see.
     *
     * @param sesion     caller session
     * @param pacienteId patient whose record is requested
     * @return the record, with clinical data only when allowed
     * @throws AccesoDenegadoException if the session cannot see that record (a
     *         doctor without an appointment gets the same error whether or not
     *         the patient exists)
     * @throws ValidacionException if the patient does not exist and the requester is allowed to know
     */
    public FichaPaciente ver(final Sesion sesion, final long pacienteId) {
        return switch (sesion.rol()) {
            case PACIENTE -> verPropia(sesion, pacienteId);
            case DOCTOR -> verComoDoctor(sesion, pacienteId);
            case RECEPCIONISTA -> verBasica(sesion, pacienteId);
            case ADMIN -> throw new AccesoDenegadoException();
        };
    }

    private FichaPaciente verPropia(final Sesion sesion, final long pacienteId) {
        sesion.exigir(Permiso.VER_FICHA_PROPIA);
        if (sesion.perfilIdObligatorio() != pacienteId) {
            throw new AccesoDenegadoException();
        }
        return completa(existente(pacienteId));
    }

    private FichaPaciente verComoDoctor(final Sesion sesion, final long pacienteId) {
        sesion.exigir(Permiso.VER_FICHA_CLINICA_DE_SUS_PACIENTES);
        if (!citas.existeCitaEntre(sesion.perfilIdObligatorio(), pacienteId)) {
            throw new AccesoDenegadoException();
        }
        final Paciente paciente = existente(pacienteId);
        // If the access cannot be recorded, the data is not delivered.
        auditoria.registrarObligatorio(sesion.usuarioId(), AccionAuditoria.CONSULTA_FICHA_CLINICA, ENTIDAD,
                pacienteId, null);
        return completa(paciente);
    }

    private FichaPaciente verBasica(final Sesion sesion, final long pacienteId) {
        sesion.exigir(Permiso.VER_FICHA_BASICA_PACIENTES);
        return new FichaPaciente(DatosBasicos.de(existente(pacienteId)), null);
    }

    private Paciente existente(final long pacienteId) {
        return pacientes.buscarPorId(pacienteId).orElseThrow(() -> new ValidacionException("El paciente no existe."));
    }

    private static FichaPaciente completa(final Paciente p) {
        return new FichaPaciente(DatosBasicos.de(p),
                new DatosClinicos(p.estaturaCm(), p.pesoLb(), p.tipoSangre(), p.enfermedades(), p.antecedentes()));
    }

}
