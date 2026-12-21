# SaludXpert v2: project status

Handoff document. Cutoff date: December 21, 2026. Read it before touching anything.

## 1. What this is and where it lives

- Staged reconstruction of SaludXpert (medical appointment management, desktop) from v1
  (Java Swing + NetBeans).
- Repository: `github.com/CBAST-and/SaludExpert`. Working branch: `refactor/v2`. The
  original v1 is intact at tag `v1-legacy`.
- This repository is a fork. The upstream/original project is
  `github.com/Jsebathebest/SaludExpert`; the fork's own remote is `CBAST-and/SaludExpert`.
- Stack: Java 21, JavaFX 21 (screens in code, CSS with the original colors), Maven,
  MySQL 8 / MariaDB 10.5+, HikariCP, Flyway, Argon2id (Bouncy Castle), JUnit 5.
- The developer works on Windows with VS Code and PowerShell. A **development database
  now exists** (remote TiDB/MySQL, configured outside Git) and is at schema version V3;
  there is still no local test database in the agent environment (see section 7).

## 2. One-line summary

Data layer, security, business rules and services: **finished and tested**. Interface
(Stage 6): the shell and the screens of the four roles (patient, doctor, reception,
administrator) are **written and compile, with view-model tests**; they have **not been
visually verified or walked end to end against a database** yet. Stage 9 features
(consultation notes, rescheduling screens, reports, waiting list, PDF export) are
written and covered by view-model tests; their database-backed tests have not run here.

| Stage | Content | Status |
|---|---|---|
| 0 and 1 | Fork, design baseline, Maven, JavaFX, design tokens | Done |
| 2 | Schema, Flyway migrations, configuration, connection pool | Done |
| 3 | Typed domain and repositories | Done |
| 4 | Authentication, role permissions, session, auditing, first administrator | Done |
| 5 | Appointments and configurable center schedule; Argon2id | Done |
| 5b | Directory, patient search, specialties, staff, profile, doctor cancels | Done |
| 6 | Interface | **In progress** (first increment, see section 5) |
| 7 | Quality: CI, SpotBugs/Checkstyle, coverage, dependency scanning, UI tests | **In progress**: static analysis, coverage, CI and dependency scanning done; TestFX deferred (`docs/backlog.md`) |
| 8 | Packaging: `jlink` + `jpackage`, installer, versioning | **In progress**: app image with its own runtime done; MSI installer pending WiX |
| 9 | New features (reminders, consultation notes, reports...) | **In progress**: notes, rescheduling, reports, waiting list and PDF export done; reminders pending |

## 3. Architecture and modules

Root package `com.saludxpert` (110 production classes). Dependencies always point
downwards: the interface only knows `servicios`; services know `dominio`, `datos` and
`seguridad`; only `datos` and `db` know SQL.

| Package | Purpose | Key classes |
|---|---|---|
| `config` | Layered configuration (defaults, `~/.saludxpert/`, `config/application.local.properties`, `SALUDXPERT_CONFIG`, `SALUDXPERT_DB_*` environment variables) | `AppConfig`, `DatabaseConfig` |
| `db` | Pool (`Database`), safe JDBC with transactions and typed errors (`Jdbc`, `ClaveDuplicadaException`), migrations | `Database`, `Jdbc`, `Migrations` (the only class that knows Flyway) |
| `dominio` | Entities, enums and value objects validated on construction; no database dependency | `Correo`, `Cedula`, `Telefono`, `PasswordHash`, `NuevoPaciente`, `ConfiguracionCentro`, `TramoHorario`, `Disponibilidad` (pure slot computation), `EstadoCita` |
| `datos` | Repositories: the only layer that writes SQL (always parameterized) | `Usuario`, `Paciente`, `Doctor`, `Recepcionista`, `Especialidad`, `Cita`, `Centro`, `HorarioDoctor`, `Auditoria` + `Repositorio` |
| `seguridad` | Argon2id, password policy, permission matrix, session | `PasswordService`, `PoliticaPassword`, `Autorizacion`, `Permiso`, `Sesion` |
| `servicios` | Use cases; each receives the `Sesion` and checks the permission | see the table below |
| `ui` | Composition root, startup, navigation | `Servicios`, `Arranque`, `Navegador` |
| `ui.vm` | Screen logic without controls (testable on its own) | `LoginViewModel`, `PrimerArranqueViewModel`, `CambioPasswordViewModel`, `RegistroViewModel`, `ConfiguracionCentroViewModel`, `Resultado` |
| `ui.vistas` | JavaFX screens built in code | `VistaCarga`, `VistaLogin`, `VistaRegistro`, `VistaPrimerArranque`, `VistaConfiguracionCentro`, `VistaCambioPassword`, `VistaPanelPrincipal`, `VistaError`, `Componentes` |

