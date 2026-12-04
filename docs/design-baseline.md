# Línea base de diseño (Etapa 0)

Valores extraídos del código original (Java Swing, paquete `Vista`). El objetivo
de la reconstrucción es mantener esta identidad visual. Los tokens viven en
`src/main/resources/com/saludxpert/css/tokens.css`.

## Paleta

| Token | Valor | Origen en el original |
|---|---|---|
| `-sx-primary` | `#5379EB` | 53 usos; color principal de la interfaz |
| `-sx-accent` | `#CC33FF` | Botones de registro del administrador (doctor, recepcionista, especialidad) |
| `-sx-status` | `#632F88` | Etiqueta de estado de cita en la pantalla del doctor |
| `-sx-surface` | `#FFFFFF` | 116 usos |
| `-sx-surface-alt` | `#F2F2F2` | Fondos de paneles |
| `-sx-border` | `#CCCCCC` | Bordes |
| `-sx-border-strong` | `#292B2D` | Bordes de los campos de texto del doctor |
| `-sx-ink` | `#333333` | Texto principal |
| `-sx-muted` | `#666666` | 58 usos; texto secundario |

### Colores del logo (`sxp_logo.png`)

Azul aproximado `#0878B8` y morado aproximado `#683898`. Son distintos del azul
de la interfaz (`#5379EB`); el morado del logo es el que se parece al acento
`#CC33FF` y al `#632F88` del original. Los valores del logo son estimados a
partir de los píxeles de la imagen, no un manual de marca.

## Tipografía

Roboto (título y texto) y Arial Narrow (etiquetas del perfil del paciente).
Tamaños más usados: 14, 12, 18, 13 y 48 (título de bienvenida).
El original dejaba `Dialog` (fuente por defecto de Swing) en 142 componentes;
no es una decisión de diseño y se reemplaza por Roboto.
Roboto no viene en Windows: en la Etapa 6 se empaqueta con la aplicación.

## Tamaños de ventana

| Pantalla | Tamaño |
|---|---|
| Inicio | 730 x 500 |
| Inicio de sesión | 430 x 670 |
| Registro | 410 x 670 |
| Paciente, Doctor, Recepcionista, Administrador | 1350 x 785 |

## Recursos

Todas las imágenes y los 57 íconos SVG originales están en
`src/main/resources/com/saludxpert/{images,icons}`, con nombres ASCII.
`docs/assets-mapping.csv` relaciona cada nombre original con el nuevo.

## Pendientes para la Etapa 6

- **SVG:** JavaFX no dibuja SVG de forma nativa. Opciones: convertir los íconos
  a PNG en 2 o 3 tamaños, o usar `SVGPath`. Se decide al migrar la primera
  pantalla con íconos.
- **Fotos de stock:** `istockphoto-523086961-612x612.jpg` parece una foto con
  licencia de iStock. Confirmar que se tiene derecho de uso antes de
  distribuir el instalador, o reemplazarla.
- **Capturas de referencia:** tomar una captura de cada pantalla del programa
  original para comparar la versión nueva lado a lado.
