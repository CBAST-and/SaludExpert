package com.saludxpert.seguridad;

/** Acciones que se pueden permitir o negar según el rol. Ver {@link Autorizacion}. */
public enum Permiso {
    // Paciente
    AGENDAR_CITA_PROPIA,
    VER_CITAS_PROPIAS,
    CANCELAR_CITA_PROPIA,
    VER_FICHA_PROPIA,
    // Doctor
    VER_AGENDA_PROPIA,
    ATENDER_CITAS,
    VER_FICHA_CLINICA_DE_SUS_PACIENTES,
    // Recepción
    VER_TODAS_LAS_CITAS,
    AGENDAR_PARA_PACIENTES,
    CANCELAR_CUALQUIER_CITA,
    BUSCAR_PACIENTES,
    VER_FICHA_BASICA_PACIENTES,
    // Administración
    GESTIONAR_DOCTORES,
    GESTIONAR_RECEPCIONISTAS,
    GESTIONAR_ESPECIALIDADES,
    GESTIONAR_CUENTAS,
    VER_AUDITORIA,
    // Todos
    CAMBIAR_PROPIA_PASSWORD
}
