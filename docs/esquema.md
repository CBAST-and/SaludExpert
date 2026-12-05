# Esquema de base de datos (Etapa 2)

Las migraciones (V1 a V3) están en `src/main/resources/db/migration` y las aplica Flyway
al arrancar. **Nunca se edita una migración ya aplicada**: los cambios nuevos van
en un archivo nuevo (`V3__...sql`).

## Diagrama

```mermaid
erDiagram
    usuarios ||--o| pacientes : "perfil"
    usuarios ||--o| doctores : "perfil"
    usuarios ||--o| recepcionistas : "perfil"
    especialidades ||--o{ doctores : "tiene"
    pacientes ||--o{ citas : "reserva"
    doctores ||--o{ citas : "atiende"
    usuarios ||--o{ auditoria : "realiza"

    usuarios {
        bigint id PK
        varchar correo UK
        varchar password_hash
        enum rol
        bool activo
        bool debe_cambiar_password
        int intentos_fallidos
        datetime bloqueado_hasta
    }
    citas {
        bigint id PK
        bigint paciente_id FK
        bigint doctor_id FK
        date fecha
        time hora
        enum estado
        tinyint slot_ocupado
    }
```

## Qué cambia respecto a la v1 y qué hallazgo resuelve

| Cambio | Hallazgo |
|---|---|
| Tabla única `usuarios` con columna `rol`; los perfiles cuelgan de ella | H-01, H-02, H-03 |
| `intentos_fallidos` y `bloqueado_hasta` para limitar intentos de login | H-07 |
| `debe_cambiar_password` para contraseñas temporales | H-07 |
| Citas por id, no por nombre | H-05 |
| Restricción única por doctor, fecha y hora (y por paciente) que ignora citas canceladas | H-05 |
| Estados y género como `ENUM`; tipo de sangre, estatura y peso con `CHECK` | H-09 |
| V3: cédula de 11 dígitos y teléfono de 10 dígitos exigidos también por la base | H-09 |
| `correo` y `cedula` únicos | H-09 |
| Tabla `auditoria` | H-11 |
| Nada se borra: las cuentas se desactivan con `activo = 0` | integridad |
| Credenciales fuera del código, pool de conexiones, mensajes de error reales | H-06, H-08, H-10 |

## Decisiones que conviene revisar

- **Unidades.** La estatura se guarda en centímetros y el peso en libras (columna `peso_lb`, migración V3).
- **Cédula obligatoria para pacientes.** Como en la v1, todo paciente necesita cédula de 11 dígitos. Eso deja
  fuera a menores de edad y extranjeros. Si hay que atenderlos, hay que decidir qué documento aceptar; el
  cambio sería solo en `Cedula.java` y en una migración nueva.
- **`edad` en doctores y recepcionistas.** Se conserva porque el formulario original
  la pedía, pero envejece. Lo más sano sería guardar fecha de nacimiento.
- **Franjas de cita.** La base solo exige que la hora sea un `TIME`. La regla de
  franjas de 30 minutos entre 7:00 y 22:00 (las que ofrecía la v1) se aplicará en
  la capa de servicio en la Etapa 5.
- **Primer administrador.** No se crea con SQL para no dejar una contraseña conocida
  en el repositorio. La lógica está en `PrimerArranqueServicio` (Etapa 4); el asistente visual se hace en la Etapa 6.
- **Datos clínicos en texto plano.** `enfermedades` y `antecedentes` no están
  cifrados. Su protección (acceso por rol, auditoría) está en la Etapa 4; ver `docs/seguridad.md` para lo que sigue pendiente (H-11).

## Migrar datos de la v1

Solo si tienes datos reales que conservar: `database/legacy/migrar_datos_v1.sql`
(las instrucciones están al principio del archivo). Conserva los hashes BCrypt,
no duplica al repetirse y deja un informe de origen frente a destino. Omite, y lo
cuenta, lo que no se puede migrar con seguridad.
