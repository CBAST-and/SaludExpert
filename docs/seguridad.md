# Seguridad (Etapa 4)

Este documento explica qué protege el sistema, qué decisiones se tomaron y qué queda pendiente.
Las reglas están en `com.saludxpert.seguridad` (piezas básicas) y `com.saludxpert.servicios` (casos de uso).

## Qué cambió respecto a la v1

| Problema de la v1 | Cómo queda en la v2 | Hallazgo |
|---|---|---|
| Registrarse y luego no poder entrar (tablas distintas) | Cuenta y perfil se crean juntos en una transacción; el login lee de la misma tabla | H-01 |
| Doctores, recepcionistas y administradores sin forma de entrar | Un solo login para todos; el administrador se crea en el primer arranque | H-02 |
| El rol dependía del sufijo del correo | El rol está en la base de datos y lo fija el sistema; registrarse con `x@admin.saludxpert.com` crea un paciente | H-03 |
| Contraseña mínima: "no vacía" | Política de contraseñas (ver abajo) | H-07 |
| Contraseña inicial de la recepcionista = su teléfono | Contraseña temporal aleatoria y cambio obligatorio al entrar | H-07 |
| Mensajes distintos para correo inexistente y clave incorrecta | Siempre el mismo mensaje | H-07 |
| Sin límite de intentos | Bloqueo de 15 minutos tras 5 fallos | H-07 |
| Cualquiera veía datos de salud; sin registro de accesos | Acceso por rol (ver abajo) y auditoría de consultas clínicas | H-04 (ficha), H-11 |
| Errores de base de datos ocultos | Se propagan; si no se puede auditar un acceso clínico, no se entregan los datos | H-06 |

## Contraseñas

Reglas para una contraseña nueva (`PoliticaPassword`):

- Al menos 10 caracteres y como máximo 72 bytes. BCrypt ignora todo lo que pase de 72 bytes, así que
  permitirlo sería engañar a quien escribe una clave larga. Una prueba lo verifica con la biblioteca real.
- Debe combinar letras y números.
- No puede estar en una lista corta de contraseñas comunes ni contener el nombre de usuario del correo.

Se guardan con BCrypt (coste 12, unos 280 ms por verificación). `PasswordHash` solo admite el formato
`$2a$`, que es el que la biblioteca (jBCrypt, la misma de la v1) genera y sabe verificar; los hashes de la v1
siguen siendo válidos. Las contraseñas temporales (12 caracteres aleatorios, sin caracteres que se confunden)
se muestran una sola vez al administrador y no se guardan en ningún sitio.

## Inicio de sesión y bloqueo

- **No se revela qué correos existen.** Correo inexistente, malformado, cuenta desactivada y contraseña
  incorrecta dan el mismo mensaje. Cuando el correo no existe se hace igualmente una verificación falsa para que
  el tiempo de respuesta no lo delate (medido con el coste real: 282 ms frente a 277 ms).
- **Bloqueo:** 5 intentos fallidos bloquean la cuenta 15 minutos. Mientras está bloqueada no se suman más
  intentos, y solo quien escribe la contraseña correcta recibe el aviso de bloqueo. Al vencer, el contador
  empieza de cero.
- Un login correcto borra los intentos fallidos. Cambiar la contraseña con una "actual" incorrecta también cuenta
  como intento fallido, para que una sesión abandonada no sirva para adivinar la clave.
- Todo queda en la auditoría, sin contraseñas y sin copiar el correo que alguien escribió si no existe.

## Quién puede qué

Una sola tabla, en `Autorizacion.java`. Se aplica el mínimo privilegio:

| | Paciente | Doctor | Recepción | Administrador |
|---|---|---|---|---|
| Agendar, ver y cancelar sus citas | sí | | | |
| Ver su agenda y atender citas | | sí | | |
| Ver todas las citas, agendar y cancelar por otros | | | sí | |
| Ver datos básicos de pacientes | | | sí | no |
| Ver la ficha clínica | solo la suya | solo de pacientes con cita no cancelada | no | no |
| Gestionar doctores, recepcionistas, especialidades y cuentas | | | | sí |
| Ver la auditoría | | | | sí |
| Cambiar su propia contraseña | sí | sí | sí | sí |

Las pantallas no deciden permisos: cada servicio recibe la `Sesion` y verifica con `sesion.exigir(permiso)`.
Un doctor sin cita con el paciente recibe el mismo error exista o no el paciente.

## Auditoría

Queda registrado: inicios de sesión (correctos y fallidos), cambios y restablecimientos de contraseña, altas,
activaciones y desactivaciones de cuentas, la creación del primer administrador y **cada consulta de una ficha
clínica por parte de un doctor**. Es un registro de solo agregar. El detalle nunca incluye contraseñas ni datos
de salud. Las consultas clínicas se auditan en modo obligatorio: si falla el registro, no se entrega el dato.

## Primer administrador

El esquema no trae ninguna cuenta ni contraseña conocida (la v1 mencionaba `admin` / `admin123`). Al primer
arranque, `PrimerArranqueServicio.necesitaConfiguracionInicial()` indica si hay que mostrar un asistente
(Etapa 6) que crea el primer administrador con una contraseña elegida por la persona. Después de eso, ese
servicio ya no permite crear otro.

## Limitaciones y decisiones para revisar

- **Bloqueo por cuenta.** Alguien que conozca el correo de otra persona puede bloquearle la cuenta 15 minutos
  escribiendo claves erróneas. Es el costo habitual de este tipo de bloqueo; el administrador puede reactivar
  la cuenta (`CuentasServicio.reactivar`) y el bloqueo expira solo.
- **jBCrypt es una biblioteca antigua.** Se conserva para que los hashes de la v1 sigan valiendo y porque
  funciona bien; si quieres una más mantenida (por ejemplo `at.favre.lib:bcrypt`), el cambio queda dentro de
  `PasswordService`.
- **Las contraseñas pasan como `String`.** JavaFX entrega el campo de contraseña como texto, así que no se
  pueden borrar de memoria con certeza después de usarlas.
- **Sin cierre por inactividad.** La sesión vive en memoria mientras la aplicación esté abierta. El cierre
  automático tras unos minutos sin actividad es una función de interfaz y se agrega en la Etapa 6.
- **Datos clínicos sin cifrado por campo (H-11, parcial).** Ya hay control de acceso por rol, relación doctor-paciente
  y auditoría. Falta, y depende de cómo se despliegue: conexión cifrada a la base (`sslMode=REQUIRED`, ver
  `config/application.example.properties`), cifrado de disco del servidor y un usuario de base de datos con
  privilegios mínimos (Etapa 8). El cifrado por campo exige manejar claves y se deja fuera a propósito.
- **Primer arranque con dos instancias a la vez.** Si dos personas abren el asistente exactamente a la vez en
  equipos distintos, podrían crearse dos administradores. Es poco probable y no abre ninguna puerta.
- **Correos de rol.** Un paciente puede registrarse con `algo@doctor.saludxpert.com`. No da ningún privilegio, pero
  si se quiere evitar la confusión se puede bloquear esos dominios en el registro.
- **Restricción de tipo de documento.** Ver la nota sobre la cédula obligatoria en `docs/esquema.md`.
