# SaludXpert v2: estado del proyecto

Documento de traspaso. Fecha de corte: 13 de diciembre de 2026. Léelo antes de tocar nada.

## 1. Qué es y dónde está

- Reconstrucción por etapas de SaludXpert (gestión de citas médicas, escritorio) a partir de la v1 (Java Swing + NetBeans).
- Repositorio: `github.com/CBAST-and/SaludExpert`. Rama de trabajo: `refactor/v2`. La v1 original está intacta en la etiqueta `v1-legacy`.
- Stack: Java 21, JavaFX 21 (pantallas en código, CSS con los colores originales), Maven, MySQL 8 / MariaDB 10.5+, HikariCP, Flyway, Argon2id (Bouncy Castle), JUnit 5.
- Quien lo desarrolla trabaja en Windows con VS Code y PowerShell. **Todavía no existe ninguna base de datos real** (se creará al final; ver sección 7).

## 2. Resumen en una línea

Capa de datos, seguridad, reglas de negocio y servicios: **terminadas y probadas**. Interfaz (Etapa 6): **un primer avance escrito y compilado, sin verificar visualmente y sin entregar**, más la pantalla de registro de pacientes y el paso 2 del asistente de primer arranque (configurar el centro), escritos después y todavía sin compilar ni ejecutar.

| Etapa | Contenido | Estado |
|---|---|---|
| 0 y 1 | Fork, línea base de diseño, Maven, JavaFX, tokens de diseño | Terminada |
| 2 | Esquema, migraciones Flyway, configuración, pool de conexiones | Terminada |
| 3 | Dominio tipado y repositorios | Terminada |
| 4 | Autenticación, permisos por rol, sesión, auditoría, primer administrador | Terminada |
| 5 | Citas y horario del centro configurable; Argon2id | Terminada |
| 5b | Directorio, búsqueda de pacientes, especialidades, personal, perfil, doctor cancela | Terminada |
| 6 | Interfaz | **En curso** (primer avance, ver sección 5) |
| 7 | Calidad: CI, SpotBugs/Checkstyle, cobertura, escaneo de dependencias, pruebas de interfaz | Pendiente |
| 8 | Empaquetado: `jlink` + `jpackage`, instalador, versionado | Pendiente |
| 9 | Funciones nuevas (recordatorios, notas de consulta, reportes...) | Pendiente |

## 3. Arquitectura y módulos

Paquete raíz `com.saludxpert` (110 clases de producción; ver en la sección 8 el aviso sobre la copia local). Las dependencias van siempre hacia abajo: la interfaz solo conoce `servicios`; los servicios, `dominio`, `datos` y `seguridad`; solo `datos` y `db` conocen SQL.

| Paquete | Qué hace | Clases clave |
|---|---|---|
| `config` | Configuración por capas (valores por defecto, `~/.saludxpert/`, `config/application.local.properties`, `SALUDXPERT_CONFIG`, variables de entorno `SALUDXPERT_DB_*`) | `AppConfig`, `DatabaseConfig` |
| `db` | Pool (`Database`), JDBC seguro con transacciones y errores tipados (`Jdbc`, `ClaveDuplicadaException`), migraciones | `Database`, `Jdbc`, `Migrations` (única clase que conoce Flyway) |
| `dominio` | Entidades, enums y objetos de valor que se validan al construirse; no dependen de la base de datos | `Correo`, `Cedula`, `Telefono`, `PasswordHash`, `NuevoPaciente`, `ConfiguracionCentro`, `TramoHorario`, `Disponibilidad` (cálculo puro de franjas), `EstadoCita` |
| `datos` | Repositorios: la única capa que escribe SQL (todo parametrizado) | `Usuario`, `Paciente`, `Doctor`, `Recepcionista`, `Especialidad`, `Cita`, `Centro`, `HorarioDoctor`, `Auditoria` + `Repositorio` |
| `seguridad` | Argon2id, política de contraseñas, matriz de permisos, sesión | `PasswordService`, `PoliticaPassword`, `Autorizacion`, `Permiso`, `Sesion` |
| `servicios` | Casos de uso; cada uno recibe la `Sesion` y verifica el permiso | ver tabla de abajo |
| `ui` | Raíz de composición, arranque, navegación | `Servicios`, `Arranque`, `Navegador` |
| `ui.vm` | Lógica de pantallas, sin controles (se prueba sola) | `LoginViewModel`, `PrimerArranqueViewModel`, `CambioPasswordViewModel`, `RegistroViewModel`, `ConfiguracionCentroViewModel`, `Resultado` |
| `ui.vistas` | Pantallas JavaFX construidas en código | `VistaCarga`, `VistaLogin`, `VistaRegistro`, `VistaPrimerArranque`, `VistaConfiguracionCentro`, `VistaCambioPassword`, `VistaPanelPrincipal`, `VistaError`, `Componentes` |

