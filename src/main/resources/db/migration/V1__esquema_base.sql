-- ============================================================================
-- V1: esquema base de SaludXpert v2
-- Compatible con MySQL 8 y MariaDB 10.5 o superior.
--
-- MIENTRAS NO EXISTA UNA BASE DE DATOS REAL, este archivo y V2 se editan directamente.
-- El dia que se cree la base de produccion, se CONGELAN (Flyway detecta si cambian) y
-- cualquier cambio posterior va en una migracion nueva (V3, V4...). Ver docs/esquema.md.
--
--  * Una sola tabla de identidad (usuarios) con rol; los perfiles cuelgan de ella.
--  * Las citas se identifican por id y la base impide reservas duplicadas del mismo
--    doctor o del mismo paciente en una misma franja.
--  * El horario del centro, sus dias cerrados y la disponibilidad de cada doctor son datos,
--    no constantes del codigo: cada centro medico configura los suyos.
--  * Nada se borra: las cuentas se desactivan (activo = 0).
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
    CONSTRAINT uq_usuarios_correo UNIQUE (correo)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE especialidades (
    id           INT UNSIGNED  NOT NULL AUTO_INCREMENT,
    nombre       VARCHAR(100)  NOT NULL,
    descripcion  VARCHAR(500)  NULL,
    PRIMARY KEY (id),
    CONSTRAINT uq_especialidades_nombre UNIQUE (nombre)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- estatura en centimetros, peso en libras, cedula de 11 digitos y telefono de 10 (sin guiones).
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
    CONSTRAINT ck_pacientes_telefono CHECK (telefono REGEXP '^[0-9]{10}$')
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
    CONSTRAINT fk_doctores_especialidad FOREIGN KEY (especialidad_id) REFERENCES especialidades (id),
    CONSTRAINT ck_doctores_cedula CHECK (cedula REGEXP '^[0-9]{11}$'),
    CONSTRAINT ck_doctores_telefono CHECK (telefono REGEXP '^[0-9]{10}$')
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
    CONSTRAINT fk_recepcionistas_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id),
    CONSTRAINT ck_recepcionistas_cedula CHECK (cedula REGEXP '^[0-9]{11}$'),
    CONSTRAINT ck_recepcionistas_telefono CHECK (telefono REGEXP '^[0-9]{10}$')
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
    KEY ix_citas_paciente_fecha (paciente_id, fecha),
    KEY ix_citas_fecha (fecha)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Registro de quien hace que (solo se agregan lineas).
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

-- ----------------------------------------------------------------------------
-- Configuracion del centro medico (una sola fila: id = 1).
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

-- Horario de atencion del centro por dia de la semana (1 = lunes ... 7 = domingo, como ISO).
-- Un dia puede tener varios tramos (por ejemplo, manana y tarde con descanso al mediodia).
-- Un dia sin tramos es un dia en que el centro no atiende.
CREATE TABLE horario_centro (
    id          INT UNSIGNED     NOT NULL AUTO_INCREMENT,
    dia_semana  TINYINT UNSIGNED NOT NULL,
    desde       TIME             NOT NULL,
    hasta       TIME             NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT ck_horario_centro_dia CHECK (dia_semana BETWEEN 1 AND 7),
    CONSTRAINT ck_horario_centro_tramo CHECK (desde < hasta),
    KEY ix_horario_centro_dia (dia_semana)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Horario propio de un doctor. Si un doctor no tiene NINGUNA fila, atiende en el horario del centro.
-- Si tiene filas, solo atiende los dias y horas indicados (siempre dentro del horario del centro).
CREATE TABLE horario_doctor (
    id          INT UNSIGNED     NOT NULL AUTO_INCREMENT,
    doctor_id   BIGINT UNSIGNED  NOT NULL,
    dia_semana  TINYINT UNSIGNED NOT NULL,
    desde       TIME             NOT NULL,
    hasta       TIME             NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_horario_doctor_doctor FOREIGN KEY (doctor_id) REFERENCES doctores (id),
    CONSTRAINT ck_horario_doctor_dia CHECK (dia_semana BETWEEN 1 AND 7),
    CONSTRAINT ck_horario_doctor_tramo CHECK (desde < hasta),
    KEY ix_horario_doctor (doctor_id, dia_semana)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Dias en que el centro no atiende (feriados, cierres por mantenimiento...).
CREATE TABLE dias_cerrados (
    fecha   DATE         NOT NULL,
    motivo  VARCHAR(200) NOT NULL,
    PRIMARY KEY (fecha)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
