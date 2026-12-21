# Database schema

SaludXpert uses a relational MySQL/MariaDB schema. The migrations live in
`src/main/resources/db/migration` and are applied by Flyway at startup
(`V1__esquema_base.sql` creates the tables, `V2__datos_iniciales.sql` seeds the
initial data).

- **Target engines:** MySQL 8.x (8.4 LTS recommended) or MariaDB 10.5+.
- **Character set:** `utf8mb4` with `utf8mb4_unicode_ci` (case-insensitive
  comparisons, which is why email uniqueness also ignores letter case).
- **Storage engine:** InnoDB for every table (transactions and foreign keys).

## Migration policy while no real database exists

There is **no real database yet**, so `V1` and `V2` are edited in place instead
of stacking patches (`V3`, `V4`...). To try a change, recreate the databases with
`database/dev/recrear_bases.sql`.

**The day the production database (or any database with data worth keeping) is
created, V1 and V2 are frozen**: Flyway detects any change and refuses to
continue. From that moment every schema change goes in a new migration. See
`docs/backlog.md` for the decisions worth resolving before freezing.

## Conventions

- Table and column names are Spanish domain terms (the code identifiers are
  Spanish too); SQL keywords and comments are English.
- Every table has an `UNSIGNED` numeric key. `usuarios` and the profile tables
  use `BIGINT UNSIGNED`; catalog/small tables use `INT`/`TINYINT` as noted.
- Timestamps are `DATETIME` (`CURRENT_TIMESTAMP` defaults where applicable).
  They are **wall-clock times of the center**, not UTC instants: the center's
  time zone (`centro.zona_horaria`) defines "today" and "now".
- Enumerations that the application also knows as Java enums are stored as
  `ENUM` columns using the Java constant names (e.g. `PENDIENTE`).

## Tables

### `usuarios` - the single identity table

| Column | Type | Notes |
|---|---|---|
| `id` | BIGINT UNSIGNED PK, auto-increment | |
| `correo` | VARCHAR(150) NOT NULL | UNIQUE `uq_usuarios_correo`; case-insensitive by collation |
| `password_hash` | VARCHAR(255) NOT NULL | Argon2id PHC string only (enforced by the domain type) |
| `rol` | ENUM('PACIENTE','DOCTOR','RECEPCIONISTA','ADMIN') NOT NULL | The role lives in the database, never in the email |
| `activo` | TINYINT(1) NOT NULL DEFAULT 1 | Accounts are deactivated, never deleted |
| `debe_cambiar_password` | TINYINT(1) NOT NULL DEFAULT 0 | Temporary-password flag, enforced server-side |
| `intentos_fallidos` | SMALLINT UNSIGNED NOT NULL DEFAULT 0 | Reset on successful login |
| `bloqueado_hasta` | DATETIME NULL | Account lock expiration |
| `ultimo_acceso` | DATETIME NULL | Last successful login |
| `creado_en` | DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP | |

Index: `ix_usuarios_rol_activo (rol, activo)` for counting active accounts per role.

### `especialidades` - medical specialty catalog

| Column | Type | Notes |
|---|---|---|
| `id` | INT UNSIGNED PK, auto-increment | |
| `nombre` | VARCHAR(100) NOT NULL | UNIQUE `uq_especialidades_nombre` |
| `descripcion` | VARCHAR(500) NULL | Optional |

### `pacientes` - patient profile (1:1 with `usuarios`)

| Column | Type | Notes |
|---|---|---|
| `id` | BIGINT UNSIGNED PK | |
| `usuario_id` | BIGINT UNSIGNED NOT NULL | UNIQUE; FK `fk_pacientes_usuario` -> `usuarios(id)` |
| `nombre`, `apellido` | VARCHAR(100) NOT NULL | |
| `cedula` | VARCHAR(11) NOT NULL | UNIQUE; CHECK 11 digits |
| `telefono` | VARCHAR(20) NOT NULL | CHECK 10 digits |
| `genero` | ENUM('FEMENINO','MASCULINO') NOT NULL | |
| `fecha_nacimiento` | DATE NOT NULL | Required for patients |
| `estatura_cm` | SMALLINT UNSIGNED NULL | CHECK 30-260 |
| `peso_lb` | DECIMAL(6,2) NULL | Pounds; CHECK 1-700 |
| `tipo_sangre` | VARCHAR(3) NULL | CHECK one of A+/-, B+/-, AB+/-, O+/- |
| `nombre_seguro`, `direccion` | VARCHAR(100) / VARCHAR(255) NULL | |
| `enfermedades`, `antecedentes` | TEXT NULL | Self-declared health data |
| `registrado_en` | DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP | |

Index: `ix_pacientes_nombre (apellido, nombre)` for the default listing order.

### `doctores` - doctor profile (1:1 with `usuarios`)

