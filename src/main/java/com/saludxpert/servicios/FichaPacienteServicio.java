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
 * Acceso a la ficha de un paciente, con mínimo privilegio:
 * <ul>
 *   <li>el paciente ve la suya completa;</li>
 *   <li>un doctor ve la ficha completa solo si tiene una cita no cancelada con ese paciente, y cada
 *       consulta queda registrada antes de entregar los datos;</li>
 *   <li>recepción ve solo los datos básicos;</li>
 *   <li>el administrador no ve datos de pacientes.</li>
 * </ul>
 */
public final class FichaPacienteServicio {

    private static final String ENTIDAD = "pacientes";

    private final PacienteRepositorio pacientes;
    private final CitaRepositorio citas;
    private final AuditoriaServicio auditoria;

    public FichaPacienteServicio(final PacienteRepositorio pacientes, final CitaRepositorio citas,
            final AuditoriaServicio auditoria) {
        this.pacientes = pacientes;
        this.citas = citas;
        this.auditoria = auditoria;
    }

    /**
     * @throws AccesoDenegadoException si la sesión no puede ver esa ficha (un doctor sin cita con el paciente
     *         recibe el mismo error exista o no el paciente)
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
        // Si no se puede dejar constancia del acceso, no se entregan los datos.
        auditoria.registrarObligatorio(sesion.usuarioId(), AccionAuditoria.CONSULTA_FICHA_CLINICA, ENTIDAD,
                pacienteId, null);
        return completa(paciente);
    }

    private FichaPaciente verBasica(final Sesion sesion, final long pacienteId) {
        sesion.exigir(Permiso.VER_FICHA_BASICA_PACIENTES);
        return new FichaPaciente(basicos(existente(pacienteId)), null);
    }

    private Paciente existente(final long pacienteId) {
        return pacientes.buscarPorId(pacienteId).orElseThrow(() -> new ValidacionException("El paciente no existe."));
    }

    private static FichaPaciente completa(final Paciente p) {
        return new FichaPaciente(basicos(p),
                new DatosClinicos(p.estaturaCm(), p.pesoLb(), p.tipoSangre(), p.enfermedades(), p.antecedentes()));
    }

    private static DatosBasicos basicos(final Paciente p) {
        return new DatosBasicos(p.id(), p.nombre(), p.apellido(), p.cedula(), p.telefono(), p.genero(),
                p.fechaNacimiento(), p.nombreSeguro(), p.direccion());
    }
}
