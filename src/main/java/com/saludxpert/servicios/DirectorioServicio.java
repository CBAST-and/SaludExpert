package com.saludxpert.servicios;

import com.saludxpert.datos.DoctorRepositorio;
import com.saludxpert.datos.EspecialidadRepositorio;
import com.saludxpert.dominio.Especialidad;
import com.saludxpert.seguridad.Sesion;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Directorio de especialidades y doctores para elegir con quién agendar. Cualquier persona con sesión puede
 * consultarlo. Solo muestra los doctores con la cuenta activa y solo los datos públicos
 * ({@link DoctorPublico}); los datos completos del personal los ve únicamente el administrador.
 */
public final class DirectorioServicio {

    private final EspecialidadRepositorio especialidades;
    private final DoctorRepositorio doctores;

    public DirectorioServicio(final EspecialidadRepositorio especialidades, final DoctorRepositorio doctores) {
        this.especialidades = especialidades;
        this.doctores = doctores;
    }

    public List<Especialidad> especialidades(final Sesion sesion) {
        exigir(sesion);
        return especialidades.listar();
    }

    public List<DoctorPublico> doctores(final Sesion sesion) {
        exigir(sesion);
        return doctores.listarActivos().stream().map(DoctorPublico::de).toList();
    }

    public List<DoctorPublico> doctoresDeEspecialidad(final Sesion sesion, final long especialidadId) {
        exigir(sesion);
        return doctores.listarActivosPorEspecialidad(especialidadId).stream().map(DoctorPublico::de).toList();
    }

    /** Un doctor con la cuenta activa; vacío si no existe o está desactivado. */
    public Optional<DoctorPublico> doctor(final Sesion sesion, final long doctorId) {
        exigir(sesion);
        return doctores.buscarPorId(doctorId).filter(d -> d.activo()).map(DoctorPublico::de);
    }

    private static void exigir(final Sesion sesion) {
        Objects.requireNonNull(sesion, "sesion").exigirContrasenaDefinitiva();
    }
}