| Column | Type | Notes |
|---|---|---|
| `id` | BIGINT UNSIGNED PK | |
| `usuario_id` | BIGINT UNSIGNED NOT NULL | UNIQUE; FK -> `usuarios(id)` |
| `nombre`, `apellidos` | VARCHAR(100) NOT NULL | |
| `cedula` | VARCHAR(11) NOT NULL | UNIQUE; CHECK 11 digits |
| `telefono` | VARCHAR(20) NOT NULL | CHECK 10 digits |
| `genero` | ENUM('FEMENINO','MASCULINO') NOT NULL | |
| `fecha_nacimiento` | DATE NULL | Optional; CHECK >= 1900-01-01 |
| `especialidad_id` | INT UNSIGNED NOT NULL | FK -> `especialidades(id)` |
| `registrado_en` | DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP | |

The 18-120 year range is validated by the application because MySQL `CHECK`
constraints cannot call `CURDATE()`.

### `recepcionistas` - receptionist profile (1:1 with `usuarios`)

Same shape as `doctores` without `especialidad_id`.

### `citas` - appointments

| Column | Type | Notes |
|---|---|---|
| `id` | BIGINT UNSIGNED PK | |
| `paciente_id` | BIGINT UNSIGNED NOT NULL | FK -> `pacientes(id)` |
| `doctor_id` | BIGINT UNSIGNED NOT NULL | FK -> `doctores(id)` |
| `fecha` | DATE NOT NULL | |
| `hora` | TIME NOT NULL | Slot start, on the center's slot grid |
| `motivo` | VARCHAR(500) NOT NULL | |
| `estado` | ENUM('PENDIENTE','EN_CURSO','FINALIZADA','CANCELADA') NOT NULL DEFAULT 'PENDIENTE' | |
| `motivo_cancelacion` | VARCHAR(500) NULL | CHECK: only allowed when `estado = 'CANCELADA'` |
| `creada_en` | DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP | |
| `slot_ocupado` | TINYINT generated STORED | `IF(estado = 'CANCELADA', NULL, 1)` |

**Anti-double-booking invariant.** `slot_ocupado` is `1` while the appointment
is not cancelled and `NULL` once it is. Because `NULL` does not participate in
`UNIQUE` constraints, the uniques `(doctor_id, fecha, hora, slot_ocupado)` and
`(paciente_id, fecha, hora, slot_ocupado)` allow a cancelled slot to be booked
again while making it impossible to book an active slot twice. The application
never writes this column; the database computes it.

Indexes: `ix_citas_doctor_fecha (doctor_id, fecha)`,
`ix_citas_paciente_fecha (paciente_id, fecha)`, `ix_citas_fecha (fecha)`,
`ix_citas_estado_fecha (estado, fecha)`.

### `consultas` - consultation notes (one per appointment)

| Column | Type | Notes |
|---|---|---|
| `id` | BIGINT UNSIGNED PK | |
| `cita_id` | BIGINT UNSIGNED NOT NULL | UNIQUE `uq_consultas_cita`; FK -> `citas(id)` |
| `notas` | TEXT NOT NULL | What the doctor found and did |
| `indicaciones` | TEXT NULL | Prescription or instructions |
| `creada_en` | DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP | |
| `actualizada_en` | DATETIME NULL | Set when the doctor corrects the text |

The doctor writes it while the appointment is `EN_CURSO`; the patient reads it
through their own appointments.

### `lista_espera` - patients waiting for a slot

| Column | Type | Notes |
|---|---|---|
| `id` | BIGINT UNSIGNED PK | |
| `paciente_id` | BIGINT UNSIGNED NOT NULL | UNIQUE `uq_lista_espera_paciente` (one active request); FK -> `pacientes(id)` |
| `especialidad_id` | BIGINT UNSIGNED NOT NULL | FK -> `especialidades(id)` |
| `doctor_id` | BIGINT UNSIGNED NULL | Preferred doctor; FK -> `doctores(id)` |
| `nota` | VARCHAR(500) NULL | Short note for the staff |
| `creada_en` | DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP | Arrival order |

Reception adds and removes the entries; a full "slot freed" notification is not
implemented, reception sees the queue and books from it.

### `auditoria` - append-only audit trail

| Column | Type | Notes |
|---|---|---|
| `id` | BIGINT UNSIGNED PK | |
| `usuario_id` | BIGINT UNSIGNED NULL | FK -> `usuarios(id)` ON DELETE SET NULL |
| `accion` | VARCHAR(50) NOT NULL | Java enum name (`AccionAuditoria`) |
| `entidad` | VARCHAR(50) NOT NULL | Affected table or concept |
| `entidad_id` | BIGINT UNSIGNED NULL | |
| `detalle` | VARCHAR(500) NULL | Never contains passwords or health data |
| `creado_en` | DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP | |

Indexes: `(entidad, entidad_id)`, `(creado_en)`, `(usuario_id, creado_en)`.

### `centro` - center configuration (exactly one row)

