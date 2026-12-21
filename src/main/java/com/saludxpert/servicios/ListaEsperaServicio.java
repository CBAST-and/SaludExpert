package com.saludxpert.servicios;

import com.saludxpert.datos.DoctorRepositorio;
import com.saludxpert.datos.ListaEsperaRepositorio;
import com.saludxpert.datos.PacienteRepositorio;
import com.saludxpert.db.ClaveDuplicadaException;
import com.saludxpert.dominio.AccionAuditoria;
import com.saludxpert.dominio.Doctor;
import com.saludxpert.dominio.EsperaDetalle;
import com.saludxpert.dominio.ListaEspera;
import com.saludxpert.dominio.NuevaEspera;
import com.saludxpert.dominio.ValidacionException;
import com.saludxpert.seguridad.Permiso;
import com.saludxpert.seguridad.Sesion;
import java.util.List;

/**
 * Waiting list managed by reception: a patient asks to be called when a slot is
 * available and reception removes the request once it is booked. It stores only
 * who waits, for what and a short note; no clinical data.
 */
public final class ListaEsperaServicio {

    private static final String ENTIDAD = "lista_espera";

    private final PacienteRepositorio pacientes;
    private final DoctorRepositorio doctores;
    private final ListaEsperaRepositorio espera;
    private final AuditoriaServicio auditoria;

    /**
     * @param pacientes patient profiles
     * @param doctores  doctor profiles (validate the preferred doctor)
     * @param espera    waiting list storage
     * @param auditoria audit trail
     */
    public ListaEsperaServicio(final PacienteRepositorio pacientes, final DoctorRepositorio doctores,
            final ListaEsperaRepositorio espera, final AuditoriaServicio auditoria) {
        this.pacientes = pacientes;
        this.doctores = doctores;
        this.espera = espera;
        this.auditoria = auditoria;
    }

    /**
     * Adds a patient to the waiting list.
     *
     * @param sesion reception session
     * @param datos  request data
     * @return the stored request
     * @throws ValidacionException if the patient does not exist, the doctor is not
     *         active or does not belong to the specialty, or the patient already waits
     */
    public ListaEspera agregar(final Sesion sesion, final NuevaEspera datos) {
        sesion.exigir(Permiso.GESTIONAR_LISTA_ESPERA);
        if (pacientes.buscarPorId(datos.pacienteId()).isEmpty()) {
            throw new ValidacionException("El paciente no existe.");
        }
        if (datos.doctorId() != null) {
            final Doctor doctor = doctores.buscarPorId(datos.doctorId())
                    .orElseThrow(() -> new ValidacionException("El doctor no existe."));
            if (!doctor.activo()) {
                throw new ValidacionException("El doctor no está disponible.");
            }
            if (doctor.especialidad().id() != datos.especialidadId()) {
                throw new ValidacionException("El doctor no pertenece a esa especialidad.");
            }
        }
        final ListaEspera entrada;
        try {
            entrada = espera.agregar(datos);
        } catch (ClaveDuplicadaException e) {
            throw new ValidacionException("Ese paciente ya está en la lista de espera.");
        }
        auditoria.registrar(sesion.usuarioId(), AccionAuditoria.LISTA_ESPERA_AGREGAR, ENTIDAD, entrada.id(),
                "paciente " + datos.pacienteId());
        return entrada;
    }

    /**
     * The whole waiting list, in arrival order.
     *
     * @param sesion reception session
     * @return the requests with names
     */
    public List<EsperaDetalle> listar(final Sesion sesion) {
        sesion.exigir(Permiso.VER_LISTA_ESPERA);
        return espera.listar();
    }

    /**
     * Removes a request (for example once the patient was booked or no longer
     * needs it).
     *
     * @param sesion reception session
     * @param id     request id
     * @throws ValidacionException if it no longer exists
     */
    public void quitar(final Sesion sesion, final long id) {
        sesion.exigir(Permiso.GESTIONAR_LISTA_ESPERA);
        if (!espera.quitar(id)) {
            throw new ValidacionException("La entrada ya no está en la lista.");
        }
        auditoria.registrar(sesion.usuarioId(), AccionAuditoria.LISTA_ESPERA_QUITAR, ENTIDAD, id, null);
    }
}
