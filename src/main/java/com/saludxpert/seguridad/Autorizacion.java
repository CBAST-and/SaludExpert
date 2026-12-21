package com.saludxpert.seguridad;

import com.saludxpert.dominio.Rol;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * What each role may do. It is the only permission table in the system: if who
 * can do what must change, it changes here.
 *
 * <p>Least privilege applies: the administrator manages staff but cannot see
 * patient data, and reception sees basic but not clinical data.
 */
public final class Autorizacion {

    private static final Map<Rol, Set<Permiso>> MATRIZ = new EnumMap<>(Rol.class);

    static {
        MATRIZ.put(Rol.PACIENTE, EnumSet.of(
                Permiso.AGENDAR_CITA_PROPIA,
                Permiso.VER_CITAS_PROPIAS,
                Permiso.CANCELAR_CITA_PROPIA,
                Permiso.REPROGRAMAR_CITA_PROPIA,
                Permiso.VER_FICHA_PROPIA,
                Permiso.VER_CONSULTAS_PROPIAS,
                Permiso.EDITAR_PERFIL_PROPIO,
                Permiso.CAMBIAR_PROPIA_PASSWORD));
        MATRIZ.put(Rol.DOCTOR, EnumSet.of(
                Permiso.VER_AGENDA_PROPIA,
                Permiso.ATENDER_CITAS,
                Permiso.REGISTRAR_CONSULTA,
                Permiso.VER_FICHA_CLINICA_DE_SUS_PACIENTES,
                Permiso.CANCELAR_CITA_COMO_DOCTOR,
                Permiso.EDITAR_PERFIL_PROPIO,
                Permiso.CAMBIAR_PROPIA_PASSWORD));
        MATRIZ.put(Rol.RECEPCIONISTA, EnumSet.of(
                Permiso.VER_TODAS_LAS_CITAS,
                Permiso.AGENDAR_PARA_PACIENTES,
                Permiso.CANCELAR_CUALQUIER_CITA,
                Permiso.REPROGRAMAR_CUALQUIER_CITA,
                Permiso.BUSCAR_PACIENTES,
                Permiso.VER_FICHA_BASICA_PACIENTES,
                Permiso.VER_LISTA_ESPERA,
                Permiso.GESTIONAR_LISTA_ESPERA,
                Permiso.EDITAR_PERFIL_PROPIO,
                Permiso.CAMBIAR_PROPIA_PASSWORD));
        MATRIZ.put(Rol.ADMIN, EnumSet.of(
                Permiso.GESTIONAR_DOCTORES,
                Permiso.GESTIONAR_RECEPCIONISTAS,
                Permiso.GESTIONAR_ESPECIALIDADES,
                Permiso.GESTIONAR_HORARIOS,
                Permiso.GESTIONAR_CUENTAS,
                Permiso.VER_AUDITORIA,
                Permiso.VER_REPORTES,
                Permiso.CAMBIAR_PROPIA_PASSWORD));
    }

    private Autorizacion() {
    }

    /**
     * @param rol     role to check
     * @param permiso permission requested
     * @return true if the role has that permission
     */
    public static boolean puede(final Rol rol, final Permiso permiso) {
        return MATRIZ.get(rol).contains(permiso);
    }

    /**
     * @param rol role
     * @return an unmodifiable view of the permissions granted to that role
     */
    public static Set<Permiso> permisosDe(final Rol rol) {
        return Collections.unmodifiableSet(MATRIZ.get(rol));
    }
}
