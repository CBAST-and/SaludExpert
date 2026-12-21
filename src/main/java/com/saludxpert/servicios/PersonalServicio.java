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
 * Administrator listing and editing of staff. Account creation is in
 * {@link RegistroServicio} and activation, deactivation and password resets are
 * in {@link CuentasServicio}. Cedula and email cannot be changed: they identify
 * the person.
 */
public final class PersonalServicio {

    private final DoctorRepositorio doctores;
    private final RecepcionistaRepositorio recepcionistas;
    private final EspecialidadRepositorio especialidades;
    private final AuditoriaServicio auditoria;

    /**
     * @param doctores       doctor profiles
     * @param recepcionistas receptionist profiles
     * @param especialidades specialty catalog (validates the chosen specialty)
     * @param auditoria      audit trail
     */
    public PersonalServicio(final DoctorRepositorio doctores, final RecepcionistaRepositorio recepcionistas,
            final EspecialidadRepositorio especialidades, final AuditoriaServicio auditoria) {
        this.doctores = doctores;
        this.recepcionistas = recepcionistas;
        this.especialidades = especialidades;
        this.auditoria = auditoria;
    }

    /**
     * @param admin administrator session
     * @return every doctor, deactivated ones included
     */
    public List<Doctor> doctores(final Sesion admin) {
        admin.exigir(Permiso.GESTIONAR_DOCTORES);
        return doctores.listar();
    }

    /**
     * @param admin administrator session
     * @param texto name fragment
     * @return matching doctors, deactivated ones included
     */
    public List<Doctor> buscarDoctores(final Sesion admin, final String texto) {
        admin.exigir(Permiso.GESTIONAR_DOCTORES);
        return doctores.buscar(texto);
    }

    /**
     * @param admin administrator session
     * @return every receptionist, deactivated ones included
     */
    public List<Recepcionista> recepcionistas(final Sesion admin) {
        admin.exigir(Permiso.GESTIONAR_RECEPCIONISTAS);
        return recepcionistas.listar();
    }

    /**
     * @param admin administrator session
     * @param texto name fragment
     * @return matching receptionists
     */
    public List<Recepcionista> buscarRecepcionistas(final Sesion admin, final String texto) {
        admin.exigir(Permiso.GESTIONAR_RECEPCIONISTAS);
        return recepcionistas.buscar(texto);
    }

    /**
     * Updates a doctor's editable data.
     *
     * @param admin    administrator session
     * @param doctorId doctor id
     * @param cambios  new values
     * @return the updated doctor
     * @throws ValidacionException if the doctor or the chosen specialty does not exist
     */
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

    /**
     * Updates a receptionist's editable data.
     *
     * @param admin            administrator session
     * @param recepcionistaId  receptionist id
     * @param cambios          new values
     * @return the updated receptionist
     * @throws ValidacionException if the receptionist does not exist
     */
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
