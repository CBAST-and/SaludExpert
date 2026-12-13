# Seguridad

Qué protege el sistema, qué decisiones se tomaron y qué queda pendiente. Las piezas están en
`com.saludxpert.seguridad` y los casos de uso en `com.saludxpert.servicios`.

Convención: lo que no quita funcionalidad y se puede dejar para cuando el software esté funcionando se anota
en la sección **Pendientes** de este archivo, no se descarta. Lo que no es de seguridad va en `docs/pendientes.md`.

## Qué cambió respecto a la v1

| Problema de la v1 | Cómo queda en la v2 | Hallazgo |
|---|---|---|
| Registrarse y luego no poder entrar (tablas distintas) | Cuenta y perfil se crean juntos en una transacción; el login lee de la misma tabla | H-01 |
| Doctores, recepcionistas y administradores sin forma de entrar | Un solo login para todos; el administrador se crea en el primer arranque | H-02 |
| El rol dependía del sufijo del correo | El rol está en la base de datos y lo fija el sistema | H-03 |
| Contraseña mínima: "no vacía" | Política de contraseñas y Argon2id | H-07 |
| Contraseña inicial de la recepcionista = su teléfono | Contraseña temporal aleatoria; el cambio se exige en el servidor | H-07 |
| Mensajes distintos para correo inexistente y clave incorrecta | Siempre el mismo mensaje y el mismo tiempo de respuesta | H-07 |
| Sin límite de intentos | Bloqueo de 15 minutos tras 5 fallos | H-07 |
| Cualquiera veía datos de salud y todas las citas | Acceso por rol, relación doctor-paciente y auditoría; cada paciente ve solo sus citas | H-04, H-11 |
| Errores de base de datos ocultos | Se propagan; si no se puede auditar un acceso clínico, no se entregan los datos | H-06 |
| Reservas duplicadas, sin reglas de horario | La base impide la doble reserva; las reglas de horario se validan en el servidor | H-05 |

## Contraseñas

**Algoritmo: Argon2id** (Bouncy Castle), con 64 MiB de memoria, 3 pasadas y 1 hilo (unos 200 ms por
verificación). Es la primera opción de OWASP; supera su mínimo (19 MiB, 2 pasadas, 1 hilo). Cambiamos desde
BCrypt, que usaba la v1, porque no había datos que migrar:

- Argon2id necesita mucha memoria, lo que encarece los ataques con GPU; BCrypt no.
- No corta la contraseña en 72 bytes (BCrypt sí, en silencio).
- Los parámetros viajan dentro del hash (formato estándar PHC): se pueden subir en el futuro y los hashes
  viejos se actualizan solos cuando la persona inicia sesión (`necesitaRehash`).

Garantías verificadas por pruebas: coincide con el vector de referencia oficial de Argon2id; un hash con
parámetros fuera de rango (por ejemplo, 9 GB de memoria) no verifica y no gasta memoria (sin ese tope, la
prueba termina con `OutOfMemoryError`); la comparación es de tiempo constante.

Reglas para una contraseña nueva (`PoliticaPassword`): de 10 a 128 caracteres, con letras y números, que no esté en
una lista corta de contraseñas comunes ni contenga el nombre de usuario del correo. Las contraseñas temporales (12
caracteres aleatorios, sin caracteres que se confunden) se muestran una sola vez al administrador y no se guardan.

## Inicio de sesión y bloqueo

- **No se revela qué correos existen.** Correo inexistente, malformado, cuenta desactivada y contraseña incorrecta dan
  el mismo mensaje. Si el correo no existe se hace igualmente una verificación falsa; medido con BCrypt la
  diferencia de tiempos fue de 282 ms frente a 277 ms, y el mecanismo es el mismo con Argon2id.
- **Bloqueo:** 5 intentos fallidos bloquean la cuenta 15 minutos. Mientras está bloqueada no se suman más intentos y solo
  quien escribe la contraseña correcta recibe el aviso. Al vencer, el contador empieza de cero.
- Cambiar la contraseña con una "actual" incorrecta también cuenta como intento fallido.
- **Contraseña temporal = acceso limitado, en el servidor.** Mientras la sesión tenga el cambio pendiente, lo único que
  permite cualquier servicio es cambiar la contraseña. No depende de que la pantalla lo haga cumplir.

## Quién puede qué

Una sola tabla, en `Autorizacion.java`. Se aplica el mínimo privilegio:

| | Paciente | Doctor | Recepción | Administrador |
|---|---|---|---|---|
| Agendar, reprogramar y cancelar sus citas | sí | | | |
| Ver su agenda, atender citas (iniciar y finalizar) y cancelar las suyas, con motivo | | sí | | |
| Ver todas las citas; agendar, reprogramar y cancelar las de otros | | | sí | |
| Buscar pacientes y ver sus datos básicos | | | sí | no |
| Ver la ficha clínica | solo la suya | solo de pacientes con cita no cancelada | no | no |
| Configurar el centro, el horario, los días cerrados y el horario de cada doctor | | | | sí |
| Gestionar doctores, recepcionistas, especialidades y cuentas | | | | sí |
| Ver la auditoría | | | | sí |
| Ver el directorio de especialidades y doctores (solo nombre y especialidad) | sí | sí | sí | sí |
| Editar su propio perfil | contacto y salud | teléfono | teléfono | no tiene perfil |
| Cambiar su propia contraseña | sí | sí | sí | sí |

