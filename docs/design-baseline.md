# Design baseline (Stage 0)

> Note: the internal interface (application shell and the administrator screens)
> now follows a unified slate/blue design system defined in
> `com/saludxpert/css/{tokens,theme}.css` (canvas `#F8FAFC`, cards `#FFFFFF` with
> `#E2E8F0` borders, primary `#2563EB`, table headers `#F1F5F9`). This document
> keeps describing the original v1 baseline, which the brand screens (welcome,
> login, registration, wizard) still follow.

Values extracted from the original code (Java Swing, package `Vista`). The goal of
the reconstruction is to preserve this visual identity. The tokens live in
`src/main/resources/com/saludxpert/css/tokens.css`.

## Palette

| Token | Value | Origin in the original |
|---|---|---|
| `-sx-primary` | `#5379EB` | 53 uses; main interface color |
| `-sx-accent` | `#CC33FF` | Administrator registration buttons (doctor, receptionist, specialty) |
| `-sx-status` | `#632F88` | Appointment status label on the doctor screen |
| `-sx-surface` | `#FFFFFF` | 116 uses |
| `-sx-surface-alt` | `#F2F2F2` | Panel backgrounds |
| `-sx-border` | `#CCCCCC` | Borders |
| `-sx-border-strong` | `#292B2D` | Doctor text-field borders |
| `-sx-ink` | `#333333` | Main text |
| `-sx-muted` | `#666666` | 58 uses; secondary text |

### Logo colors (`sxp_logo.png`)

Approximate blue `#0878B8` and purple `#683898`. They differ from the interface blue
(`#5379EB`); the logo purple is the one close to the accent `#CC33FF` and the
original's `#632F88`. The logo values are estimated from image pixels, not from a
brand manual.

## Typography

Roboto (headings and text) and Arial Narrow (patient profile labels). Most used
sizes: 14, 12, 18, 13 and 48 (welcome title). The original left `Dialog` (Swing's
default font) on 142 components; that is not a design decision, and it is replaced
by Roboto. Roboto is not bundled with Windows: packaging it with the application is
still pending (the system font is used today).

## Window sizes

| Screen | Size |
|---|---|
| Home | 730 x 500 |
| Login | 430 x 670 |
| Registration | 410 x 670 |
| Patient, Doctor, Receptionist, Administrator | 1350 x 785 |

## Resources

All images and the 57 original SVG icons are in
`src/main/resources/com/saludxpert/{images,icons}` with ASCII names.
`docs/assets-mapping.csv` relates each original name to the new one.

## Open visual items

- **SVG:** JavaFX does not render SVG natively. Options: convert the icons to PNG in
  two or three sizes, or use `SVGPath`. Decided when the first screen with icons is migrated.
- **Stock photo:** `istockphoto-523086961-612x612.jpg` looks like an iStock-licensed
  photo. Confirm usage rights before distributing the installer, or replace it.
- **Reference screenshots:** capture each screen of the original program to compare
  the new version side by side.
