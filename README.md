# SaludXpert v2

Gestión de citas médicas. *Citas rápidas, salud eficiente.*

Reconstrucción por etapas de SaludXpert (v1, Java Swing y NetBeans) con Maven,
JavaFX y una arquitectura por capas, manteniendo el diseño original.

## Estado

Etapas 0 y 1 completadas: el proyecto compila y abre una ventana de arranque
con el tema y los logos originales. Las pantallas funcionales llegan en etapas
posteriores.

## Requisitos

- JDK 21 o superior
- Maven 3.9 o superior (o el Maven integrado de tu IDE)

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
src/main/java/com/saludxpert/     código Java
src/main/resources/com/saludxpert/
    css/                          tokens de diseño y tema
    images/ icons/                recursos originales
database/legacy/                  esquema reconstruido de la v1
docs/                             línea base de diseño y mapeo de recursos
```

## Licencia

Apache License 2.0 (pendiente de agregar el archivo LICENSE).
