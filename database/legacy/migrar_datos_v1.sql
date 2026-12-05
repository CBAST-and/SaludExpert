-- ============================================================================
-- MIGRACION DE DATOS: SaludXpert v1  ->  v2
-- ----------------------------------------------------------------------------
-- OPCIONAL: solo si tienes datos reales en la base antigua que quieres conservar.
--
-- Antes de ejecutarlo:
--   1. Haz un respaldo:  mysqldump -u root -p SaludXpertTest > respaldo_v1.sql
--   2. Crea el esquema nuevo ejecutando la aplicacion v2 una vez (migraciones V1 a V3)
--      con: mvn compile exec:java@migrate   contra una base vacia llamada `saludxpert`.
--   3. Ambas bases deben estar en el mismo servidor MySQL.
--   4. Si tus bases se llaman distinto, reemplaza SaludXpertTest (origen)
--      y saludxpert (destino) en este archivo.
--
-- Que hace:
--   * Conserva los hashes BCrypt: nadie tiene que cambiar su contraseña,
--     salvo las recepcionistas, cuya contraseña inicial era su telefono.
--   * Une pacientes, doctores, recepcionistas y administradores en `usuarios`.
--   * Las citas se enlazan por correo (id antiguo -> id nuevo).
--   * Cedula (11 digitos) y telefono (10 digitos) se guardan sin guiones ni espacios.
--     El peso de la v1 se copia tal cual a peso_lb: se asume que estaba en libras.
--   * Lo que no se puede migrar con seguridad se OMITE y se cuenta en el
--     informe final (hash que no es BCrypt, cedula o telefono con otra longitud, pacientes sin fecha de nacimiento,
--     doctores sin especialidad, citas con hora o fecha ilegible, y citas que
--     chocan en la misma franja).
--   * Si dos personas tienen la misma cedula, el script se detiene con un error
--     de clave duplicada: corrige el dato en la base antigua y vuelve a intentar.
-- ============================================================================

USE saludxpert;
SET NAMES utf8mb4;
START TRANSACTION;

-- 1. Especialidades -----------------------------------------------------------
INSERT IGNORE INTO especialidades (nombre, descripcion)
SELECT TRIM(s.nombre), MAX(s.descripcion)
FROM SaludXpertTest.especialidades s
WHERE TRIM(s.nombre) <> ''
GROUP BY TRIM(s.nombre);

INSERT IGNORE INTO especialidades (nombre)
SELECT DISTINCT TRIM(d.especialidad)
FROM SaludXpertTest.doctores d
WHERE d.especialidad IS NOT NULL AND TRIM(d.especialidad) <> '';

-- 2. Cuentas (usuarios) --------------------------------------------------------
INSERT INTO usuarios (correo, password_hash, rol)
SELECT p.correo, p.`contraseña`, 'PACIENTE'
FROM SaludXpertTest.Paciente p
JOIN (SELECT MIN(id_paciente) AS id FROM SaludXpertTest.Paciente GROUP BY LOWER(correo)) f ON f.id = p.id_paciente
WHERE p.correo IS NOT NULL AND p.`contraseña` LIKE '$2%'
  AND p.fecha_de_nacimiento IS NOT NULL AND REGEXP_REPLACE(COALESCE(p.cedula, ''), '[^0-9]', '') REGEXP '^[0-9]{11}$' AND REGEXP_REPLACE(COALESCE(p.numero_telefono, ''), '[^0-9]', '') REGEXP '^[0-9]{10}$'
  AND NOT EXISTS (SELECT 1 FROM usuarios u WHERE u.correo = p.correo COLLATE utf8mb4_unicode_ci);

INSERT INTO usuarios (correo, password_hash, rol)
SELECT d.correo, d.`contraseña`, 'DOCTOR'
FROM SaludXpertTest.doctores d
JOIN (SELECT MIN(id_doctor) AS id FROM SaludXpertTest.doctores GROUP BY LOWER(correo)) f ON f.id = d.id_doctor
JOIN especialidades e ON e.nombre = TRIM(d.especialidad) COLLATE utf8mb4_unicode_ci
WHERE d.correo IS NOT NULL AND d.`contraseña` LIKE '$2%' AND REGEXP_REPLACE(COALESCE(d.Cedula, ''), '[^0-9]', '') REGEXP '^[0-9]{11}$' AND REGEXP_REPLACE(COALESCE(d.telefono, ''), '[^0-9]', '') REGEXP '^[0-9]{10}$'
  AND NOT EXISTS (SELECT 1 FROM usuarios u WHERE u.correo = d.correo COLLATE utf8mb4_unicode_ci);

