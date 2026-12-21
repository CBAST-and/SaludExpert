# Backlog

Things that do not remove functionality and are handled **once the software works
end to end**. They are noted here so they are not lost. Security items are in
`docs/security.md`.

Each item says when it is best resolved: **before freezing the database**,
**Stage N**, or **later** (improvement without urgency).

## Before changing the schema again

`V1` and `V2` are frozen (a database with data exists); every change is a new
migration. These decisions are worth making before they become migrations, because
each one implies new tables or columns:

- [ ] **Which identity document a patient may use** (11-digit cedula, or minors and
      foreigners too). See `docs/database-schema.md`.
- [ ] **If appointments will store their own duration** (would allow per-specialty
      lengths and changing the slot length while appointments are pending).
- [ ] **Consultation notes / clinical history table** (today a patient has diseases
      and background, but a doctor cannot record what happened in the consultation).
- [ ] **Doctor absence table** (vacations, leave): today this is simulated with the
      doctor's own schedule.
- [ ] **"No-show" state** for appointments.
- [ ] **Notification/reminder table**, if reminders are ever built.
- [ ] Review indexes with realistic test data.

## Functionality that does not exist yet

The supporting services the interface needs already exist (doctor and specialty
directory, patient search, specialty management, staff listing and editing, own
profile editing and doctor-side cancellation). These smaller gaps remain, to be
decided when needed:

- **Correcting a patient's identity data** (misspelled name, birth date): today the
  patient only edits contact and health data. The natural owner of that fix is
  reception, with auditing.
- **Deactivating and reactivating patients** (today the administrator only manages
  staff accounts from `CuentasServicio`; the service already works for patients,
  but what happens to pending appointments must be decided).
- **Paginated patient listing** for when reception needs to browse without
  searching by name.

Ideas for later, from highest to lowest perceived value:

- Appointment reminders by email or SMS (the v1 README promised them; they never existed).
- [x] Consultation notes and prescription/instructions, visible to the patient.
- Appointments of different lengths per specialty or doctor.
- [x] Waiting list (`lista_espera`): reception adds and removes entries. Automatic
      notification when a slot is freed is still missing.
- [x] Administrator reports (appointments per doctor and per day, from the Reportes screen).
- [x] Exporting the agenda to PDF (from the doctor and reception agenda screens).
- Payments and insurance (v1 documentation mentioned them; nothing is implemented).
- The v1 README's "slot overselling": decide whether to drop it; it makes no sense
  without variable duration.

## Performance and operations

- **Cache the center configuration and schedule.** Today every appointment validation
  runs about six small queries. That is correct and enough for a medium center; if
  needed, cache in memory and invalidate on edit.
- **Pagination** in listings (daily appointments, patients, audit).
- **Database backups** and a restore drill.
- **Connection pool and slow-query monitoring.**
- **Review the pool size** (5 by default).

## Interface (Stage 6)

- Visual review of every screen (the capture tool `CapturaDePantallas` draws them to PNG)
  and an end-to-end walk against a real database.
- Bundle the Roboto font; decide how SVG icons are displayed (not native in JavaFX).
- Accessibility: contrast, text size, keyboard navigation.
- [x] Rescheduling from the patient and reception screens.

## Quality (Stage 7)

- [x] Checkstyle and SpotBugs in the `verify` phase (0 violations, 0 findings).
- [x] Test coverage with JaCoCo: report on `test`, 40% line threshold on `verify`.
      JavaFX views are excluded; they are reviewed by hand, not by coverage.
- [x] Continuous integration: GitHub Actions runs `mvn verify` on JDK 21 with a
      MySQL service container, so the database-backed tests run as well.
- [x] Dependency vulnerability scanning declared for on-demand use
      (`mvn dependency-check:check`; OWASP dependency-check, not bound to the
      lifecycle because the NVD sync is slow). It needs an NVD API key to be
      practical, and it has not been run yet.
- [ ] **UI tests (TestFX): deferred.** They need a display (or Monocle) plus a
      TestFX/Monocle version matching JavaFX 21, and they cannot be verified in
      this environment. Revisit after the visual review of the screens.

## Packaging (Stage 8)

- [x] App image with `jpackage` and its own trimmed runtime (the JDK must include
      `jmods`). The project is not modular, so `javafx:jlink` cannot be used;
      jpackage runs jlink internally with the required add-modules.
      Command: `mvn -Pjpackage clean package jpackage:jpackage` (output in
      `target/dist/SaludXpert`).
- [ ] MSI/EXE installer: needs WiX Toolset 3.14 and switching the type in the
      `jpackage` profile.
- [x] Do not shade Bouncy Castle into a single JAR (it is a signed JAR): nothing is
      shaded today; the app image keeps the dependencies as separate JARs.
- [x] Configuration and logs in the user folder, not next to the program
      (`~/.saludxpert/application.properties`, `~/.saludxpert/logs/`).
- [x] Versioning: single source in the pom; jpackage embeds the numeric version.
- [ ] Application updates (check for and install a new version) - later.

## Already decided, can be revisited

- Argon2id instead of BCrypt (there was no data to migrate).
- Patients require a cedula.
- Fixed-length slots across the center.
- Staff store a birth date instead of an age (the age is derived when needed).
