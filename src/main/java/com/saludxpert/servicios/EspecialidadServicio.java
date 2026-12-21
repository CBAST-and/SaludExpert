package com.saludxpert.servicios;

import com.saludxpert.datos.DoctorRepositorio;
import com.saludxpert.datos.EspecialidadRepositorio;
import com.saludxpert.db.ClaveDuplicadaException;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.Especialidad;
import com.saludxpert.dominio.NuevaEspecialidad;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.Permiso;
import com.saludxpert.seguridad.Sesion;

/**
 * Administrator management of the specialty catalog. To consult it, see
 * {@link DirectorioServicio}.
 */
public final class EspecialidadServicio {

    private static final String ENTIDAD = "especialidades";

    private final EspecialidadRepositorio especialidades;
    private final DoctorRepositorio doctores;
    private final AuditoriaServicio auditoria;

    /**
     * @param especialidades specialty catalog
     * @param doctores       doctor profiles (to block deleting a specialty in use)
     * @param auditoria      audit trail
     */
    public EspecialidadServicio(final EspecialidadRepositorio especialidades, final DoctorRepositorio doctores,
            final AuditoriaServicio auditoria) {
        this.especialidades = especialidades;
        this.doctores = doctores;
        this.auditoria = auditoria;
    }

    /**
     * Creates a specialty.
     *
     * @param admin administrator session
     * @param datos validated name and description
     * @return the created specialty
     * @throws ValidacionException if the name already exists
     */
    public Especialidad crear(final Sesion admin, final NuevaEspecialidad datos) {
        admin.exigir(Permiso.GESTIONAR_ESPECIALIDADES);
        final Especialidad creada;
        try {
            creada = especialidades.insertar(datos.nombre(), datos.descripcion());
        } catch (ClaveDuplicadaException e) {
            throw new ValidacionException("Ya existe una especialidad con ese nombre.");
        }
        auditoria.registrar(admin.usuarioId(), AccionAuditoria.CAMBIO_ESPECIALIDADES, ENTIDAD, creada.id(), "creada");
        return creada;
    }

    /**
     * Updates name and description.
     *
     * @param admin administrator session
     * @param id    specialty id
     * @param datos new name and description
     * @return the updated specialty
     * @throws ValidacionException if it does not exist or another one already has that name
     */
    public Especialidad editar(final Sesion admin, final long id, final NuevaEspecialidad datos) {
        admin.exigir(Permiso.GESTIONAR_ESPECIALIDADES);
        existente(id);
        try {
            especialidades.actualizar(id, datos.nombre(), datos.descripcion());
        } catch (ClaveDuplicadaException e) {
            throw new ValidacionException("Ya existe una especialidad con ese nombre.");
        }
        auditoria.registrar(admin.usuarioId(), AccionAuditoria.CAMBIO_ESPECIALIDADES, ENTIDAD, id, "editada");
        return existente(id);
    }

    /**
     * Deletes a specialty. A specialty still used by doctors cannot be deleted.
     *
     * @param admin administrator session
     * @param id    specialty id
     * @throws ValidacionException if it does not exist or doctors still use it
     */
    public void eliminar(final Sesion admin, final long id) {
        admin.exigir(Permiso.GESTIONAR_ESPECIALIDADES);
        existente(id);
        final long enUso = doctores.contarPorEspecialidad(id);
        if (enUso > 0) {
            throw new ValidacionException("No se puede eliminar la especialidad: la tienen " + enUso
                    + (enUso == 1 ? " doctor." : " doctores.") + " Cámbialos de especialidad primero.");
        }
        especialidades.eliminar(id);
        auditoria.registrar(admin.usuarioId(), AccionAuditoria.CAMBIO_ESPECIALIDADES, ENTIDAD, id, "eliminada");
    }

    private Especialidad existente(final long id) {
        return especialidades.buscarPorId(id).orElseThrow(() -> new ValidacionException("La especialidad no existe."));
    }
}
