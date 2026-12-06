# Esquema de base de datos

Las migraciones están en `src/main/resources/db/migration` y las aplica Flyway al arrancar.

## Cómo se manejan las migraciones mientras no hay base real

Hoy **no existe ninguna base de datos real**, así que `V1__esquema_base.sql` y `V2__datos_iniciales.sql` se
editan directamente en lugar de apilar parches (`V3`, `V4`...). Para probar un cambio basta recrear las bases con
`database/dev/recrear_bases.sql`.

**El día que se cree la base de producción (o cualquier base con datos que importen), V1 y V2 se congelan**: Flyway
detecta si cambian y se niega a continuar. Desde ese momento, todo cambio de esquema va en una migración nueva.
Ver `docs/pendientes.md` para la lista de cosas que conviene resolver antes de congelar.

## Diagrama

```mermaid
erDiagram
    usuarios ||--o| pacientes : "perfil"
    usuarios ||--o| doctores : "perfil"
    usuarios ||--o| recepcionistas : "perfil"
    especialidades ||--o{ doctores : "tiene"
    pacientes ||--o{ citas : "reserva"
    doctores ||--o{ citas : "atiende"
    doctores ||--o{ horario_doctor : "horario propio"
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
    centro {
        tinyint id PK "siempre 1"
        varchar nombre
        smallint duracion_franja_min
        int antelacion_minima_min
        smallint dias_max_anticipacion
        smallint horas_limite_cancelacion
        smallint max_citas_pendientes
        varchar zona_horaria
    }
    horario_centro {
        tinyint dia_semana "1 lunes a 7 domingo"
        time desde
        time hasta
    }
    dias_cerrados {
        date fecha PK
        varchar motivo
    }
```

## El horario es un dato del centro, no del código

Cada centro médico configura (y el administrador edita desde la aplicación):

| Dato | Dónde | Valor sembrado |
|---|---|---|
| Duración de cada cita | `centro.duracion_franja_min` | 30 minutos |
| Antelación mínima para pedir una cita | `centro.antelacion_minima_min` | 60 minutos |
| Días máximos de anticipación | `centro.dias_max_anticipacion` | 90 días |
| Horas límite para que un paciente cancele o mueva su cita | `centro.horas_limite_cancelacion` | 2 horas |
| Citas pendientes que puede tener un paciente | `centro.max_citas_pendientes` | 3 |
| Zona horaria (de ella salen "hoy" y "ahora") | `centro.zona_horaria` | America/Santo_Domingo |
| Horas de atención por día de la semana (varios tramos por día) | `horario_centro` | Lun-Vie 8:00-17:00, Sáb 8:00-12:00 |
| Días cerrados (feriados, mantenimiento) | `dias_cerrados` | ninguno |
| Horario propio de un doctor | `horario_doctor` | ninguno (usa el del centro) |

Un doctor sin filas en `horario_doctor` atiende en el horario del centro; con filas, solo atiende esos días y
horas, siempre dentro del horario del centro. Las franjas se generan desde el inicio de cada tramo, cada
`duracion_franja_min`, y una cita solo se ofrece si cabe entera antes del fin del tramo. La lógica está en
`Disponibilidad.java` (función pura, probada con muchos casos de borde).

Los valores sembrados son un punto de partida razonable, no un horario oficial.

## Restricciones importantes

- `usuarios.correo` único (sin distinguir mayúsculas); `cedula` única por tipo de perfil; formatos de cédula (11
  dígitos) y teléfono (10) exigidos por la base además de por la aplicación.
- `citas`: único por (doctor, fecha, hora) y por (paciente, fecha, hora) mientras la cita no esté cancelada
  (`slot_ocupado`). Una cancelada libera la franja.
- Las cuentas no se borran: se desactivan (`activo = 0`).
- `centro` tiene una sola fila (`id = 1`).

## Decisiones que conviene revisar

- **Unidades.** Estatura en centímetros y peso en libras (`peso_lb`).
- **Cambiar la duración de la franja con citas pendientes** está prohibido, porque las citas no guardan su
  duración y se podrían solapar. Cambiar el horario, en cambio, no toca las citas ya reservadas.
- **Cédula obligatoria para pacientes.** Como en la v1, todo paciente necesita cédula de 11 dígitos. Eso deja fuera a
  menores de edad y extranjeros. Si hay que atenderlos, hay que decidir qué documento aceptar; el cambio es solo
  `Cedula.java` y el esquema.
- **`edad` en doctores y recepcionistas.** Se conserva porque el formulario original la pedía, pero envejece; lo más
  sano sería guardar fecha de nacimiento.
- **Un día termina a más tardar a las 23:59**, y los tramos no cruzan la medianoche.
- **Primer administrador.** No se crea con SQL para no dejar una contraseña conocida en el repositorio.
