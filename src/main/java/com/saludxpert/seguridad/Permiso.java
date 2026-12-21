package com.saludxpert.seguridad;

/**
 * Actions that can be allowed or denied depending on the role. See
 * {@link Autorizacion}.
 */
public enum Permiso {
    // Patient
    AGENDAR_CITA_PROPIA,
    VER_CITAS_PROPIAS,
    CANCELAR_CITA_PROPIA,
    REPROGRAMAR_CITA_PROPIA,
    VER_FICHA_PROPIA,
    // Doctor
    CANCELAR_CITA_COMO_DOCTOR,
    VER_AGENDA_PROPIA,
    ATENDER_CITAS,
    VER_FICHA_CLINICA_DE_SUS_PACIENTES,
    // Reception
    VER_TODAS_LAS_CITAS,
    AGENDAR_PARA_PACIENTES,
    CANCELAR_CUALQUIER_CITA,
    REPROGRAMAR_CUALQUIER_CITA,
    BUSCAR_PACIENTES,
    VER_FICHA_BASICA_PACIENTES,
    // Administration
    GESTIONAR_DOCTORES,
    GESTIONAR_RECEPCIONISTAS,
    GESTIONAR_ESPECIALIDADES,
    GESTIONAR_HORARIOS,
    GESTIONAR_CUENTAS,
    VER_AUDITORIA,
    // Every role with a profile
    EDITAR_PERFIL_PROPIO,
    // Everyone
    CAMBIAR_PROPIA_PASSWORD
}