-- La contraseña inicial de las recepcionistas era su telefono: se obliga a cambiarla.
INSERT INTO usuarios (correo, password_hash, rol, debe_cambiar_password)
SELECT r.correo, r.`contraseña`, 'RECEPCIONISTA', 1
FROM SaludXpertTest.recepcionista r
JOIN (SELECT MIN(id_recepcionista) AS id FROM SaludXpertTest.recepcionista GROUP BY LOWER(correo)) f ON f.id = r.id_recepcionista
WHERE r.correo IS NOT NULL AND r.`contraseña` LIKE '$2%' AND REGEXP_REPLACE(COALESCE(r.Cedula, ''), '[^0-9]', '') REGEXP '^[0-9]{11}$' AND REGEXP_REPLACE(COALESCE(r.telefono, ''), '[^0-9]', '') REGEXP '^[0-9]{10}$'
  AND NOT EXISTS (SELECT 1 FROM usuarios u WHERE u.correo = r.correo COLLATE utf8mb4_unicode_ci);

-- En la v1 el administrador era quien tuviera un correo @admin.saludxpert.com en `users`.
INSERT INTO usuarios (correo, password_hash, rol)
SELECT u.correo, MIN(u.`contraseña`), 'ADMIN'
FROM SaludXpertTest.users u
WHERE LOWER(u.correo) LIKE '%@admin.saludxpert.com' AND u.`contraseña` LIKE '$2%'
  AND NOT EXISTS (SELECT 1 FROM usuarios x WHERE x.correo = u.correo COLLATE utf8mb4_unicode_ci)
GROUP BY u.correo;

-- 3. Perfiles ------------------------------------------------------------------
INSERT INTO pacientes (usuario_id, nombre, apellido, cedula, telefono, genero, fecha_nacimiento,
                       estatura_cm, peso_lb, tipo_sangre, nombre_seguro, direccion, enfermedades, antecedentes)
SELECT u.id, p.nombre, p.apellido, REGEXP_REPLACE(COALESCE(p.cedula, ''), '[^0-9]', ''), REGEXP_REPLACE(COALESCE(p.numero_telefono, ''), '[^0-9]', ''),
       CASE WHEN LOWER(p.genero) LIKE 'f%' THEN 'FEMENINO' ELSE 'MASCULINO' END,
       p.fecha_de_nacimiento,
       CASE WHEN p.estatura BETWEEN 30 AND 260 THEN ROUND(p.estatura) END,
       CASE WHEN p.peso BETWEEN 1 AND 700 THEN p.peso END,
       CASE WHEN p.tipo_sangre IN ('A+', 'A-', 'B+', 'B-', 'AB+', 'AB-', 'O+', 'O-') THEN p.tipo_sangre END,
       NULLIF(TRIM(p.nombre_seguro), ''), NULLIF(TRIM(p.direccion), ''),
       NULLIF(TRIM(p.enfermedades), ''), NULLIF(TRIM(p.antecedentes_medicos), '')
FROM SaludXpertTest.Paciente p
JOIN (SELECT MIN(id_paciente) AS id FROM SaludXpertTest.Paciente GROUP BY LOWER(correo)) f ON f.id = p.id_paciente
JOIN usuarios u ON u.correo = p.correo COLLATE utf8mb4_unicode_ci AND u.rol = 'PACIENTE'
WHERE p.fecha_de_nacimiento IS NOT NULL AND REGEXP_REPLACE(COALESCE(p.cedula, ''), '[^0-9]', '') REGEXP '^[0-9]{11}$' AND REGEXP_REPLACE(COALESCE(p.numero_telefono, ''), '[^0-9]', '') REGEXP '^[0-9]{10}$'
  AND NOT EXISTS (SELECT 1 FROM pacientes x WHERE x.usuario_id = u.id);

INSERT INTO doctores (usuario_id, nombre, apellidos, cedula, telefono, genero, edad, especialidad_id)
SELECT u.id, d.nombre, d.apellidos, REGEXP_REPLACE(COALESCE(d.Cedula, ''), '[^0-9]', ''), REGEXP_REPLACE(COALESCE(d.telefono, ''), '[^0-9]', ''),
       CASE WHEN LOWER(d.Genero) LIKE 'f%' THEN 'FEMENINO' ELSE 'MASCULINO' END,
       CASE WHEN d.Edad BETWEEN 18 AND 120 THEN d.Edad END,
       e.id
FROM SaludXpertTest.doctores d
JOIN (SELECT MIN(id_doctor) AS id FROM SaludXpertTest.doctores GROUP BY LOWER(correo)) f ON f.id = d.id_doctor
JOIN usuarios u ON u.correo = d.correo COLLATE utf8mb4_unicode_ci AND u.rol = 'DOCTOR'
JOIN especialidades e ON e.nombre = TRIM(d.especialidad) COLLATE utf8mb4_unicode_ci
WHERE REGEXP_REPLACE(COALESCE(d.Cedula, ''), '[^0-9]', '') REGEXP '^[0-9]{11}$' AND REGEXP_REPLACE(COALESCE(d.telefono, ''), '[^0-9]', '') REGEXP '^[0-9]{10}$'
  AND NOT EXISTS (SELECT 1 FROM doctores x WHERE x.usuario_id = u.id);