Available services (`com.saludxpert.servicios`):

| Service | Purpose | Who |
|---|---|---|
| `AutenticacionServicio` | Log in, change password | everyone |
| `RegistroServicio` | Patient self-registration; creating doctors and receptionists | public / admin |
| `PrimerArranqueServicio` | Create the first administrator (only while none exists) | startup |
| `CuentasServicio` | Deactivate (returns how many appointments remain unattended), reactivate, reset password | admin |
| `HorarioServicio` | Center configuration, schedule, closed days, doctor schedules | read: everyone; edit: admin |
| `CitaServicio` | Availability, book, cancel, reschedule, start and finish care | per role |
| `DirectorioServicio` | Specialties and active doctors (public data only) | everyone |
| `PacienteServicio` | Search patients (minimum text, cap of 50, basic data) | reception |
| `FichaPacienteServicio` | View a record: full (patient, or doctor with appointment) or basic (reception) | per role |
| `ConsultaServicio` | Record consultation notes and read them | doctor (writes own), patient (reads own) |
| `ListaEsperaServicio` | Waiting list: add and remove requests | reception |
| `ReporteServicio` | Aggregate appointment counts per doctor and per day | admin |
| `PerfilServicio` | Edit your own profile | patient, doctor, reception |
| `EspecialidadServicio`, `PersonalServicio` | Manage specialties and staff | admin |
| `AuditoriaServicio` | Write and query the audit trail | admin |

Design decisions not to undo without discussion:

1. **The role lives in the database** (`usuarios.rol`), never in the email suffix (v1 defect H-03).
2. **Passwords with Argon2id** (64 MiB, 3 passes, 1 thread, PHC format). `PasswordHash`
   only accepts that format; parameters are raised by changing `ParametrosArgon2.PRODUCCION`
   and hashes are updated on login.
3. **Temporary password = limited access on the server**: with `Sesion.debeCambiarPassword`
   only changing the password is allowed (not dependent on the screen).
4. **The schedule is center data** (`centro`, `horario_centro`, `horario_doctor`,
   `dias_cerrados`), not a constant. The center time zone defines "today" and "now".
5. **The database prevents double booking** (unique per doctor/date/time and per
   patient/date/time while the appointment is not cancelled); cancellations and state
   changes are conditional.
6. **Least privilege**: the admin cannot see patient data; reception only basic data; a
   doctor only the clinical record of patients with a non-cancelled appointment, and
   that read is mandatorily audited (if it cannot be audited, the data is not delivered).
7. **Accounts are never deleted, only deactivated.** A deactivated doctor gets no new appointments.
8. **Frozen migrations**: `V1__esquema_base.sql` and `V2__datos_iniciales.sql` were
   consolidated while no database existed. A database with data now exists, so they
   are frozen: every change goes into a new migration (`V3__consultas_y_lista_espera.sql`
   is the first).
9. **Errors are not hidden**: no fake "success"; `ValidacionException` messages are written to be shown to the user.

## 4. What was finished and how it was checked

- 379 tests written (212 need a database, 167 do not). The 167 non-database tests pass
  with `mvn test`; the database-backed ones have not been run here (no database in this
  environment) and run in CI against MySQL. The last full run against MariaDB was 295
  tests, all before the interface, and passed. Every new screen added a view-model test.
- Besides passing, the tests were shown to **detect errors**: about 60 deliberate bugs were
  introduced (permissions, account lockout, schedules, appointment rules, hashes,
  transactions, searches) and each made at least one test fail.
- Argon2id was checked against the official Argon2 reference vector (permanent test
  `coincideConElVectorDeReferenciaDeArgon2id`).
- v1 defects closed: H-01 to H-07 and H-09 to H-11 (H-11 partially: see `docs/security.md`).
  Per-finding detail is in `docs/security.md`.
