# Pendientes

Cosas que no quitan funcionalidad y que se atacan **cuando el software ya funcione de punta a punta**. Se anotan aquí
para no perderlas. Los pendientes de seguridad están en `docs/seguridad.md`.

Cada punto indica cuándo conviene resolverlo: **antes de congelar la base de datos**, **Etapa N**, o **después** (mejora
sin urgencia).

## Antes de congelar la base de datos

Mientras no exista una base real, `V1` y `V2` se editan directamente. Antes de crear la base de producción conviene
decidir estas cosas, porque después cada cambio será una migración nueva:

- [ ] **Qué documento acepta un paciente** (cédula de 11 dígitos, o también menores y extranjeros). Ver `docs/esquema.md`.
- [ ] **`edad` frente a fecha de nacimiento** en doctores y recepcionistas.
- [ ] **Si las citas guardarán su duración** (permitiría citas de duración distinta por especialidad y cambiar la
      duración de la franja con citas pendientes).
- [ ] **Tabla de notas de consulta / historial clínico** (hoy el paciente tiene enfermedades y antecedentes, pero un
      doctor no puede registrar lo que pasó en la consulta).
- [ ] **Tabla de ausencias de doctores** (vacaciones, licencias): hoy se simula con el horario propio.
- [ ] **Estado "no asistió"** para las citas.
- [ ] **Tabla de notificaciones/recordatorios**, si se decide hacerlos.
- [ ] Revisar índices con datos de prueba realistas.

## Funcionalidad que aún no existe

Los servicios de apoyo que la interfaz necesita ya están hechos (directorio de doctores y especialidades, búsqueda de
pacientes, gestión de especialidades, listado y edición del personal, edición del perfil propio y cancelación por el
doctor). Quedan estos huecos menores, a decidir cuando se necesiten:

- **Corregir los datos de identidad de un paciente** (nombre mal escrito, fecha de nacimiento): hoy el paciente solo edita su
  contacto y sus datos de salud. Lo natural es que lo corrija recepción, con auditoría.
- **Desactivar y reactivar pacientes** (hoy el administrador solo gestiona la cuenta del personal desde `CuentasServicio`;
  el servicio ya sirve para pacientes, falta decidir qué pasa con sus citas pendientes).
- **Listado de pacientes paginado** para casos en que recepción necesite recorrerlos sin buscar por nombre.

Ideas para después, de mayor a menor valor percibido:

- Recordatorios de cita por correo o SMS (el README de la v1 los prometía y nunca existieron).
- Notas de consulta y receta/indicaciones, visibles para el paciente.
- Citas de duración distinta según la especialidad o el doctor.
- Lista de espera cuando una franja se libera.
- Reportes para el administrador (ocupación por doctor, cancelaciones, citas por día).
- Exportar agenda a PDF o impresión.
- Pagos y seguros (la documentación de la v1 los mencionaba; no hay nada implementado).
- La "sobreventa de turnos" del README de la v1: decidir si se descarta; no tiene sentido sin duración variable.

## Rendimiento y operación

- **Caché de la configuración y el horario del centro.** Hoy cada validación de una cita hace unas seis consultas
  pequeñas. Es correcto y suficiente para un centro mediano; si hace falta, se guarda en memoria y se invalida al editar.
- **Paginación** en los listados (citas del día, pacientes, auditoría).
- **Respaldos** de la base de datos y prueba de restauración.
- **Monitoreo del pool de conexiones** y de las consultas lentas.
- **Revisar el tamaño del pool** (hoy 5 por defecto).

## Interfaz (Etapa 6)

- Asistente de primer arranque: crear el administrador **y configurar el centro** (nombre, horario, zona horaria).
- Pantalla de cambio de contraseña obligatorio (el servidor ya lo exige).
- Cierre de sesión por inactividad.
- Empaquetar la fuente Roboto; decidir cómo se muestran los íconos SVG (no son nativos en JavaFX).
- Accesibilidad: contraste, tamaño de texto, navegación con teclado.
- Mostrar los mensajes de `ValidacionException` tal cual: están escritos para el usuario.

## Calidad (Etapa 7)

- Cobertura de pruebas y umbral mínimo en la integración continua.
- SpotBugs y Checkstyle.
- Escaneo de vulnerabilidades de dependencias.
- Pruebas de la interfaz (TestFX).

## Empaquetado (Etapa 8)

- Instalador con `jpackage` y runtime propio con `jlink`.
- No fusionar Bouncy Castle en un JAR único (es un JAR firmado).
- Configuración y logs en la carpeta del usuario, no junto al programa.
- Versionado y actualización de la aplicación.

## Cosas ya decididas que se pueden revertir

- Argon2id en lugar de BCrypt (no había datos que migrar).
- Los pacientes necesitan cédula.
- Franjas de duración fija en todo el centro.