INSERT INTO recepcionistas (usuario_id, nombre, apellidos, cedula, telefono, genero, edad)
SELECT u.id, r.nombre, r.apellidos, REGEXP_REPLACE(COALESCE(r.Cedula, ''), '[^0-9]', ''), REGEXP_REPLACE(COALESCE(r.telefono, ''), '[^0-9]', ''),
       CASE WHEN LOWER(r.genero) LIKE 'f%' THEN 'FEMENINO' ELSE 'MASCULINO' END,
       CASE WHEN r.Edad BETWEEN 18 AND 120 THEN r.Edad END
FROM SaludXpertTest.recepcionista r
JOIN (SELECT MIN(id_recepcionista) AS id FROM SaludXpertTest.recepcionista GROUP BY LOWER(correo)) f ON f.id = r.id_recepcionista
JOIN usuarios u ON u.correo = r.correo COLLATE utf8mb4_unicode_ci AND u.rol = 'RECEPCIONISTA'
WHERE REGEXP_REPLACE(COALESCE(r.Cedula, ''), '[^0-9]', '') REGEXP '^[0-9]{11}$' AND REGEXP_REPLACE(COALESCE(r.telefono, ''), '[^0-9]', '') REGEXP '^[0-9]{10}$'
  AND NOT EXISTS (SELECT 1 FROM recepcionistas x WHERE x.usuario_id = u.id);

-- 4. Citas -----------------------------------------------------------------------
-- IGNORE omite las que chocan en la misma franja. NOT EXISTS hace el script repetible
-- (las canceladas no cuentan para la restriccion unica y se duplicarian si no).
-- Horas de la v1: "7:30AM", "12:00PM". Se aceptan tambien "7:30 AM" y "19:30".
INSERT IGNORE INTO citas (paciente_id, doctor_id, fecha, hora, motivo, estado)
SELECT t.paciente_id, t.doctor_id, t.fecha, t.hora, t.motivo, t.estado
FROM (
    SELECT np.id AS paciente_id, nd.id AS doctor_id, c.fecha_cita_agendada AS fecha,
           COALESCE(STR_TO_DATE(TRIM(c.hora), '%h:%i%p'), STR_TO_DATE(TRIM(c.hora), '%h:%i %p'), STR_TO_DATE(TRIM(c.hora), '%H:%i')) AS hora,
           COALESCE(NULLIF(TRIM(c.motivo_consulta), ''), 'Sin motivo registrado') AS motivo,
           CASE LOWER(TRIM(c.estado))
                WHEN 'en curso'   THEN 'EN_CURSO'
                WHEN 'finalizado' THEN 'FINALIZADA'
                WHEN 'finalizada' THEN 'FINALIZADA'
                WHEN 'cancelada'  THEN 'CANCELADA'
                WHEN 'cancelado'  THEN 'CANCELADA'
                ELSE 'PENDIENTE' END AS estado
    FROM SaludXpertTest.Citas c
    JOIN SaludXpertTest.Paciente lp ON lp.id_paciente = c.id_paciente
    JOIN usuarios up ON up.correo = lp.correo COLLATE utf8mb4_unicode_ci AND up.rol = 'PACIENTE'
    JOIN pacientes np ON np.usuario_id = up.id
    JOIN SaludXpertTest.doctores ld ON ld.id_doctor = c.id_doctor
    JOIN usuarios ud ON ud.correo = ld.correo COLLATE utf8mb4_unicode_ci AND ud.rol = 'DOCTOR'
    JOIN doctores nd ON nd.usuario_id = ud.id
) t
WHERE t.fecha IS NOT NULL AND t.hora IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM citas x
                  WHERE x.paciente_id = t.paciente_id AND x.doctor_id = t.doctor_id
                    AND x.fecha = t.fecha AND x.hora = t.hora);

COMMIT;

-- 5. Informe: origen frente a destino. Las diferencias son filas omitidas. -----
SELECT 'pacientes' AS tabla, (SELECT COUNT(*) FROM SaludXpertTest.Paciente) AS origen, (SELECT COUNT(*) FROM pacientes) AS destino
UNION ALL SELECT 'doctores', (SELECT COUNT(*) FROM SaludXpertTest.doctores), (SELECT COUNT(*) FROM doctores)
UNION ALL SELECT 'recepcionistas', (SELECT COUNT(*) FROM SaludXpertTest.recepcionista), (SELECT COUNT(*) FROM recepcionistas)
UNION ALL SELECT 'administradores', (SELECT COUNT(*) FROM SaludXpertTest.users WHERE LOWER(correo) LIKE '%@admin.saludxpert.com'), (SELECT COUNT(*) FROM usuarios WHERE rol = 'ADMIN')
UNION ALL SELECT 'citas', (SELECT COUNT(*) FROM SaludXpertTest.Citas), (SELECT COUNT(*) FROM citas);
