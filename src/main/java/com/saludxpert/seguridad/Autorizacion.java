package com.saludxpert.seguridad;

import com.saludxpert.dominio.Rol;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Qué puede hacer cada rol. Es la única tabla de permisos del sistema: si hay que
 * cambiar quién puede qué, se cambia aquí.
 *
 * <p>Se aplica el mínimo privilegio: el administrador gestiona al personal pero no ve
 * datos de pacientes, y recepción ve datos básicos pero no clínicos.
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
                Permiso.EDITAR_PERFIL_PROPIO,
                Permiso.CAMBIAR_PROPIA_PASSWORD));
        MATRIZ.put(Rol.DOCTOR, EnumSet.of(
                Permiso.VER_AGENDA_PROPIA,
                Permiso.ATENDER_CITAS,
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
                Permiso.EDITAR_PERFIL_PROPIO,
                Permiso.CAMBIAR_PROPIA_PASSWORD));
        MATRIZ.put(Rol.ADMIN, EnumSet.of(
                Permiso.GESTIONAR_DOCTORES,
                Permiso.GESTIONAR_RECEPCIONISTAS,
                Permiso.GESTIONAR_ESPECIALIDADES,
                Permiso.GESTIONAR_HORARIOS,
                Permiso.GESTIONAR_CUENTAS,
                Permiso.VER_AUDITORIA,
                Permiso.CAMBIAR_PROPIA_PASSWORD));
    }

    private Autorizacion() {
    }

    public static boolean puede(final Rol rol, final Permiso permiso) {
        return MATRIZ.get(rol).contains(permiso);
    }

    public static Set<Permiso> permisosDe(final Rol rol) {
        return Collections.unmodifiableSet(MATRIZ.get(rol));
    }
}