Servicios disponibles (`com.saludxpert.servicios`):

| Servicio | Para qué | Quién |
|---|---|---|
| `AutenticacionServicio` | Iniciar sesión, cambiar contraseña | todos |
| `RegistroServicio` | Autorregistro de pacientes; alta de doctores y recepcionistas | público / admin |
| `PrimerArranqueServicio` | Crear el primer administrador (solo si no hay ninguno) | arranque |
| `CuentasServicio` | Desactivar (devuelve cuántas citas quedan sin atender), reactivar, restablecer contraseña | admin |
| `HorarioServicio` | Configuración del centro, horario, días cerrados, horario propio de doctores | leer: todos; editar: admin |
| `CitaServicio` | Disponibilidad, agendar, cancelar, reprogramar, iniciar y finalizar atención | según rol |
| `DirectorioServicio` | Especialidades y doctores activos (solo datos públicos) | todos |
| `PacienteServicio` | Buscar pacientes (texto mínimo, tope de 50, datos básicos) | recepción |
| `FichaPacienteServicio` | Ver ficha: completa (paciente, o doctor con cita) o básica (recepción) | según rol |
| `PerfilServicio` | Editar el perfil propio | paciente, doctor, recepción |
| `EspecialidadServicio`, `PersonalServicio` | Gestionar especialidades y personal | admin |
| `AuditoriaServicio` | Registrar y consultar la auditoría | admin |

Decisiones de diseño que no se deben deshacer sin hablarlo:

1. **El rol vive en la base de datos** (`usuarios.rol`), nunca en el sufijo del correo (era el defecto H-03 de la v1).
2. **Contraseñas con Argon2id** (64 MiB, 3 pasadas, 1 hilo, formato PHC). `PasswordHash` solo acepta ese formato; los parámetros se suben cambiando `ParametrosArgon2.PRODUCCION` y los hashes se actualizan al iniciar sesión.
3. **Contraseña temporal = acceso limitado en el servidor**: con `Sesion.debeCambiarPassword` solo se permite cambiar la contraseña (no depende de la pantalla).
4. **El horario es un dato del centro** (tablas `centro`, `horario_centro`, `horario_doctor`, `dias_cerrados`), no una constante. La zona horaria del centro define "hoy" y "ahora".
5. **La base impide la doble reserva** (restricción única por doctor/fecha/hora y por paciente/fecha/hora mientras la cita no esté cancelada); las cancelaciones y cambios de estado son condicionales.
6. **Mínimo privilegio**: el admin no ve datos de pacientes; recepción solo datos básicos; un doctor solo la ficha clínica de pacientes con cita no cancelada, y esa consulta se audita de forma obligatoria (si no se puede auditar, no se entrega el dato).
7. **Las cuentas no se borran, se desactivan.** A un doctor desactivado no se le agendan citas.
8. **Migraciones consolidadas**: `V1__esquema_base.sql` y `V2__datos_iniciales.sql` se editan directamente mientras no exista una base real; al crear la de producción se congelan y todo cambio va en `V3`, `V4`...
9. **Los errores no se ocultan**: nada de "éxito" falso; los mensajes de `ValidacionException` están escritos para mostrarse al usuario.

## 4. Qué quedó terminado y cómo se comprobó

- 316 pruebas escritas (196 necesitan base de datos y 120 no). El último recorrido **completo** fue de 295 pruebas (todas las anteriores a la interfaz): 295 correctas, contra MariaDB. Las 9 primeras pruebas de la interfaz (`ViewModelsTest`) pasan por separado; las 6 del registro (`elRegistro...`) y las 6 de la configuración del centro (`laConfiguracionDelCentro...`, `guardarElCentro...`, `elSelectorDeZonasHorarias...`) están escritas pero **no se han ejecutado**, y no se ha repetido el recorrido completo.
- Además de pasar, se verificó que las pruebas **detectan errores**: se introdujeron a propósito unos 60 errores (permisos, bloqueo de cuentas, horarios, reglas de citas, hashes, transacciones, búsquedas) y cada uno hizo fallar al menos una prueba.
- Argon2id se comprobó contra un vector de referencia oficial del proyecto Argon2 (prueba permanente `coincideConElVectorDeReferenciaDeArgon2id`).
- Defectos de la v1 cerrados: H-01 a H-07 y H-09 a H-11 (parcial H-11: ver `docs/seguridad.md`). Detalle por hallazgo en `docs/seguridad.md`.

