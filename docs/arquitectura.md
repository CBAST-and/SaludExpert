# Arquitectura (hasta la Etapa 4)

```
com.saludxpert
├── config/    AppConfig, DatabaseConfig: de dónde sale la configuración
├── db/        Database (pool + migraciones), Jdbc (consultas y transacciones), errores
├── dominio/   Entidades, enums y objetos de valor. No dependen de la base de datos.
├── datos/     Repositorios: la única capa que escribe SQL
├── seguridad/ BCrypt, política de contraseñas, permisos por rol, sesión
└── servicios/ Casos de uso: inicio de sesión, registro, cuentas, fichas, auditoría
```

La interfaz (Etapa 6) se agregará por encima y solo llamará a `servicios`, pasándoles la `Sesion`.
Nunca tocará SQL, `java.sql` ni los repositorios. El servicio de citas llega en la Etapa 5.

## Reglas

- **Las reglas de los datos viven una sola vez**, en `dominio`. `Correo`, `Cedula`, `Telefono`
  y `PasswordHash` se validan al construirse, y `NuevoPaciente`, `NuevoDoctor`... validan el resto.
  Un dato inválido lanza `ValidacionException` con un mensaje listo para mostrar al usuario.
- **Una contraseña en texto plano no puede llegar a la base de datos**: los repositorios solo
  aceptan `PasswordHash`, que exige formato BCrypt y no se muestra en `toString()`.
- **Los repositorios no deciden reglas de negocio.** Guardan y consultan. Qué cambios de estado
  de una cita están permitidos, o cuántos intentos de login se toleran, lo deciden los servicios.
- **Cada servicio verifica el permiso**, no la pantalla: reciben la `Sesion` y llaman a `sesion.exigir(...)`.
  Ver `docs/seguridad.md`.
- **Todo SQL es parametrizado** y pasa por `Jdbc`, que cierra siempre las conexiones.
- **Los errores no se ocultan.** Un valor repetido lanza `ClaveDuplicadaException`; cualquier otro fallo
  de base de datos lanza `DbException`. Nunca se devuelve "éxito" cuando algo falló.
- **Las cuentas no se borran, se desactivan** (`UsuarioRepositorio.establecerActivo`).

## Cómo se usa

Crear el acceso a datos:

```java
AppConfig config = AppConfig.load();
Database database = Database.open(config.database());
database.migrate();
Jdbc jdbc = new Jdbc(database.dataSource());

UsuarioRepositorio usuarios = new UsuarioRepositorio(jdbc);
PacienteRepositorio pacientes = new PacienteRepositorio(jdbc);
```

Registrar cuenta y perfil como una sola operación (si el perfil falla, la cuenta se deshace):

```java
Paciente nuevo = jdbc.inTransaction(() -> {
    Usuario cuenta = usuarios.insertar(new NuevoUsuario(correo, hash, Rol.PACIENTE, false));
    return pacientes.insertar(cuenta.id(), datosDelPaciente);
});
```

Iniciar sesión y usar la sesión (la contraseña se verifica con BCrypt; los mensajes de error no revelan qué correos existen):

```java
Sesion sesion = autenticacion.iniciarSesion(correoEscrito, contrasenaEscrita);
if (sesion.debeCambiarPassword()) {
    sesion = autenticacion.cambiarPassword(sesion, actual, nueva);   // contraseña temporal
}
FichaPaciente ficha = fichas.ver(sesion, pacienteId);   // lanza AccesoDenegadoException si no corresponde
```

Traducir un duplicado a un mensaje concreto (lo hará el servicio):

```java
try {
    citas.insertar(nuevaCita);
} catch (ClaveDuplicadaException e) {
    throw new ValidacionException("Ese horario ya está ocupado. Elige otro.");
}
```

## Qué reemplaza a qué

| v1 | v2 |
|---|---|
| `DatabaseConnection` | `Database` y `Jdbc` |
| `IniciarSesionDAO`, `UsuariosDAO` | `UsuarioRepositorio` |
| `PacienteDAO`, `RegistrarseDB` | `PacienteRepositorio` |
| `AdminDAO` (doctores y recepcionistas) | `DoctorRepositorio`, `RecepcionistaRepositorio`, `EspecialidadRepositorio` |
| `CitasDAO` | `CitaRepositorio` |
| `ControladorUsuario`, `ControladorRegistroPaciente` (validaciones duplicadas) | `dominio` (`NuevoPaciente`, `Correo`, `Cedula`...) y `RegistroServicio` |
| Login con rol por sufijo del correo | `AutenticacionServicio`, `Sesion`, `Autorizacion` |
| Alta de doctor y recepcionista en `AdminDAO` | `RegistroServicio` (con contraseña temporal) y `CuentasServicio` |
| `Modelo.Paciente`, `Citas`... | `dominio.Paciente`, `Cita`... |
