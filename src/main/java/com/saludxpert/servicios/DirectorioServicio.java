package com.saludxpert.servicios;

import com.saludxpert.datos.DoctorRepositorio;
import com.saludxpert.datos.EspecialidadRepositorio;
import com.saludxpert.dominio.Especialidad;
import com.saludxpert.seguridad.Sesion;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Directory of specialties and doctors to choose whom to book with. Anyone
 * with a session may consult it. It only shows doctors with an active account
 * and only public data ({@link DoctorPublico}); full staff data is visible to
 * the administrator alone.
 */
public final class DirectorioServicio {

    private final EspecialidadRepositorio especialidades;
    private final DoctorRepositorio doctores;

    /**
     * @param especialidades specialty catalog
     * @param doctores       doctor profiles
     */
    public DirectorioServicio(final EspecialidadRepositorio especialidades, final DoctorRepositorio doctores) {
        this.especialidades = especialidades;
        this.doctores = doctores;
    }

    /**
     * @param sesion caller session
     * @return every specialty, ordered by name
     */
    public List<Especialidad> especialidades(final Sesion sesion) {
        exigir(sesion);
        return especialidades.listar();
    }

    /**
     * @param sesion caller session
     * @return every active doctor as public data
     */
    public List<DoctorPublico> doctores(final Sesion sesion) {
        exigir(sesion);
        return doctores.listarActivos().stream().map(DoctorPublico::de).toList();
    }

    /**
     * @param sesion         caller session
     * @param especialidadId specialty to filter by
     * @return active doctors of that specialty as public data
     */
    public List<DoctorPublico> doctoresDeEspecialidad(final Sesion sesion, final long especialidadId) {
        exigir(sesion);
        return doctores.listarActivosPorEspecialidad(especialidadId).stream().map(DoctorPublico::de).toList();
    }

    /**
     * @param sesion   caller session
     * @param doctorId doctor id
     * @return the doctor if the account is active; empty if it does not exist or is deactivated
     */
    public Optional<DoctorPublico> doctor(final Sesion sesion, final long doctorId) {
        exigir(sesion);
        return doctores.buscarPorId(doctorId).filter(d -> d.activo()).map(DoctorPublico::de);
    }

    /** Any valid session may use the directory, but not one that must still change its password. */
    private static void exigir(final Sesion sesion) {
        Objects.requireNonNull(sesion, "sesion").exigirContrasenaDefinitiva();
    }
}
