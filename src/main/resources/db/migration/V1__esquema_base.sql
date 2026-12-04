-- ============================================================================
-- V1: esquema base de SaludXpert v2
-- Compatible con MySQL 8 y MariaDB 10.5 o superior.
--
-- Cambios respecto a la v1 del sistema (ver docs/esquema.md):
--  * Una sola tabla de identidad (usuarios) con rol, en lugar de cuatro tablas
--    sueltas que el login no leia completas.
--  * Los perfiles (pacientes, doctores, recepcionistas) cuelgan de usuarios.
--  * Las citas se identifican por id (no por nombre) y la base impide reservas
--    duplicadas del mismo doctor o del mismo paciente en una misma franja.
--  * Nada se borra: las cuentas se desactivan (activo = 0).
-- ============================================================================

CREATE TABLE usuarios (
    id                     BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    correo                 VARCHAR(150)    NOT NULL,
    password_hash          VARCHAR(100)    NOT NULL,
    rol                    ENUM('PACIENTE', 'DOCTOR', 'RECEPCIONISTA', 'ADMIN') NOT NULL,
    activo                 TINYINT(1)      NOT NULL DEFAULT 1,
    debe_cambiar_password  TINYINT(1)      NOT NULL DEFAULT 0,
    intentos_fallidos      SMALLINT UNSIGNED NOT NULL DEFAULT 0,
    bloqueado_hasta        DATETIME        NULL,
    ultimo_acceso          DATETIME        NULL,
    creado_en              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_usuarios_correo UNIQUE (correo)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE especialidades (
    id           INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    nombre       VARCHAR(100)  NOT NULL,
    descripcion  VARCHAR(500)  NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_especialidades_nombre UNIQUE (nombre)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE pacientes (
    id                BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    usuario_id        BIGINT UNSIGNED NOT NULL,
    nombre            VARCHAR(100)    NOT NULL,
    apellido          VARCHAR(100)    NOT NULL,
    cedula            VARCHAR(20)     NOT NULL,
    telefono          VARCHAR(20)     NOT NULL,
    genero            ENUM('FEMENINO', 'MASCULINO') NOT NULL,
    fecha_nacimiento  DATE            NOT NULL,
    estatura_cm       SMALLINT UNSIGNED NULL,
    peso              DECIMAL(6,2)    NULL,
    tipo_sangre       VARCHAR(3)      NULL,
    nombre_seguro     VARCHAR(100)    NULL,
    direccion         VARCHAR(255)    NULL,
    enfermedades      TEXT            NULL,
    antecedentes      TEXT            NULL,
    registrado_en     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_pacientes_usuario UNIQUE (usuario_id),
    CONSTRAINT uq_pacientes_cedula UNIQUE (cedula),
    CONSTRAINT fk_pacientes_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id),
    CONSTRAINT ck_pacientes_sangre CHECK (tipo_sangre IS NULL OR tipo_sangre IN ('A+', 'A-', 'B+', 'B-', 'AB+', 'AB-', 'O+', 'O-')),
    CONSTRAINT ck_pacientes_estatura CHECK (estatura_cm IS NULL OR estatura_cm BETWEEN 30 AND 260),
    CONSTRAINT ck_pacientes_peso CHECK (peso IS NULL OR peso BETWEEN 1 AND 700)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE doctores (
    id               BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    usuario_id       BIGINT UNSIGNED NOT NULL,
    nombre           VARCHAR(100)    NOT NULL,
    apellidos        VARCHAR(100)    NOT NULL,
    cedula           VARCHAR(20)     NOT NULL,
    telefono         VARCHAR(20)     NOT NULL,
    genero           ENUM('FEMENINO', 'MASCULINO') NOT NULL,
    edad             TINYINT UNSIGNED NULL,
    especialidad_id  INT UNSIGNED    NOT NULL,
    registrado_en    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_doctores_usuario UNIQUE (usuario_id),
    CONSTRAINT uq_doctores_cedula UNIQUE (cedula),
    CONSTRAINT fk_doctores_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id),
    CONSTRAINT fk_doctores_especialidad FOREIGN KEY (especialidad_id) REFERENCES especialidades (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE recepcionistas (
    id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    usuario_id     BIGINT UNSIGNED NOT NULL,
    nombre         VARCHAR(100)    NOT NULL,
    apellidos      VARCHAR(100)    NOT NULL,
    cedula         VARCHAR(20)     NOT NULL,
    telefono       VARCHAR(20)     NOT NULL,
    genero         ENUM('FEMENINO', 'MASCULINO') NOT NULL,
    edad           TINYINT UNSIGNED NULL,
    registrado_en  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_recepcionistas_usuario UNIQUE (usuario_id),
    CONSTRAINT uq_recepcionistas_cedula UNIQUE (cedula),
    CONSTRAINT fk_recepcionistas_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- slot_ocupado vale 1 mientras la cita no este cancelada y NULL cuando lo esta.
-- Como NULL no cuenta para las restricciones UNIQUE, una franja cancelada
-- vuelve a quedar libre y no se puede reservar dos veces una franja activa.
CREATE TABLE citas (
    id                  BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    paciente_id         BIGINT UNSIGNED NOT NULL,
    doctor_id           BIGINT UNSIGNED NOT NULL,
    fecha               DATE            NOT NULL,
    hora                TIME            NOT NULL,
    motivo              VARCHAR(500)    NOT NULL,
    estado              ENUM('PENDIENTE', 'EN_CURSO', 'FINALIZADA', 'CANCELADA') NOT NULL DEFAULT 'PENDIENTE',
    motivo_cancelacion  VARCHAR(500)    NULL,
    creada_en           DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    slot_ocupado        TINYINT GENERATED ALWAYS AS (IF(estado = 'CANCELADA', NULL, 1)) STORED,
    PRIMARY KEY (id),
    CONSTRAINT uq_citas_doctor_franja UNIQUE (doctor_id, fecha, hora, slot_ocupado),
    CONSTRAINT uq_citas_paciente_franja UNIQUE (paciente_id, fecha, hora, slot_ocupado),
    CONSTRAINT fk_citas_paciente FOREIGN KEY (paciente_id) REFERENCES pacientes (id),
    CONSTRAINT fk_citas_doctor FOREIGN KEY (doctor_id) REFERENCES doctores (id),
    KEY ix_citas_doctor_fecha (doctor_id, fecha),
    KEY ix_citas_paciente_fecha (paciente_id, fecha)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Registro de quien hace que sobre datos de salud (se usa desde la Etapa 4).
CREATE TABLE auditoria (
    id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    usuario_id  BIGINT UNSIGNED NULL,
    accion      VARCHAR(50)     NOT NULL,
    entidad     VARCHAR(50)     NOT NULL,
    entidad_id  BIGINT UNSIGNED NULL,
    detalle     VARCHAR(500)    NULL,
    creado_en   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_auditoria_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE SET NULL,
    KEY ix_auditoria_entidad (entidad, entidad_id),
    KEY ix_auditoria_fecha (creado_en)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
