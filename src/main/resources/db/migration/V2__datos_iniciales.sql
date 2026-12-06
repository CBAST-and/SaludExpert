-- V2: datos de partida. Todo esto lo puede cambiar el administrador desde la aplicacion
-- (configuracion del centro, horario, especialidades). Son valores razonables para empezar,
-- no un catalogo ni un horario oficial.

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

-- Franjas de 30 minutos; hay que pedir la cita con al menos 1 hora de antelacion y hasta 90 dias
-- antes; un paciente puede cancelar hasta 2 horas antes y tener 3 citas pendientes a la vez.
INSERT INTO centro (id, nombre, duracion_franja_min, antelacion_minima_min, dias_max_anticipacion,
                    horas_limite_cancelacion, max_citas_pendientes, zona_horaria)
VALUES (1, 'Centro médico', 30, 60, 90, 2, 3, 'America/Santo_Domingo');

-- Lunes a viernes de 8:00 a 17:00 y sabados de 8:00 a 12:00. Los domingos no se atiende.
INSERT INTO horario_centro (dia_semana, desde, hasta) VALUES
    (1, '08:00:00', '17:00:00'),
    (2, '08:00:00', '17:00:00'),
    (3, '08:00:00', '17:00:00'),
    (4, '08:00:00', '17:00:00'),
    (5, '08:00:00', '17:00:00'),
    (6, '08:00:00', '12:00:00');
