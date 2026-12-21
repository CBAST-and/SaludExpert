# AGENTS.md

Internal guide for AI agents and contributors working in this repository. It
describes how to build, verify and change the project. Public-facing information
is in `README.md`; the detailed technical documentation lives in `docs/`.

## Repository and fork context

- This repository is a **fork** of the original
  [Jsebathebest/SaludExpert](https://github.com/Jsebathebest/SaludExpert).
- `origin` is the fork's own remote: `https://github.com/CBAST-and/SaludExpert.git`.
  No `upstream` remote is configured (add one only if the user asks).
- Branch model:
  - `master` - upstream v1 snapshot, identical to tag `v1-legacy`.
  - `refactor/v2` - active development branch (the v2 reconstruction).
- **Never rewrite the inherited upstream commits** (everything up to `v1-legacy`).
  Only commits made in this fork (after `v1-legacy`) may be reworded or rebased,
  and only with explicit user confirmation.

## Environment

- Windows + PowerShell (the shell is Windows PowerShell 5.1).
- Maven 3.10.2 at `C:\Tools\apache-maven-3.10.2`.
- `pom.xml` targets Java 21 (`maven.compiler.release=21`). The machine has JDK 17
  (default `java`) and JDK 25 installed; **JDK 17 cannot satisfy release 21**. Set
  `JAVA_HOME` for every Maven invocation, e.g.:
  `$env:JAVA_HOME='C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot'; mvn ...`
- **No database is mounted in this environment.** Do not try to connect to,
  start, migrate or verify against a database:
  - Do not run `mvn compile exec:java@migrate` or `mvn javafx:run` (both need a database).
  - Do not run MySQL/MariaDB clients, `database/dev/recrear_bases.sql`, or Flyway.
  - `mvn test` is safe: database-backed tests skip themselves when
    `SALUDXPERT_TEST_DB_*` is not set. Do not claim database behavior was verified.

## Build, test and documentation commands

All commands from the repository root, with `JAVA_HOME` pointing to JDK 21+:

| Purpose | Command |
|---|---|
| Compile | `mvn compile` |
| Compile without tests | `mvn -DskipTests compile` |
| All runnable tests (database tests self-skip) | `mvn test` |
| One test class | `mvn test -Dtest=DisponibilidadTest` |
| One test method | `mvn test -Dtest=CitaServicioTest#unPacienteAgendaYLaFranjaDejaDeEstarDisponible` |
| Javadoc | `mvn javadoc:javadoc` (output in `target/reports/apidocs`) |

Commands that require a database (do not run here): `mvn javafx:run`,
`mvn compile exec:java@migrate`.

## Architecture

Layered, with dependencies pointing downwards (details in `docs/architecture.md`):

```
ui -> servicios -> (dominio, datos, seguridad)
                     datos  -> db (JDBC/Flyway)
                     dominio: no dependencies on the database
```

- `ui` (JavaFX views and view models) calls services only; it never touches SQL
  or repositories.
- Services check permissions with `sesion.exigir(...)`; screens never decide
  permissions.
- `datos` repositories are the only layer that writes SQL, always parameterized
  through `Jdbc`.
- `dominio` validates data once, on construction.

## Conventions

- **Documentation, comments and Javadoc in English.** Inline comments only where
  they explain non-obvious invariants, edge cases or concurrency/database
  assumptions - not restating the code.
- Spanish is kept for domain identifiers (class, record and column names) and
  user-facing messages: they are product vocabulary, not documentation. Do not
  rename identifiers without confirmation.
- Strongly typed code: `record` and `enum` models, no `var`, no generic `Object`.
- Complete files rather than fragments.
- One test per rule. Security tests should be shown to fail when the bug they
  guard against is introduced.

## Database rules

- The schema is `V1__esquema_base.sql` + `V2__datos_iniciales.sql` +
  `V3__consultas_y_lista_espera.sql`, documented in `docs/database-schema.md`.
- A database with data exists, so **V1 and V2 are frozen**: every schema change is a
  new migration (`V4`, `V5`...). Never edit an applied migration; Flyway rejects the
  checksum change. For a DDL-only migration, prefer `IF NOT EXISTS`/guarded statements:
  MySQL and TiDB do not roll DDL back, so a failed run can leave partial changes that
  need a manual cleanup plus a Flyway repair.
- Never store plain-text passwords: repositories accept `PasswordHash` only.
- Accounts are never deleted, only deactivated. The audit log is append-only.

## Secrets and local files

- Never commit credentials, tokens or local configuration.
  `config/application.local.properties` and `*.env` are ignored by Git.
- Do not log personal or health data, passwords or connection strings.
- `.github/modernize/` is local agent tooling, intentionally untracked.

## Git workflow

- Branch: `refactor/v2` for active work.
- **Conventional Commits** (`type(scope): description`), imperative, lowercase
  description, e.g.:
  - `docs(readme): rewrite for public github`
  - `docs(javadoc): document core services`
  - `feat(schema): replace staff age with birth date and tighten constraints`
- Commit only when the user asks. Push only after verified changes and explicit
  user confirmation. Never force-push without confirmation.
- Before committing: `git status`, `git diff`, and confirm no secrets or build
  artifacts are staged.

## Documentation map

Pointers only - do not duplicate their content:

| File | Content |
|---|---|
| `README.md` | Public overview and quick start |
| `docs/architecture.md` | Layers, rules and service usage |
| `docs/database-schema.md` | Schema spec, diagram, migration policy |
| `docs/security.md` | Security model, permissions, security backlog |
| `docs/backlog.md` | Deferred work by when to resolve it |
| `docs/design-baseline.md` | Visual baseline of the original design |
| `docs/assets-mapping.csv` | Original -> new resource names |
| `docs/project-status.md` | Detailed status, evidence and handoff notes |
