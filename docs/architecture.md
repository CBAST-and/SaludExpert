# Architecture (through Stage 5b)

```
com.saludxpert
├── config/    AppConfig, DatabaseConfig: where configuration comes from
├── db/        Database (pool + migrations), Jdbc (queries and transactions), errors
├── dominio/   Entities, enums and value objects. They do not depend on the database.
├── datos/     Repositories: the only layer that writes SQL
├── seguridad/ Argon2id, password policy, permissions per role, session
├── servicios/ Use cases: login, registration, accounts, records, appointments, schedule, audit
└── ui/        JavaFX views and view models (Stage 6, in progress)
```

The interface sits on top and only calls `servicios`, passing them the `Sesion`.
It never touches SQL, `java.sql` or the repositories.

## Rules

- **Data rules live in one place only**, in `dominio`. `Correo`, `Cedula`, `Telefono`
  and `PasswordHash` validate themselves when constructed, and `NuevoPaciente`, `NuevoDoctor`...
  validate the rest. Invalid data throws `ValidacionException` with a message ready to show the user.
- **A plain-text password can never reach the database**: repositories only accept
  `PasswordHash`, which requires the Argon2id format and is not shown by `toString()`.
- **Repositories do not decide business rules.** They store and query. Which appointment
  state changes are allowed, or how many login attempts are tolerated, is decided by the services.
- **Each service checks the permission**, not the screen: they receive the `Sesion` and call `sesion.exigir(...)`.
  See `docs/security.md`.
- **All SQL is parameterized** and goes through `Jdbc`, which always closes connections.
- **Errors are not hidden.** A repeated value throws `ClaveDuplicadaException`; any other database
  failure throws `DbException`. "Success" is never returned when something failed.
- **Accounts are not deleted, they are deactivated** (`UsuarioRepositorio.establecerActivo`).

## Services available to the interface

| Service | Purpose | Who may |
|---|---|---|
| `AutenticacionServicio` | Log in, change password | everyone |
| `RegistroServicio` | Patient self-registration; create doctors and receptionists | public / administrator |
| `PrimerArranqueServicio` | Create the first administrator | only while none exists |
| `CuentasServicio` | Deactivate, reactivate and reset passwords | administrator |
| `HorarioServicio` | Center configuration, schedule, closed days, doctor schedules | read: everyone; edit: administrator |
| `CitaServicio` | Availability, book, cancel, reschedule, attend | depends on role |
| `DirectorioServicio` | Specialties and doctors to choose when booking | everyone |
| `PacienteServicio` | Search patients | reception |
| `FichaPacienteServicio` | View a patient record | patient (own), doctor (with appointment), reception (basic) |
| `ConsultaServicio` | Record consultation notes; read them | doctor (writes own); patient (reads own) |
| `ListaEsperaServicio` | Add and remove patients waiting for a slot | reception |
| `ReporteServicio` | Aggregate appointment counts per doctor and per day | administrator |
| `PerfilServicio` | Edit your own profile | patient, doctor, reception |
| `EspecialidadServicio` | Create, edit and delete specialties | administrator |
| `PersonalServicio` | List, search and edit staff | administrator |
| `AuditoriaServicio` | View the audit trail | administrator |

## How to use it

Open the data source:

```java
AppConfig config = AppConfig.load();
Database database = Database.open(config.database());
database.migrate();
Jdbc jdbc = new Jdbc(database.dataSource());

UsuarioRepositorio usuarios = new UsuarioRepositorio(jdbc);
PacienteRepositorio pacientes = new PacienteRepositorio(jdbc);
```

Register an account and its profile as a single operation (if the profile fails, the account is undone):

```java
Paciente nuevo = jdbc.inTransaction(() -> {
    Usuario cuenta = usuarios.insertar(new NuevoUsuario(correo, hash, Rol.PACIENTE, false));
    return pacientes.insertar(cuenta.id(), datosDelPaciente);
});
```

Log in and use the session (the password is verified with Argon2id; error messages never reveal which emails exist):

```java
Sesion sesion = autenticacion.iniciarSesion(correoEscrito, contrasenaEscrita);
if (sesion.debeCambiarPassword()) {
    sesion = autenticacion.cambiarPassword(sesion, actual, nueva);   // temporary password
}
FichaPaciente ficha = fichas.ver(sesion, pacienteId);   // throws AccesoDenegadoException if not allowed
```

Book an appointment (the service applies the center schedule, which comes from the database):

```java
List<LocalTime> libres = citaServicio.franjasDisponibles(sesion, doctorId, fecha);
Cita cita = citaServicio.agendarComoPaciente(sesion, doctorId, fecha, hora, "Control");
```

Translate a duplicate into a concrete message (the service does this):

```java
try {
    citas.insertar(nuevaCita);
} catch (ClaveDuplicadaException e) {
    throw new ValidacionException("Ese horario ya está ocupado. Elige otro.");
}
```

## What replaces what

| v1 | v2 |
|---|---|
| `DatabaseConnection` | `Database` and `Jdbc` |
| `IniciarSesionDAO`, `UsuariosDAO` | `UsuarioRepositorio` |
| `PacienteDAO`, `RegistrarseDB` | `PacienteRepositorio` |
| `AdminDAO` (doctors and receptionists) | `DoctorRepositorio`, `RecepcionistaRepositorio`, `EspecialidadRepositorio` |
| `CitasDAO` | `CitaRepositorio` |
| `ControladorUsuario`, `ControladorRegistroPaciente` (duplicated validations) | `dominio` (`NuevoPaciente`, `Correo`, `Cedula`...) and `RegistroServicio` |
| Login with role from the email suffix | `AutenticacionServicio`, `Sesion`, `Autorizacion` |
| Creating doctors and receptionists in `AdminDAO` | `RegistroServicio` (with a temporary password) and `CuentasServicio` |
| Appointment hours hardcoded ("7:00AM" ... "10:00PM") | `HorarioServicio` and `Disponibilidad` (the schedule is center data) |
| Appointment logic inside the screens | `CitaServicio` |
| Doctor and specialty lists loaded directly from screens | `DirectorioServicio` (public data and active doctors only) |
| Unrestricted patient search | `PacienteServicio` (reception, minimum text, result cap) |
| Creating, deleting and editing specialties in `AdminDAO` | `EspecialidadServicio` |
| Editing doctors and receptionists in `AdminDAO` | `PersonalServicio` |
| Each screen editing its own profile | `PerfilServicio` |
| `Modelo.Paciente`, `Citas`... | `dominio.Paciente`, `Cita`... |
