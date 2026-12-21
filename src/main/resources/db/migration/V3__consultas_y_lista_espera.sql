-- Consultation notes and the waiting list.
-- V1 is frozen: a database with data already exists, so new tables go here.
-- IF NOT EXISTS lets this migration be re-run after a Flyway repair (MySQL and
-- TiDB do not roll DDL back, so a failed run can leave the first table created).

-- What the doctor recorded in a consultation, one per appointment. The patient
-- reads their own through their appointments.
CREATE TABLE IF NOT EXISTS consultas (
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
CREATE TABLE IF NOT EXISTS lista_espera (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    paciente_id     BIGINT UNSIGNED NOT NULL,
    especialidad_id INT UNSIGNED    NOT NULL,
    doctor_id       BIGINT UNSIGNED NULL,
    nota            VARCHAR(500)    NULL,
    creada_en       DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT uq_lista_espera_paciente UNIQUE (paciente_id),
    CONSTRAINT fk_lista_espera_paciente FOREIGN KEY (paciente_id) REFERENCES pacientes (id),
    CONSTRAINT fk_lista_espera_especialidad FOREIGN KEY (especialidad_id) REFERENCES especialidades (id),
    CONSTRAINT fk_lista_espera_doctor FOREIGN KEY (doctor_id) REFERENCES doctores (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