## 5. Etapa 6 (interfaz): lo que hay y lo que no

**Escrito y compilado** (en el directorio de trabajo; ver sección 10 para el paquete): pantalla de carga con barra de progreso, pantalla de error con "Reintentar", asistente de primer arranque (crear administrador), inicio de sesión, cambio de contraseña obligatorio y un panel principal **provisional** (cabecera + mensaje). Diseño: degradado `#5479EB` a `#CA6CE6`, logo, íconos y la ilustración originales, colores y hover del original (tokens en `css/tokens.css`).

**Escrito, sin compilar ni ejecutar (13 de diciembre de 2026):** pantalla de **registro de pacientes** (`VistaRegistro` + `RegistroViewModel`), conectada al enlace "Regístrate" de `VistaLogin` mediante `Navegador.mostrarRegistro`. Pide correo, contraseña y confirmación, nombre, apellido, cédula, teléfono, género y fecha de nacimiento, y ofrece como opcionales estatura (cm), peso (libras), tipo de sangre, seguro, dirección, enfermedades y antecedentes. El `ViewModel` solo convierte lo escrito en tipos del dominio (las reglas siguen en `dominio` y en `RegistroServicio`). Al crear la cuenta vuelve al login con el aviso "Cuenta creada. Ahora inicia sesión.". Cambios de apoyo: `Componentes.campoSinIcono`, `FormularioDeEntrada` (el formulario ocupa el alto disponible), estilos `sx-selector`, `sx-scroll` y `.sx-campo .content` en `theme.css`, y la captura `8-registro` en `CapturaDePantallas`. Se asumió la misma ventana de 860x670 del login (el original medía 410x670, ver `docs/design-baseline.md`), con los campos en un área con desplazamiento.

**Escrito, sin compilar ni ejecutar (13 de diciembre de 2026, segundo avance del día):** paso 2 del asistente de primer arranque, **configurar el centro** (`VistaConfiguracionCentro` + `ConfiguracionCentroViewModel`). Al crear el administrador, `Navegador` inicia su sesión con las credenciales recién escritas (sin pedirlas otra vez), lee la configuración y el horario sembrados en `V2` y muestra el formulario: nombre, zona horaria (selector Región/Ciudad), duración de la franja, antelación mínima, días máximos de anticipación, horas límite de cancelación, citas pendientes por paciente y un tramo de atención por día (casilla y `HH:mm`). "Guardar y continuar" llama a `HorarioServicio.establecerHorarioCentro` y luego a `actualizarConfiguracion` (dos llamadas, no una transacción: si la segunda falla, el horario ya quedó y reintentar es seguro); "Omitir por ahora" deja lo sembrado. En ambos casos pasa al panel principal con esa sesión; si algo falla al preparar el paso 2, vuelve al inicio de sesión como antes. Los días con más de un tramo conservan los tramos adicionales al guardar (el formulario edita solo el primero). El `ViewModel` solo convierte texto en tipos del dominio; las reglas siguen en `ConfiguracionCentro`, `TramoHorario` y `HorarioServicio`. Cambios de apoyo: el paso 1 ahora dice "Paso 1 de 2" y `CapturaDePantallas` suma la captura `9-configuracion-centro`.

**No verificado todavía:**
- No se ha ejecutado `CapturaDePantallas` (dibuja cada pantalla en un PNG): no se ha mirado cómo se ve nada, y esto incluye el registro (el aspecto de `ComboBox`, `DatePicker` y `TextArea` con los estilos nuevos es una suposición) y la configuración del centro (`CheckBox`, el selector de zonas y siete filas de horario en unos 320 px de ancho también son una suposición).
- No se ha recorrido el flujo completo (arranque, primer administrador, configuración del centro, login, cambio de contraseña, panel) contra una base. En particular, el inicio de sesión automático tras crear el administrador solo existe en código.
- Se asumió que la ventana de login mide 860x670 (dos paneles de 430); no se confirmó contra el original. Roboto no está empaquetada (se usa la del sistema).

## 6. Qué falta, exactamente (en orden)

