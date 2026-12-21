package com.saludxpert.dominio;

/**
 * Actions recorded in the audit trail. They are persisted by {@link #name()} in
 * {@code auditoria.accion}, so constant names must stay stable once written to a
 * real database.
 */
public enum AccionAuditoria {
    INICIO_SESION,
    INICIO_SESION_FALLIDO,
    CAMBIO_PASSWORD,
    RESTABLECER_PASSWORD,
    CREAR_CUENTA,
    CREAR_PRIMER_ADMIN,
    ACTIVAR_CUENTA,
    DESACTIVAR_CUENTA,
    CONSULTA_FICHA_CLINICA,
    AGENDAR_CITA,
    CANCELAR_CITA,
    REPROGRAMAR_CITA,
    REGISTRAR_CONSULTA,
    LISTA_ESPERA_AGREGAR,
    LISTA_ESPERA_QUITAR,
    CAMBIO_CONFIGURACION_CENTRO,
    CAMBIO_HORARIO_CENTRO,
    CAMBIO_HORARIO_DOCTOR,
    CAMBIO_DIAS_CERRADOS,
    CAMBIO_ESPECIALIDADES,
    EDITAR_PERSONAL,
    EDITAR_PERFIL
}
