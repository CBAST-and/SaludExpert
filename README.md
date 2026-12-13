# SaludXpert v2

Gestión de citas médicas. *Citas rápidas, salud eficiente.*

Reconstrucción por etapas de SaludXpert (v1, Java Swing y NetBeans) con Maven,
JavaFX y una arquitectura por capas, manteniendo el diseño original.

## Estado

| Etapa | Estado |
|---|---|
| 0 y 1. Base y build neutral | Completadas |
| 2. Base de datos, migraciones y configuración | Completada |
| 3. Dominio y capa de datos | Completada |
| 4. Seguridad, sesión y permisos | Completada |
| 5. Citas y horario del centro configurable | Completada |
| 5b. Servicios de apoyo (directorio, búsqueda, personal, perfil) | Completada |
| 6 a 9 | Pendientes |

Las pantallas funcionales llegan en etapas posteriores. Hoy la aplicación abre una
ventana de arranque con el tema y los logos originales.

## Requisitos

- JDK 21 o superior
- Maven 3.9 o superior (o el Maven integrado de tu IDE)

## Base de datos

Necesitas MySQL 8.x (recomendado 8.4 LTS) o MariaDB 10.5 o superior. Para crear (o recrear desde cero) las bases de
desarrollo y de pruebas hay un script: edita la contraseña dentro de `database/dev/recrear_bases.sql` y ejecútalo.

```bash
mysql -u root -p < database/dev/recrear_bases.sql
```

Las tablas y los datos iniciales (especialidades, configuración y horario del centro) se crean solos al arrancar la
aplicación. Mientras el esquema siga cambiando, no hay que migrar nada: se vuelve a ejecutar el script y listo
(ver `docs/esquema.md`).

Copia `config/application.example.properties` como
`config/application.local.properties` y pon tu contraseña. Ese archivo no se sube
a Git. También puedes usar variables de entorno (`SALUDXPERT_DB_URL`,
`SALUDXPERT_DB_USER`, `SALUDXPERT_DB_PASSWORD`); la lista completa de dónde se
lee la configuración está en `src/main/resources/application.properties`.

Para crear o actualizar las tablas sin abrir la interfaz:

```bash
mvn compile exec:java@migrate
```

El esquema y las decisiones de diseño están en `docs/esquema.md`; la seguridad, en `docs/seguridad.md`; lo que queda por hacer, en `docs/pendientes.md`.

## Pruebas

```bash
mvn test
```

Las pruebas de configuración corren siempre. Las del esquema necesitan una base
vacía **cuyo nombre termine en `_test`** (la prueba borra sus tablas) y estas
variables; si no existen, se omiten:

```powershell
$env:SALUDXPERT_TEST_DB_URL = "jdbc:mysql://localhost:3306/saludxpert_test"
$env:SALUDXPERT_TEST_DB_USER = "saludxpert"
$env:SALUDXPERT_TEST_DB_PASSWORD = "tu-contraseña"
mvn test
```

## Ejecutar

```bash
mvn javafx:run
```

## Abrir en un IDE

Abre la carpeta como proyecto Maven. No hace falta ninguna configuración manual
de librerías.

- **IntelliJ IDEA:** File, Open, selecciona `pom.xml`.
- **VS Code:** instala Extension Pack for Java y abre la carpeta.
- **Eclipse:** File, Import, Existing Maven Projects.
- **NetBeans:** abre el proyecto; reconoce el `pom.xml`.

## Estructura

```
src/main/java/com/saludxpert/     código Java (config, db, dominio, datos, seguridad, servicios; ver docs/arquitectura.md)
src/main/resources/com/saludxpert/
    css/                          tokens de diseño y tema
    images/ icons/                recursos originales
src/main/resources/db/migration/ migraciones Flyway del esquema nuevo
config/                           ejemplo de configuración local
database/dev/                     script para recrear las bases de desarrollo y de pruebas
docs/                             línea base de diseño y mapeo de recursos
```

## Licencia

Apache License 2.0 (pendiente de agregar el archivo LICENSE).
