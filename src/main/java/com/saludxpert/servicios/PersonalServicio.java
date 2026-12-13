package com.saludxpert.servicios;

import com.saludxpert.datos.DoctorRepositorio;
import com.saludxpert.datos.EspecialidadRepositorio;
import com.saludxpert.datos.RecepcionistaRepositorio;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.CambiosDoctor;
import com.saludxpert.dominio.CambiosRecepcionista;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.Recepcionista;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.Permiso;
import com.saludxpert.seguridad.Sesion;
import java.util.List;

/**
 * Consulta y edición del personal por el administrador. Las altas están en {@link RegistroServicio} y la
 * activación, desactivación y restablecimiento de contraseña en {@link CuentasServicio}. La cédula y el correo
 * no se pueden cambiar: identifican a la persona.
 */
public final class PersonalServicio {

    private final DoctorRepositorio doctores;
    private final RecepcionistaRepositorio recepcionistas;
    private final EspecialidadRepositorio especialidades;
    private final AuditoriaServicio auditoria;

    public PersonalServicio(final DoctorRepositorio doctores, final RecepcionistaRepositorio recepcionistas,
            final EspecialidadRepositorio especialidades, final AuditoriaServicio auditoria) {
        this.doctores = doctores;
        this.recepcionistas = recepcionistas;
        this.especialidades = especialidades;
        this.auditoria = auditoria;
    }

    /** Todos los doctores, también los desactivados. */
    public List<Doctor> doctores(final Sesion admin) {
        admin.exigir(Permiso.GESTIONAR_DOCTORES);
        return doctores.listar();
    }

    public List<Doctor> buscarDoctores(final Sesion admin, final String texto) {
        admin.exigir(Permiso.GESTIONAR_DOCTORES);
        return doctores.buscar(texto);
    }

    public List<Recepcionista> recepcionistas(final Sesion admin) {
        admin.exigir(Permiso.GESTIONAR_RECEPCIONISTAS);
        return recepcionistas.listar();
    }

    public List<Recepcionista> buscarRecepcionistas(final Sesion admin, final String texto) {
        admin.exigir(Permiso.GESTIONAR_RECEPCIONISTAS);
        return recepcionistas.buscar(texto);
    }

    public Doctor actualizarDoctor(final Sesion admin, final long doctorId, final CambiosDoctor cambios) {
        admin.exigir(Permiso.GESTIONAR_DOCTORES);
        if (especialidades.buscarPorId(cambios.especialidadId()).isEmpty()) {
            throw new ValidacionException("La especialidad seleccionada no existe.");
        }
        if (!doctores.actualizar(doctorId, cambios)) {
            throw new ValidacionException("El doctor no existe.");
        }
        auditoria.registrar(admin.usuarioId(), AccionAuditoria.EDITAR_PERSONAL, "doctores", doctorId, null);
        return doctores.buscarPorId(doctorId).orElseThrow(() -> new IllegalStateException("El doctor no se encuentra."));
    }

    public Recepcionista actualizarRecepcionista(final Sesion admin, final long recepcionistaId,
            final CambiosRecepcionista cambios) {
        admin.exigir(Permiso.GESTIONAR_RECEPCIONISTAS);
        if (!recepcionistas.actualizar(recepcionistaId, cambios)) {
            throw new ValidacionException("La recepcionista no existe.");
        }
        auditoria.registrar(admin.usuarioId(), AccionAuditoria.EDITAR_PERSONAL, "recepcionistas", recepcionistaId, null);
        return recepcionistas.buscarPorId(recepcionistaId)
                .orElseThrow(() -> new IllegalStateException("La recepcionista no se encuentra."));
    }
}
