-- V2: starting data. The administrator can change all of it from the application
-- (center configuration, schedule, specialties). These are reasonable starting values,
-- not an official catalog or schedule.

INSERT INTO especialidades (nombre) VALUES
    ('Medicina general'),
    ('Pediatría'),
    ('Ginecología y obstetricia'),
    ('Cardiología'),
    ('Dermatología'),
    ('Traumatología y ortopedia'),
    ('Oftalmología'),
    ('Neurología'),
    ('Psiquiatría'),
    ('Odontología');

-- 30-minute slots; appointments must be requested at least 1 hour in advance and up to
-- 90 days ahead; a patient can cancel up to 2 hours before and hold 3 pending appointments.
INSERT INTO centro (id, nombre, duracion_franja_min, antelacion_minima_min, dias_max_anticipacion,
                    horas_limite_cancelacion, max_citas_pendientes, zona_horaria)
VALUES (1, 'Centro médico', 30, 60, 90, 2, 3, 'America/Santo_Domingo');

-- Monday to Friday 8:00-17:00 and Saturday 8:00-12:00. Closed on Sundays.
INSERT INTO horario_centro (dia_semana, desde, hasta) VALUES
    (1, '08:00:00', '17:00:00'),
    (2, '08:00:00', '17:00:00'),
    (3, '08:00:00', '17:00:00'),
    (4, '08:00:00', '17:00:00'),
    (5, '08:00:00', '17:00:00'),
    (6, '08:00:00', '12:00:00');
