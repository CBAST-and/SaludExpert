-- ============================================================================
-- V1: base schema for SaludXpert v2
-- Compatible with MySQL 8 and MariaDB 10.5 or newer.
--
-- WHILE NO REAL DATABASE EXISTS, this file and V2 are edited in place.
-- Once the production database is created they are FROZEN (Flyway detects any
-- change and refuses to continue) and every later change goes in a new
-- migration (V3, V4...). See docs/database-schema.md.
--
--  * A single identity table (usuarios) holds the role; profiles hang from it.
--  * Appointments are identified by id and the database itself prevents double
--    booking of the same doctor or the same patient in one slot.
--  * The center schedule, its closed days and each doctor's availability are
--    data, not code constants: every medical center configures its own.
--  * Nothing is deleted: accounts are deactivated (activo = 0).
-- ============================================================================

CREATE TABLE usuarios (
    id                     BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    correo                 VARCHAR(150)    NOT NULL,
    password_hash          VARCHAR(255)    NOT NULL,
    rol                    ENUM('PACIENTE', 'DOCTOR', 'RECEPCIONISTA', 'ADMIN') NOT NULL,
    activo                 TINYINT(1)      NOT NULL DEFAULT 1,
    debe_cambiar_password  TINYINT(1)      NOT NULL DEFAULT 0,
    intentos_fallidos      SMALLINT UNSIGNED NOT NULL DEFAULT 0,
    bloqueado_hasta        DATETIME        NULL,
    ultimo_acceso          DATETIME        NULL,
    creado_en              DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    -- The collation is case-insensitive, so this also blocks correo variants
    -- that differ only in letter case.
    CONSTRAINT uq_usuarios_correo UNIQUE (correo),
    -- Supports counting active accounts per role without scanning the table.
    KEY ix_usuarios_rol_activo (rol, activo)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE especialidades (
    id           INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    nombre       VARCHAR(100)  NOT NULL,
    descripcion  VARCHAR(500)  NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_especialidades_nombre UNIQUE (nombre)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Height in centimeters, weight in pounds, cedula of 11 digits and phone of 10
-- digits (no dashes) are checked here as well as in the application.
CREATE TABLE pacientes (
    id                BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    usuario_id        BIGINT UNSIGNED NOT NULL,
    nombre            VARCHAR(100)    NOT NULL,
    apellido          VARCHAR(100)    NOT NULL,
    cedula            VARCHAR(11)     NOT NULL,
    telefono          VARCHAR(20)     NOT NULL,
    genero            ENUM('FEMENINO', 'MASCULINO') NOT NULL,
    fecha_nacimiento  DATE            NOT NULL,
    estatura_cm       SMALLINT UNSIGNED NULL,
    peso_lb           DECIMAL(6,2)    NULL,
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
    CONSTRAINT ck_pacientes_peso_lb CHECK (peso_lb IS NULL OR peso_lb BETWEEN 1 AND 700),
    CONSTRAINT ck_pacientes_cedula CHECK (cedula REGEXP '^[0-9]{11}$'),
    CONSTRAINT ck_pacientes_telefono CHECK (telefono REGEXP '^[0-9]{10}$'),
    -- Speeds up the default listing order (search itself uses LIKE '%...%').
    KEY ix_pacientes_nombre (apellido, nombre)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- fecha_nacimiento is optional. The 18-120 year range is enforced by the
-- application: MySQL CHECK constraints cannot call CURDATE(), so the database
-- only guards an impossible lower bound here.
CREATE TABLE doctores (
    id                BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    usuario_id        BIGINT UNSIGNED NOT NULL,
    nombre            VARCHAR(100)    NOT NULL,
    apellidos         VARCHAR(100)    NOT NULL,
    cedula            VARCHAR(11)     NOT NULL,
    telefono          VARCHAR(20)     NOT NULL,
    genero            ENUM('FEMENINO', 'MASCULINO') NOT NULL,
    fecha_nacimiento  DATE            NULL,
    especialidad_id   INT UNSIGNED    NOT NULL,
    registrado_en     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_doctores_usuario UNIQUE (usuario_id),
    CONSTRAINT uq_doctores_cedula UNIQUE (cedula),
    CONSTRAINT fk_doctores_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id),
    CONSTRAINT fk_doctores_especialidad FOREIGN KEY (especialidad_id) REFERENCES especialidades (id),
    CONSTRAINT ck_doctores_cedula CHECK (cedula REGEXP '^[0-9]{11}$'),
    CONSTRAINT ck_doctores_telefono CHECK (telefono REGEXP '^[0-9]{10}$'),
    CONSTRAINT ck_doctores_nacimiento CHECK (fecha_nacimiento IS NULL OR fecha_nacimiento >= '1900-01-01')
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE recepcionistas (
    id                BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    usuario_id        BIGINT UNSIGNED NOT NULL,
    nombre            VARCHAR(100)    NOT NULL,
    apellidos         VARCHAR(100)    NOT NULL,
    cedula            VARCHAR(11)     NOT NULL,
    telefono          VARCHAR(20)     NOT NULL,
    genero            ENUM('FEMENINO', 'MASCULINO') NOT NULL,
    fecha_nacimiento  DATE            NULL,
    registrado_en     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_recepcionistas_usuario UNIQUE (usuario_id),
    CONSTRAINT uq_recepcionistas_cedula UNIQUE (cedula),
    CONSTRAINT fk_recepcionistas_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id),
    CONSTRAINT ck_recepcionistas_cedula CHECK (cedula REGEXP '^[0-9]{11}$'),
    CONSTRAINT ck_recepcionistas_telefono CHECK (telefono REGEXP '^[0-9]{10}$'),
    CONSTRAINT ck_recepcionistas_nacimiento CHECK (fecha_nacimiento IS NULL OR fecha_nacimiento >= '1900-01-01')
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- slot_ocupado is 1 while the appointment is not cancelled and NULL once it is.
-- NULL does not take part in UNIQUE constraints, so a cancelled slot becomes
-- free again and an active slot can never be booked twice.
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
    -- A cancellation reason only makes sense on a cancelled appointment.
    CONSTRAINT ck_citas_motivo_cancelacion CHECK (motivo_cancelacion IS NULL OR estado = 'CANCELADA'),
    KEY ix_citas_doctor_fecha (doctor_id, fecha),
    KEY ix_citas_paciente_fecha (paciente_id, fecha),
    KEY ix_citas_fecha (fecha),
    -- Supports counting active appointments from a date.
    KEY ix_citas_estado_fecha (estado, fecha)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- What the doctor recorded in a consultation, one per appointment. The patient
-- reads their own through their appointments.
CREATE TABLE consultas (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    cita_id         BIGINT UNSIGNED NOT NULL,
    notas           TEXT            NOT NULL,
    indicaciones    TEXT            NULL,
    creada_en       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actualizada_en  DATETIME        NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_consultas_cita UNIQUE (cita_id),
    CONSTRAINT fk_consultas_cita FOREIGN KEY (cita_id) REFERENCES citas (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Patients waiting for a slot. Reception adds them and removes them when they
-- are booked or no longer need it. One active request per patient.
CREATE TABLE lista_espera (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    paciente_id     BIGINT UNSIGNED NOT NULL,
    especialidad_id BIGINT UNSIGNED NOT NULL,
    doctor_id       BIGINT UNSIGNED NULL,
    nota            VARCHAR(500)    NULL,
    creada_en       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_lista_espera_paciente UNIQUE (paciente_id),
    CONSTRAINT fk_lista_espera_paciente FOREIGN KEY (paciente_id) REFERENCES pacientes (id),
    CONSTRAINT fk_lista_espera_especialidad FOREIGN KEY (especialidad_id) REFERENCES especialidades (id),
    CONSTRAINT fk_lista_espera_doctor FOREIGN KEY (doctor_id) REFERENCES doctores (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Record of who did what (append-only).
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
    KEY ix_auditoria_fecha (creado_en),
    KEY ix_auditoria_usuario (usuario_id, creado_en)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- Medical center configuration (a single row: id = 1).
-- ----------------------------------------------------------------------------
CREATE TABLE centro (
    id                          TINYINT UNSIGNED  NOT NULL,
    nombre                      VARCHAR(150)      NOT NULL,
    duracion_franja_min         SMALLINT UNSIGNED NOT NULL,
    antelacion_minima_min       INT UNSIGNED      NOT NULL,
    dias_max_anticipacion       SMALLINT UNSIGNED NOT NULL,
    horas_limite_cancelacion    SMALLINT UNSIGNED NOT NULL,
    max_citas_pendientes        SMALLINT UNSIGNED NOT NULL,
    zona_horaria                VARCHAR(50)       NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT ck_centro_unico CHECK (id = 1),
    CONSTRAINT ck_centro_franja CHECK (duracion_franja_min BETWEEN 5 AND 240),
    CONSTRAINT ck_centro_dias CHECK (dias_max_anticipacion BETWEEN 1 AND 730),
    CONSTRAINT ck_centro_max_citas CHECK (max_citas_pendientes >= 1)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Opening hours of the center per weekday (1 = Monday ... 7 = Sunday, as ISO).
-- A day may have several shifts (for example morning and afternoon with a
-- lunch break). A day without shifts is a day the center does not open.
-- (dia_semana, desde) is the natural key: two shifts cannot start at the same
-- minute.
CREATE TABLE horario_centro (
    dia_semana  TINYINT UNSIGNED NOT NULL,
    desde       TIME             NOT NULL,
    hasta       TIME             NOT NULL,
    PRIMARY KEY (dia_semana, desde),
    CONSTRAINT ck_horario_centro_dia CHECK (dia_semana BETWEEN 1 AND 7),
    CONSTRAINT ck_horario_centro_tramo CHECK (desde < hasta)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- A doctor's own schedule. A doctor with NO rows works the center schedule;
-- with rows, only the listed days and hours (always inside the center schedule).
CREATE TABLE horario_doctor (
    doctor_id   BIGINT UNSIGNED  NOT NULL,
    dia_semana  TINYINT UNSIGNED NOT NULL,
    desde       TIME             NOT NULL,
    hasta       TIME             NOT NULL,
    PRIMARY KEY (doctor_id, dia_semana, desde),
    CONSTRAINT fk_horario_doctor_doctor FOREIGN KEY (doctor_id) REFERENCES doctores (id),
    CONSTRAINT ck_horario_doctor_dia CHECK (dia_semana BETWEEN 1 AND 7),
    CONSTRAINT ck_horario_doctor_tramo CHECK (desde < hasta)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Days the center does not open (holidays, maintenance...).
CREATE TABLE dias_cerrados (
    fecha   DATE         NOT NULL,
    motivo  VARCHAR(200) NOT NULL,
    PRIMARY KEY (fecha)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