**Etapa 6, avance siguiente (cerrar lo ya escrito):**
1. Ejecutar `CapturaDePantallas` bajo Xvfb, revisar los 8 PNG y corregir el diseño.
2. Recorrer el flujo completo contra MariaDB local (incluido registrarse y luego iniciar sesión) y corregir lo que falle.
3. Ejecutar el recorrido completo de 310 pruebas.

**Etapa 6, pantallas que no existen:**
4. ~~Registro de pacientes~~ **Hecho el 13 de diciembre de 2026** (sin compilar ni ejecutar; ver sección 5). El enlace "Regístrate" de `VistaLogin` ya está activo.
5. Asistente de primer arranque, paso 2: configurar el centro (nombre, zona horaria, duración de franja, horario semanal).
6. Pantallas de **paciente**: elegir doctor y franja y agendar, mis citas (cancelar/reprogramar), mi perfil.
7. Pantallas de **doctor**: agenda del día, iniciar/finalizar atención, cancelar con motivo, ficha del paciente, mi teléfono.
8. Pantallas de **recepción**: citas del día, buscar paciente, agendar/reprogramar/cancelar por un paciente.
9. Pantallas de **administrador**: configuración del centro, horario y días cerrados, horario por doctor, personal (listar/editar/desactivar/restablecer contraseña), especialidades, auditoría.
10. Transversales: cierre de sesión por inactividad, empaquetar la fuente Roboto, decidir cómo mostrar los íconos SVG (JavaFX no los dibuja de forma nativa; hay 57 en `resources/.../icons`), accesibilidad.
11. Una prueba de la lógica (`ViewModel`) por cada pantalla nueva; las ventanas no se prueban a mano.

**Etapas 7, 8 y 9:** ver tabla de la sección 2 y `docs/pendientes.md` (lista completa de lo que se difirió a propósito, ordenada por cuándo conviene resolverlo).

## 7. Comandos

Todos desde la raíz del repo, en PowerShell.

```powershell
# Ejecutar la aplicación
mvn javafx:run

# Crear o actualizar las tablas sin abrir la interfaz
mvn compile exec:java@migrate

# Pruebas sin base de datos (108): dominio, seguridad, configuración, lógica de pantallas.
# Las 196 que usan base de datos se omiten solas si no hay variables definidas.
mvn test

# Una clase o un método
mvn test -Dtest=DisponibilidadTest
mvn test -Dtest=CitaServicioTest#unPacienteAgendaYLaFranjaDejaDeEstarDisponible

# TODAS las pruebas (304). Requiere una base vacía cuyo nombre TERMINE EN _test (la prueba borra sus tablas)
mysql -u root -p < database/dev/recrear_bases.sql      # antes, cambia la contraseña dentro del script
$env:SALUDXPERT_TEST_DB_URL = "jdbc:mysql://localhost:3306/saludxpert_test"
$env:SALUDXPERT_TEST_DB_USER = "saludxpert"
$env:SALUDXPERT_TEST_DB_PASSWORD = "tu-contraseña"
mvn test
```

Configuración local (sin secretos en Git): copiar `config/application.example.properties` a `config/application.local.properties`.

**Cómo se verificó en el entorno de trabajo (sin Maven ni Flyway):** `javac` + consola de JUnit sobre MariaDB, con un sustituto de Flyway que ejecuta los `V*.sql` en orden (`tools/verificacion-local/Flyway.java`, **no es Flyway**: no pasa por el código real de migraciones). Paquetes de Ubuntu usados: `openjdk-21-jdk-headless openjfx libhikaricp-java libslf4j-java libmariadb-java libbcprov-java junit5 mariadb-server xvfb imagemagick`. Ver la sección 8 para lo que eso no cubre.

## 8. Lo que NO está verificado

