package com.saludxpert.servicios;

import com.saludxpert.datos.DoctorRepositorio;
import com.saludxpert.datos.PacienteRepositorio;
import com.saludxpert.datos.RecepcionistaRepositorio;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.CambiosPerfilPaciente;
import com.saludxpert.dominio.Paciente;
import com.saludxpert.dominio.Telefono;
import com.saludxpert.seguridad.AccesoDenegadoException;
import com.saludxpert.seguridad.Permiso;
import com.saludxpert.seguridad.Sesion;

/**
 * Editing one's own profile. Each person edits only their own and only what
 * corresponds to them: a patient, their contact and self-declared health data;
 * a doctor or receptionist, their phone. Identity data (name, cedula, birth
 * date) and staff data are managed by the administrator. The audit trail notes
 * that a change happened, never the values.
 */
public final class PerfilServicio {

    private static final String PACIENTES = "pacientes";

    private final PacienteRepositorio pacientes;
    private final DoctorRepositorio doctores;
    private final RecepcionistaRepositorio recepcionistas;
    private final AuditoriaServicio auditoria;

    /**
     * @param pacientes      patient profiles
     * @param doctores       doctor profiles
     * @param recepcionistas receptionist profiles
     * @param auditoria      audit trail
     */
    public PerfilServicio(final PacienteRepositorio pacientes, final DoctorRepositorio doctores,
            final RecepcionistaRepositorio recepcionistas, final AuditoriaServicio auditoria) {
        this.pacientes = pacientes;
        this.doctores = doctores;
        this.recepcionistas = recepcionistas;
        this.auditoria = auditoria;
    }

    /**
     * The current patient updates their contact and health data.
     *
     * @param sesion  patient session
     * @param cambios new values (null optional fields clear the stored ones)
     * @return the updated profile
     * @throws AccesoDenegadoException if the session is not a patient
     */
    public Paciente actualizarPerfilPaciente(final Sesion sesion, final CambiosPerfilPaciente cambios) {
        sesion.exigir(Permiso.EDITAR_PERFIL_PROPIO);
        if (sesion.rol() != com.saludxpert.dominio.Rol.PACIENTE) {
            throw new AccesoDenegadoException();
        }
        final long id = sesion.perfilIdObligatorio();
        pacientes.actualizarPerfil(id, cambios);
        auditoria.registrar(sesion.usuarioId(), AccionAuditoria.EDITAR_PERFIL, PACIENTES, id, "perfil del paciente");
        return pacientes.buscarPorId(id).orElseThrow(() -> new IllegalStateException("El paciente no se encuentra."));
    }

    /**
     * Current phone of the caller's own profile.
     *
     * @param sesion caller session with a profile
     * @return the stored phone
     * @throws AccesoDenegadoException if the account has no editable profile (administrator)
     */
    public Telefono miTelefono(final Sesion sesion) {
        sesion.exigir(Permiso.EDITAR_PERFIL_PROPIO);
        return switch (sesion.rol()) {
            case PACIENTE -> pacientes.buscarPorId(sesion.perfilIdObligatorio())
                    .orElseThrow(() -> new IllegalStateException("El paciente no se encuentra.")).telefono();
            case DOCTOR -> doctores.buscarPorId(sesion.perfilIdObligatorio())
                    .orElseThrow(() -> new IllegalStateException("El doctor no se encuentra.")).telefono();
            case RECEPCIONISTA -> recepcionistas.buscarPorId(sesion.perfilIdObligatorio())
                    .orElseThrow(() -> new IllegalStateException("La recepcionista no se encuentra.")).telefono();
            default -> throw new AccesoDenegadoException();
        };
    }

    /**
     * Changes one's own phone (patient, doctor or receptionist).
     *
     * @param sesion   caller session with a profile
     * @param telefono new phone
     * @throws AccesoDenegadoException if the account has no editable profile (administrator)
     */
    public void cambiarMiTelefono(final Sesion sesion, final Telefono telefono) {
        sesion.exigir(Permiso.EDITAR_PERFIL_PROPIO);
        final long id = sesion.perfilIdObligatorio();
        final String entidad;
        switch (sesion.rol()) {
            case PACIENTE -> {
                pacientes.actualizarTelefono(id, telefono);
                entidad = PACIENTES;
            }
            case DOCTOR -> {
                doctores.actualizarTelefono(id, telefono);
                entidad = "doctores";
            }
            case RECEPCIONISTA -> {
                recepcionistas.actualizarTelefono(id, telefono);
                entidad = "recepcionistas";
            }
            default -> throw new AccesoDenegadoException();
        }
        auditoria.registrar(sesion.usuarioId(), AccionAuditoria.EDITAR_PERFIL, entidad, id, "teléfono");
    }
}
