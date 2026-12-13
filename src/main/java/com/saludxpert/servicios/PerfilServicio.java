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
 * Edición del perfil propio. Cada persona edita solo lo suyo y solo lo que le corresponde: un paciente, su contacto
 * y sus datos de salud declarados; un doctor o una recepcionista, su teléfono. Los datos de identidad (nombre,
 * cédula, fecha de nacimiento) y los del personal los gestiona el administrador. La auditoría anota que hubo un
 * cambio, nunca los valores.
 */
public final class PerfilServicio {

    private static final String PACIENTES = "pacientes";

    private final PacienteRepositorio pacientes;
    private final DoctorRepositorio doctores;
    private final RecepcionistaRepositorio recepcionistas;
    private final AuditoriaServicio auditoria;

    public PerfilServicio(final PacienteRepositorio pacientes, final DoctorRepositorio doctores,
            final RecepcionistaRepositorio recepcionistas, final AuditoriaServicio auditoria) {
        this.pacientes = pacientes;
        this.doctores = doctores;
        this.recepcionistas = recepcionistas;
        this.auditoria = auditoria;
    }

    /** El paciente actualiza su contacto y sus datos de salud. Devuelve el perfil ya actualizado. */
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

    /** Cambia el teléfono propio (paciente, doctor o recepcionista). */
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