| Column | Type | Notes |
|---|---|---|
| `id` | TINYINT UNSIGNED PK | CHECK `id = 1` |
| `nombre` | VARCHAR(150) NOT NULL | |
| `duracion_franja_min` | SMALLINT UNSIGNED NOT NULL | CHECK 5-240 |
| `antelacion_minima_min` | INT UNSIGNED NOT NULL | Minutes |
| `dias_max_anticipacion` | SMALLINT UNSIGNED NOT NULL | CHECK 1-730 |
| `horas_limite_cancelacion` | SMALLINT UNSIGNED NOT NULL | Hours |
| `max_citas_pendientes` | SMALLINT UNSIGNED NOT NULL | CHECK >= 1 |
| `zona_horaria` | VARCHAR(50) NOT NULL | IANA id, e.g. `America/Santo_Domingo` |

### `horario_centro` - weekly opening hours

| Column | Type | Notes |
|---|---|---|
| `dia_semana` | TINYINT UNSIGNED | 1 = Monday ... 7 = Sunday (ISO); CHECK 1-7 |
| `desde`, `hasta` | TIME NOT NULL | CHECK `desde < hasta` |

Primary key `(dia_semana, desde)`: two shifts cannot start at the same minute.
A day may have several shifts; a day without shifts is a closed day.

### `horario_doctor` - per-doctor schedule (optional)

| Column | Type | Notes |
|---|---|---|
| `doctor_id` | BIGINT UNSIGNED | FK -> `doctores(id)` |
| `dia_semana` | TINYINT UNSIGNED | CHECK 1-7 |
| `desde`, `hasta` | TIME NOT NULL | CHECK `desde < hasta` |

Primary key `(doctor_id, dia_semana, desde)`. A doctor with **no rows** works
the center schedule; with rows, only the listed days and hours, always inside
the center schedule.

### `dias_cerrados` - days the center does not open

| Column | Type | Notes |
|---|---|---|
| `fecha` | DATE PK | |
| `motivo` | VARCHAR(200) NOT NULL | |

## Relationship diagram

```mermaid
erDiagram
    usuarios ||--o| pacientes : "profile"
    usuarios ||--o| doctores : "profile"
    usuarios ||--o| recepcionistas : "profile"
    especialidades ||--o{ doctores : "has"
    pacientes ||--o{ citas : "books"
    doctores ||--o{ citas : "attends"
    citas ||--o| consultas : "has notes"
    pacientes ||--o{ lista_espera : "waits in"
    especialidades ||--o{ lista_espera : "wanted for"
    doctores ||--o{ lista_espera : "preferred in"
    doctores ||--o{ horario_doctor : "own schedule"
    usuarios ||--o{ auditoria : "performs"
```

## The schedule is center data, not code

Each medical center configures the following (the administrator edits it from the application):

| Setting | Where | Seeded value |
|---|---|---|
| Appointment length | `centro.duracion_franja_min` | 30 minutes |
| Minimum lead time to book | `centro.antelacion_minima_min` | 60 minutes |
| Maximum days ahead | `centro.dias_max_anticipacion` | 90 days |
| Hours before an appointment when a patient can still cancel or move it | `centro.horas_limite_cancelacion` | 2 hours |
| Pending appointments a patient may hold | `centro.max_citas_pendientes` | 3 |
| Time zone (defines "today" and "now") | `centro.zona_horaria` | America/Santo_Domingo |
| Opening hours per weekday (several shifts per day) | `horario_centro` | Mon-Fri 8:00-17:00, Sat 8:00-12:00 |
| Closed days (holidays, maintenance) | `dias_cerrados` | none |
| A doctor's own schedule | `horario_doctor` | none (uses the center schedule) |

Slots are generated from the start of each shift, every `duracion_franja_min`
minutes, and an appointment is only offered if it fits entirely before the end
of the shift. The logic lives in `Disponibilidad.java` (a pure function with
extensive edge-case tests).

The seeded values are a reasonable starting point, not an official schedule.

## Other invariants

- `usuarios.correo` is unique (case-insensitively); `cedula` is unique per
  profile table; cedula (11 digits) and phone (10 digits) formats are enforced
  by the database as well as by the application.
- Accounts are never deleted: they are deactivated (`activo = 0`).
- `centro` always has exactly one row (`id = 1`).
- `motivo_cancelacion` can only be set on cancelled appointments.

## Known limitations

- **Cedula uniqueness is per profile table**: the same person could exist as
  both a patient and a doctor with the same cedula. Accepted; a shared person
  table would be a larger redesign.
- **Date/time values are center-local wall-clock times**; there is no UTC
  conversion. All scheduling logic uses `centro.zona_horaria`.
- **Staff birth date range (18-120)** is application-side (see above).
- **No overlap constraint on schedule shifts**: the application validates
  overlaps; the database only rejects exact duplicate shifts.

## Decisions pending before freezing (see `docs/backlog.md`)

- Which identity document a patient may use (today: 11-digit cedula only, which
  excludes minors and foreigners).
- Whether appointments store their own duration (allows per-specialty lengths
  and changing the slot length with pending appointments).
- Whether to add consultation notes, doctor absences, a "no-show" state and
  notifications/reminders (each implies new tables).
- Review indexes with realistic test data.