**Mínima exposición de datos.** El directorio que ve cualquiera solo trae nombre y especialidad (`DoctorPublico`), nunca
cédula, teléfono, edad ni correo; solo el administrador ve los datos completos del personal. La búsqueda de pacientes
exige al menos 2 caracteres, devuelve como máximo 50 resultados y solo datos básicos. A un doctor desactivado no se le
muestra en el directorio ni se le pueden agendar citas.

Las pantallas no deciden permisos: cada servicio recibe la `Sesion` y verifica con `sesion.exigir(permiso)`.
Un paciente que pide una cita ajena o inexistente recibe el mismo error; un doctor sin cita con el paciente, también.

## Auditoría

Queda registrado: inicios de sesión (correctos y fallidos), cambios de contraseña, altas y bajas de cuentas, creación
del primer administrador, **cada consulta de una ficha clínica por un doctor**, cada cita agendada, cancelada o
reprogramada, los cambios de configuración, horario, días cerrados, especialidades y datos del personal, y cuando alguien
edita su perfil (se anota que hubo un cambio, nunca los valores). Es un registro de solo agregar. El detalle nunca
incluye contraseñas ni datos de salud. Las consultas clínicas se auditan en modo obligatorio: si falla el registro, no
se entrega el dato.

## Primer administrador

El esquema no trae ninguna cuenta ni contraseña conocida. Al primer arranque, `PrimerArranqueServicio` indica si hay que
crear el primer administrador (asistente visual en la Etapa 6) y solo funciona mientras no exista ninguno.

## Pendientes de seguridad

Ordenados de mayor a menor importancia. Ninguno quita funcionalidad; se atacan cuando el software esté funcionando.

**Antes de usar con datos reales de pacientes**
- **Conexión cifrada a la base de datos** (`sslMode=REQUIRED`, ya hay un ejemplo en `config/application.example.properties`)
  y **usuario de base de datos con privilegios mínimos** en producción (hoy el usuario de desarrollo lo puede todo
  porque las migraciones crean tablas). Etapa 8.
- **Cifrado de disco** del servidor de base de datos y de los respaldos. Es de despliegue, no de código.
- **Datos clínicos sin cifrado por campo** (H-11, parcial). Ya hay control de acceso, relación doctor-paciente y
  auditoría. El cifrado por campo exige manejar claves y se deja fuera a propósito hasta decidir cómo se gestionan.
- **Recuperación de contraseña por la propia persona.** Hoy solo el administrador puede restablecerla. Un "olvidé mi
  contraseña" por correo exige un servicio de correo.
- **Auditoría manipulable por quien tenga acceso a la base de datos.** Para un registro a prueba de manipulación habría
  que encadenar hashes o enviarlo a un almacenamiento aparte. También falta definir retención y rotación.

**Mejoras de endurecimiento**
- **Auditar las búsquedas de pacientes.** Hoy no se registran (devuelven solo datos básicos, con texto mínimo y tope de 50
  resultados). Si se quiere saber quién consultó a quién, es una línea más en `PacienteServicio.buscar`.
- **Cuentas de paciente desactivadas:** recepción todavía puede agendarles citas. Hoy no importa (no hay forma de desactivar
  pacientes desde la interfaz), pero hay que decidirlo si se agrega.
- **Doble factor (TOTP)** para administradores y doctores.
- **Cierre de sesión por inactividad.** Es de interfaz, Etapa 6.
- **Secreto de la base de datos en un archivo de texto** del usuario. Se puede pasar a un almacén del sistema
  (Windows Credential Manager, Keychain) en el empaquetado.
- **Pepper** (secreto del lado de la aplicación mezclado con la contraseña antes de Argon2id): descartado por ahora porque
  complica la rotación; se reevalúa si se decide cifrar campos y ya hay gestión de claves.
- **Revisar los parámetros de Argon2id** cada dos años o al cambiar el hardware objetivo. Subirlos es solo cambiar
  `ParametrosArgon2.PRODUCCION`: los hashes se actualizan al iniciar sesión.
- **Límite de frecuencia al reservar y cancelar** (hoy solo hay un máximo de citas pendientes por paciente, que ya
  evita acaparar franjas, pero no frena a alguien que reserve y cancele en bucle).
- **Escaneo de vulnerabilidades de dependencias** (OWASP Dependency-Check) en la integración continua. Etapa 7.
- **Firma del instalador** y comprobación de integridad. Bouncy Castle es un JAR firmado: al empaquetar hay que evitar
  fusionarlo en un solo JAR (rompe la firma). Etapa 8.
- **Revisar los logs al construir la interfaz:** que ningún nivel (ni DEBUG) escriba datos personales ni de salud.

**Limitaciones aceptadas (decisiones tomadas)**
- **El bloqueo es por cuenta**, así que quien conozca un correo puede bloquear esa cuenta 15 minutos. El administrador
  puede reactivarla y el bloqueo expira solo.
- **Las contraseñas pasan como `String`**: JavaFX entrega el campo de contraseña como texto y no se puede borrar de
  memoria con certeza.
- **Primer arranque con dos instancias a la vez:** podrían crearse dos administradores. Poco probable y sin riesgo real.
- **Correos de rol:** un paciente puede registrarse con `algo@doctor.saludxpert.com`. No da ningún privilegio; si se quiere
  evitar la confusión se puede bloquear esos dominios.
- **Un doctor cancela solo sus propias citas** y debe dar el motivo; no tiene el plazo que sí tiene el paciente.
- **Cédula obligatoria para pacientes** (ver `docs/esquema.md`).