- Quality gates (Stage 7, local `mvn verify`): Checkstyle (0 violations), SpotBugs
  (0 findings, after fixing defensive copies in `Disponibilidad.Entrada` and
  replacing `Componentes.ContrasenaCampo.campo()` with `texto()`/`enfocar()`) and
  JaCoCo (44.8% line coverage without a database; the `verify` check requires 40%,
  with the JavaFX views excluded).

## 5. Stage 6 (interface): what exists and what does not

**Update: the screens are now wired.** `App` starts the real `Navegador` flow, the main
panel is a shell with role navigation and inactivity logout, and each role has its
screens: patient (book, my appointments, profile), doctor (daily agenda with attention
actions and audited record dialog, my phone), reception (day's appointments, patient
search, booking for a patient), administrator (center and schedule, closed days,
per-doctor schedule, staff management, audit, specialties). Still missing: the visual
review of the screens, the end-to-end walk against a database, bundled Roboto, SVG icon
rendering and accessibility.

**Admin interface redesign (December 21, 2026).** The application shell and the
administrator screens were restyled with one design system (see
`docs/design-baseline.md` and the CSS tokens): white sidebar and top bar with a
breadcrumb, active-section navigation, cards with a 1040 px content width, flat table
headers, status pills in the audit trail (which now shows the user's email), labeled
two-column forms, capped right-aligned primary buttons and danger-outline destructive
buttons. Window sizes are clamped to the screen, so scaled displays no longer cut the
windows. The screens were checked with `CapturaDePantallas`, which now also captures the
shell and the staff, audit and specialty screens.

**Written and compiled** (in the working directory; see section 10 for the package):
loading screen with progress bar, error screen with "Retry", first-run wizard (create
administrator), login, mandatory password change and a **provisional** main panel (header +
message). Design: `#5479EB` to `#CA6CE6` gradient, original logo, icons and illustration,
original colors and hover (tokens in `css/tokens.css`).

**Written, not compiled or run (December 13, 2026):** **patient registration** screen
(`VistaRegistro` + `RegistroViewModel`), connected to the "Regístrate" link in `VistaLogin`
through `Navegador.mostrarRegistro`. It asks for email, password and confirmation, first
name, last name, cedula, phone, gender and birth date, and offers height (cm), weight
(pounds), blood type, insurance, address, diseases and background as optional. The
`ViewModel` only converts input into domain types (the rules stay in `dominio` and
`RegistroServicio`). After creating the account it returns to login with the notice
"Cuenta creada. Ahora inicia sesión.". Supporting changes: `Componentes.campoSinIcono`,
`FormularioDeEntrada` (the form takes the available height), `sx-selector`, `sx-scroll`
and `.sx-campo .content` styles in `theme.css`, and the `8-registro` screenshot in
`CapturaDePantallas`. It assumed the same 860x670 window as login (the original was
410x670, see `docs/design-baseline.md`), with fields in a scrollable area.

**Written, not compiled or run (December 13, 2026, second increment of the day):** step 2
of the first-run wizard, **configure the center** (`VistaConfiguracionCentro` +
`ConfiguracionCentroViewModel`). After creating the administrator, `Navegador` starts its
session with the freshly written credentials (without asking again), reads the
configuration and schedule seeded in `V2`, and shows the form: name, time zone
(Region/City selector), slot length, minimum lead time, maximum days ahead, cancellation
deadline hours, pending appointments per patient and one care shift per day (checkbox and
`HH:mm`). "Guardar y continuar" calls `HorarioServicio.establecerHorarioCentro` and then
`actualizarConfiguracion` (two calls, not one transaction: if the second fails, the schedule
is already saved and retrying is safe); "Omitir por ahora" keeps the seeded values. Either
way it moves to the main panel with that session; if something fails while preparing step 2,
it goes back to login as before. Days with more than one shift keep the extra shifts on save
(the form only edits the first). The `ViewModel` only converts text into domain types; the
rules stay in `ConfiguracionCentro`, `TramoHorario` and `HorarioServicio`. Supporting
changes: step 1 now says "Paso 1 de 2" and `CapturaDePantallas` added the
`9-configuracion-centro` screenshot.

**Not verified yet:**
- `CapturaDePantallas` has not been run (it draws each screen into a PNG): nothing has been
  visually reviewed, including registration (the look of `ComboBox`, `DatePicker` and
  `TextArea` with the new styles is an assumption) and center configuration (`CheckBox`,
  the time-zone selector and seven schedule rows in about 320 px of width are also assumptions).
- The full flow (startup, first administrator, center configuration, login, password change,
  panel) has not been walked against a database. In particular, the automatic login after
  creating the administrator exists only in code.
- The login window was assumed to be 860x670 (two 430 panels); it was not confirmed against
  the original. Roboto is not bundled (the system font is used).

## 6. What is missing, exactly (in order)

**Stage 6, next increment (finish what is written):**
1. Run `CapturaDePantallas` under Xvfb, review the PNGs and fix the design.
2. Walk the full flow against a local MariaDB (including registering and then logging in)
   and fix whatever fails.
3. Run the full 379-test suite.

**Stage 6, remaining work:**
4. ~~Patient registration~~ **Done**; the "Regístrate" link in `VistaLogin` is active.
5. ~~First-run wizard step 2 (configure the center)~~ **Done in code**.
6. ~~Patient screens~~ **Done in code**: book, my appointments (cancel, reschedule), my
   profile, my consultations.
7. ~~Doctor screens~~ **Done in code**: daily agenda, start/finish care, consultation
   notes, cancel with reason, patient record, my phone.
8. ~~Reception screens~~ **Done in code**: appointments of the day (cancel, reschedule),
   find patient (basic record), book for a patient, waiting list.
9. ~~Administrator screens~~ **Done in code**: center configuration, schedule and closed
   days, per-doctor schedule, staff (list/deactivate/reactivate/reset/create),
   specialties, audit.
10. Cross-cutting: ~~inactivity logout~~ done; still pending: bundle the Roboto font,
    decide how SVG icons are displayed (JavaFX does not draw them natively; there are 57
    in `resources/.../icons`), accessibility.
11. ~~One logic test (`ViewModel`) per new screen~~ done; windows are not tested by hand.

**Stages 7, 8 and 9:** see the table in section 2 and `docs/backlog.md` (full list of what
was deliberately deferred, ordered by when it should be resolved).

## 7. Commands

All from the repository root, in PowerShell. Database-backed commands require a local
MySQL/MariaDB server; none is mounted in this environment.

```powershell
# Run the application
mvn javafx:run

# Create or update the tables without opening the interface
mvn compile exec:java@migrate

# Locked out (forgotten password, no other administrator): temporary reset
mvn compile exec:java@reset-password "-Dcorreo=you@example.com" "-Dpassword=Nueva-Clave-2027"

# Tests without a database (167): domain, security, configuration, screen logic.
# The 212 that use a database skip themselves when the variables are not set.
mvn test

# One class or one method
mvn test -Dtest=DisponibilidadTest
mvn test -Dtest=CitaServicioTest#unPacienteAgendaYLaFranjaDejaDeEstarDisponible

# App image with its own trimmed runtime (target/dist/SaludXpert).
# Needs a full JDK with jmods; target/dist is not a git artifact.
mvn -Pjpackage clean package jpackage:jpackage

# ALL tests (379). Requires an empty database whose name ENDS IN _test (the test drops its tables)
mysql -u root -p < database/dev/recrear_bases.sql      # first, change the password inside the script
$env:SALUDXPERT_TEST_DB_URL = "jdbc:mysql://localhost:3306/saludxpert_test"
$env:SALUDXPERT_TEST_DB_USER = "saludxpert"
$env:SALUDXPERT_TEST_DB_PASSWORD = "your-password"
mvn test
```

Local configuration (no secrets in Git): copy `config/application.example.properties` to
`config/application.local.properties`.

**How it was verified in the working environment (without Maven or Flyway):** `javac` +
the JUnit console against MariaDB, with a Flyway stand-in that runs the `V*.sql` files in
order (`tools/verificacion-local/Flyway.java`, **not Flyway**: it does not go through the
real migration code). Ubuntu packages used: `openjdk-21-jdk-headless openjfx libhikaricp-java
libslf4j-java libmariadb-java libbcprov-java junit5 mariadb-server xvfb imagemagick`. See
section 8 for what that does not cover.

## 8. What is NOT verified

- **Real Maven and Flyway:** they were never run in the original working environment. The
  first real `mvn test` or `mvn compile exec:java@migrate` is the true test.
- **Unresolved dependency versions:** HikariCP 5.1.0, Flyway 10.17.0, mysql-connector-j
  9.1.0, slf4j 2.0.13, logback 1.5.6, Bouncy Castle 1.78.1 (tested with the system's 1.77),
  JUnit 5.11.3, exec-maven-plugin 3.5.0, javafx-maven-plugin 0.0.8, JavaFX 21.0.5 (compiled
  against OpenJFX 11). If Maven rejects a version, fix the number in `pom.xml`.
- **MySQL:** everything was tested with MariaDB (compatible syntax). With MySQL 9.x,
  Flyway 10.17 may warn about a newer version (just a warning); MySQL 8.4 LTS is recommended.
- **Interface:** see section 5.
- **Quality tooling:** the GitHub Actions workflow (`.github/workflows/ci.yml`) has
  never run; OWASP dependency-check is declared but has not been executed (the NVD
  sync is slow); TestFX UI tests are deferred (`docs/backlog.md`).
- **Packaging:** the app image builds and starts on this machine (`SaludXpert.exe`
  reached the database error screen with a fake URL), but the MSI installer was not
  built (WiX is not installed) and the image has not been tried on another computer.
- **Stage 9 features:** consultation notes, waiting-list management and reports are
  covered by view-model tests and by database-backed service tests that have not run
  here. The PDF export is verified by reading the generated PDF back in a test; the
  agenda screens' export buttons have not been clicked.
- **Incomplete local copy (detected December 13, 2026): RESOLVED.** The Stage 5b services
  (`DirectorioServicio`, `PacienteServicio`, `PerfilServicio`, `EspecialidadServicio`,
  `PersonalServicio`) and their tests are now present in `src/`.
- **Untested:** application shutdown (`Navegador.salir`), dragging borderless windows,
  behavior with multiple monitors.
- **Login timing with Argon2id:** the timing equalization (nonexistent vs. existing email)
  was measured with BCrypt (282 ms vs 277 ms); the mechanism is the same, but it has not
  been measured again.

## 9. Decisions the project owner must make

Detail in `docs/backlog.md` and `docs/database-schema.md`. Those that block or change the
schema are best resolved **before creating the real database**:

- What document does a patient provide? Today an 11-digit cedula (excludes minors and foreigners).
- Will appointments store their own duration? (allows appointments of different lengths;
  changing the slot length while appointments are pending)
- Will there be consultation notes, doctor absences, a "no-show" state, reminders? (each
  implies new tables)
- What are the measurements? Height in cm and weight in **pounds** (confirmed).

## 10. Delivering changes

Changes are committed directly to `refactor/v2` with Conventional Commits and pushed
to `origin` once verified. In the past they arrived as **change packages**
(`saludxpert-v2-etapaN.zip`) extracted over the repository root; `etapa1` to `etapa5b`
were delivered that way and the zip workflow is no longer used.

## 11. Project conventions

- Strongly typed code: no dynamic types (`var`, generic `Object`); models as `record`
  and `enum`; complete files, not fragments.
- Spanish domain names and user-facing messages; technical names (`Jdbc`, `Database`) in
  English. No emojis in code, messages or documents.
- Every data validation lives once, in `dominio`. All SQL is parameterized and only in
  `datos`/`db`.
- Every service checks permissions with `sesion.exigir(...)`; screens never decide permissions.
- One test per rule; security tests are validated by introducing the bug on purpose and
  checking that they fail.
- Academic documents: Times New Roman 12 pt double-spaced; name submissions "Avance", not "Semana".

## 12. Document map

| File | Content |
|---|---|
| `README.md` | Public overview, how to run, database setup, tests, structure |
| `AGENTS.md` | Internal guide for AI agents and contributors (build, conventions, git workflow) |
| `docs/architecture.md` | Layers, rules and usage examples of the services |
| `docs/database-schema.md` | Schema, diagram, configurable schedule, migration policy |
| `docs/security.md` | What the system protects, permission matrix and **security backlog** |
| `docs/backlog.md` | Everything deferred, by when to resolve it |
| `docs/design-baseline.md` | Palette, typography, sizes and resources of the original design |
| `docs/assets-mapping.csv` | Original and new name of every image and icon |
| `docs/project-status.md` | This document: status, evidence, handoff notes |
