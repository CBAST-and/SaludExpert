# SaludXpert

Medical appointment management for clinics and small medical centers.
*Fast appointments, efficient health.*

SaludXpert is a desktop application (JavaFX) that handles patient registration,
staff accounts, appointment booking and the daily agenda of a medical center,
with a single login for patients, doctors, receptionists and administrators.

> **Fork notice:** this repository is a fork of
> [Jsebathebest/SaludExpert](https://github.com/Jsebathebest/SaludExpert), the
> original SaludXpert project. This fork continues the v2 reconstruction
> (Maven + JavaFX + layered architecture) on top of that history, preserving the
> original visual identity. Upstream v1 is kept intact at the `v1-legacy` tag.

## Features

- **One login, four roles** (patient, doctor, receptionist, administrator) with
  server-side permissions.
- **Patient self-registration** with a full profile (identity, contact and
  self-declared health data).
- **Appointment booking** with availability computed from the center's schedule:
  configurable slot length, lead time, booking window, cancellation deadline and
  per-patient pending limit.
- **Configurable center**: opening hours per weekday, holidays/closed days and
  per-doctor schedules.
- **Clinical record access** restricted to the patient, the treating doctor and
  reception (basic data), with mandatory auditing of clinical reads.
- **Staff and catalog management**: doctors, receptionists, specialties and
  accounts (disable/reactivate/reset password).
- **Security**: Argon2id password hashing, password policy, account lockout after
  failed logins, append-only audit trail.

## Tech stack

| Layer | Technology |
|---|---|
| Language | Java 21 |
| UI | JavaFX 21 (screens built in code, CSS theming) |
| Build | Maven |
| Database | MySQL 8.x (8.4 LTS recommended) or MariaDB 10.5+ |
| Persistence | JDBC + HikariCP, Flyway migrations |
| Security | Argon2id (Bouncy Castle) |
| Tests | JUnit 5 |

## Prerequisites

- JDK 21 or newer. If your default `java` is older, point `JAVA_HOME` at a
  JDK 21+ installation before running Maven (PowerShell:
  `$env:JAVA_HOME='C:\Program Files\Java\jdk-21'`); the build fails fast
  otherwise.
- Maven 3.9 or newer (or your IDE's bundled Maven)
- A MySQL/MariaDB server only if you want to run the application or the
  database-backed tests

## Quick start

```bash
git clone https://github.com/CBAST-and/SaludExpert.git
cd SaludExpert
mvn compile
mvn javafx:run
```

`mvn javafx:run` opens the application and needs a reachable database
(see next section). The project compiles and most tests run without one.

## Database setup

The application needs MySQL 8.x or MariaDB 10.5+. To create (or recreate from
scratch) the development and test databases:

1. Edit the password inside `database/dev/recrear_bases.sql`.
2. Run it:

```bash
mysql -u root -p < database/dev/recrear_bases.sql
```

3. Copy the configuration template and set your password:

```bash
cp config/application.example.properties config/application.local.properties
```

`config/application.local.properties` is ignored by Git - never commit
credentials. Environment variables (`SALUDXPERT_DB_URL`, `SALUDXPERT_DB_USER`,
`SALUDXPERT_DB_PASSWORD`, `SALUDXPERT_DB_POOL_SIZE`) are also supported; all
configuration sources are documented in `src/main/resources/application.properties`.

Tables and initial data (specialties, center configuration and schedule) are
created by Flyway migrations when the application starts. To apply them without
opening the UI:

```bash
mvn compile exec:java@migrate
```

If you are locked out (forgotten password and no other administrator to reset
it), reset it without the interface; the new password is temporary and must be
changed on the next login:

```bash
mvn compile exec:java@reset-password "-Dcorreo=you@example.com" "-Dpassword=Nueva-Clave-2027"
```

The schema and its design decisions are documented in
[docs/database-schema.md](docs/database-schema.md).

## Tests

```bash
mvn test
```

Tests that need a database skip themselves unless these variables are set; the
rest (domain, security, configuration and view-model logic) always run:

```powershell
$env:SALUDXPERT_TEST_DB_URL = "jdbc:mysql://localhost:3306/saludxpert_test"
$env:SALUDXPERT_TEST_DB_USER = "saludxpert"
$env:SALUDXPERT_TEST_DB_PASSWORD = "your-password"
mvn test
```

The test database name must end in `_test` - those tests drop their tables.

## Javadoc

```bash
mvn javadoc:javadoc
```

The generated API documentation is written to `target/reports/apidocs/index.html`.

## Project structure

```
src/main/java/com/saludxpert/     Java sources
    config/                      configuration resolution
    db/                          connection pool, JDBC helpers, migrations
    dominio/                     entities, enums and value objects
    datos/                       repositories (the only layer with SQL)
    seguridad/                   hashing, permissions, sessions
    servicios/                   use cases
    ui/                          JavaFX views and view models
src/main/resources/              CSS, images, icons and Flyway migrations
config/                          local configuration template
database/dev/                    script to recreate the dev/test databases
docs/                            technical documentation
tools/                           local verification helpers
```

## Documentation

| Document | Content |
|---|---|
| [docs/architecture.md](docs/architecture.md) | Layers, rules and service usage |
| [docs/database-schema.md](docs/database-schema.md) | Schema, diagram and migration policy |
| [docs/security.md](docs/security.md) | Security model, permission matrix, security backlog |
| [docs/backlog.md](docs/backlog.md) | Deferred work |
| [docs/design-baseline.md](docs/design-baseline.md) | Visual baseline from the original design |
| [docs/project-status.md](docs/project-status.md) | Detailed project status and handoff notes |

## Contributing

Open the folder as a Maven project in your IDE (IntelliJ IDEA, VS Code with the
Java extension pack, Eclipse or NetBeans) - no manual library setup is needed.
`AGENTS.md` documents build commands, conventions and the Git workflow used in
this repository.

## License

[Apache License 2.0](LICENSE).
