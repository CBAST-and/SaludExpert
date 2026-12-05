package com.saludxpert.dominio;

/** Acciones que quedan registradas en la auditoría. Se guardan por nombre. */
public enum AccionAuditoria {
    INICIO_SESION,
    INICIO_SESION_FALLIDO,
    CAMBIO_PASSWORD,
    RESTABLECER_PASSWORD,
    CREAR_CUENTA,
    CREAR_PRIMER_ADMIN,
    ACTIVAR_CUENTA,
    DESACTIVAR_CUENTA,
    CONSULTA_FICHA_CLINICA
}