- **Maven y Flyway reales:** nunca se ejecutaron. La primera vez que se corra `mvn test` o `mvn compile exec:java@migrate` es la prueba de verdad.
- **Versiones de dependencias sin resolver:** HikariCP 5.1.0, Flyway 10.17.0, mysql-connector-j 9.1.0, slf4j 2.0.13, logback 1.5.6, Bouncy Castle 1.78.1 (se probó con la 1.77 del sistema), JUnit 5.11.3, exec-maven-plugin 3.5.0, javafx-maven-plugin 0.0.8, JavaFX 21.0.5 (se compiló contra OpenJFX 11). Si Maven rechaza alguna versión, corregir el número en `pom.xml`.
- **MySQL:** todo se probó con MariaDB (sintaxis compatible). Con MySQL 9.x, Flyway 10.17 puede avisar de versión nueva (solo un aviso); se recomienda MySQL 8.4 LTS.
- **Interfaz:** ver sección 5.
- **Copia local incompleta (detectado el 13 de diciembre de 2026):** `ui/Servicios.java` importa `DirectorioServicio`, `PacienteServicio`, `PerfilServicio`, `EspecialidadServicio` y `PersonalServicio` (etapa 5b), pero esas clases no existen en `src/main/java/com/saludxpert/servicios/` de esta carpeta (tampoco sus pruebas). Mientras no se apliquen, el proyecto no compila. Aplicar el paquete `etapa5b` antes de ejecutar nada de lo anterior.
- **Sin pruebas:** el cierre de la aplicación (`Navegador.salir`), el arrastre de ventanas sin bordes, el comportamiento con varios monitores.
- **Tiempo del login con Argon2id:** la igualación de tiempos (correo inexistente frente a existente) se midió con BCrypt (282 ms frente a 277 ms); el mecanismo es el mismo, pero no se volvió a medir.

## 9. Decisiones que le tocan al dueño del proyecto

Detalle en `docs/pendientes.md` y `docs/esquema.md`. Las que bloquean o cambian el esquema conviene resolverlas **antes de crear la base real**:

- ¿Qué documento acepta un paciente? Hoy cédula de 11 dígitos (excluye menores y extranjeros).
- ¿`edad` o fecha de nacimiento en doctores y recepcionistas?
- ¿Las citas guardarán su duración (citas de duración distinta; cambiar la franja con citas pendientes)?
- ¿Se harán notas de consulta, ausencias de doctores, estado "no asistió", recordatorios? (cada uno implica tablas nuevas)
- Las medidas: estatura en cm y peso en **libras** (confirmado).

## 10. Entrega de cambios

El trabajo se entrega como **paquetes de cambios** (`saludxpert-v2-etapaN.zip`) que se extraen sobre la raíz del repo:

```powershell
Expand-Archive -Force "$HOME\Downloads\saludxpert-v2-etapaN.zip" -DestinationPath .
git add -A; git commit -m "refactor: etapa N"; git push
```

Entregados: `etapa1`, `etapa2`, `etapa3`, `etapa4`, `etapa5` y `etapa5b`. En la etapa 5 hubo que **borrar** antes de extraer: `src/main/resources/db/migration/V2__especialidades_iniciales.sql`, `.../V3__peso_en_libras_y_formatos.sql` y la carpeta `database/legacy`.

**Pendiente de entregar:** el primer avance de la interfaz (sección 5), la pantalla de registro de pacientes y este documento van en `saludxpert-v2-etapa6a-en-progreso.zip`. Contiene `ESTADO.md`, `tools/verificacion-local/`, `src/main/java/com/saludxpert/App.java` (reescrita) y `ui/`, los CSS y `src/test/java/com/saludxpert/ui/`. **No** es una entrega verificada.

## 11. Convenciones del proyecto

- Código fuertemente tipado: sin tipos dinámicos (`var`, `Object` genérico); modelos como `record` y `enum`; archivos completos, no fragmentos.
- Nombres de dominio y mensajes al usuario en español; técnicos (`Jdbc`, `Database`) en inglés. Sin emojis en código, mensajes ni documentos.
- Toda validación de datos vive una sola vez, en `dominio`. Todo SQL, parametrizado y solo en `datos`/`db`.
- Cada servicio verifica permisos con `sesion.exigir(...)`; las pantallas nunca deciden permisos.
- Una prueba por regla; las pruebas de seguridad se validan introduciendo el error a propósito y comprobando que fallan.
- Documentos académicos: Times New Roman 12 pt a doble espacio; nombrar entregas con "Avance", no "Semana".

## 12. Mapa de documentos

| Archivo | Contenido |
|---|---|
| `README.md` | Cómo ejecutar, base de datos, pruebas, estructura |
| `docs/arquitectura.md` | Capas, reglas y ejemplos de uso de los servicios |
| `docs/esquema.md` | Esquema, diagrama, horario configurable, política de migraciones |
| `docs/seguridad.md` | Qué protege el sistema, matriz de permisos y **pendientes de seguridad** |
| `docs/pendientes.md` | Todo lo diferido, por momento de resolución |
| `docs/design-baseline.md` | Paleta, tipografía, tamaños y recursos del diseño original |
| `docs/assets-mapping.csv` | Nombre original y nombre nuevo de cada imagen e ícono |
