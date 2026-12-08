# Plan 022 — Aspecto de Ajustes (mosaicos)

Estado: **APROBADO (2026-12-08)**, va con `spec.md`. Rutas relativas a `app/src/main/java/com/tuapp/tabatatrainer/`.

## §0 Base de hoy
- `ui/settings/SettingsScreen.kt`: `Scaffold` + `TopAppBar` + seis `Section` plegables (`Card` con
  `surfaceVariant`). Contenido: `ProfileSection`, `ZonesSection`, `RideSettingsPanel`, `DailyStepsSettingsPanel`,
  botón que abre `DevicesSheet`, `BackupSection`.
- Colores de la portada: privados en `ui/home/HomeScreen.kt` (`NikeOrange #FF6B35`, `SurfaceCard #252525`,
  `TextSecondary #AAAAAA`, `FreeRideGreen`, `StatsBlue`, `DangerRed`).
- Patrón de hoja inferior: `ui/devices/DevicesSheet.kt` (`ModalBottomSheet`, `skipPartiallyExpanded`).
- Datos ya expuestos como `StateFlow`: `SettingsViewModel.profile` / `backupStatus`; `RideSportToggleViewModel.mode`;
  `ActivityLapToggleViewModel.footAutoLap` / `bikeAutoLap`; `DailyStepsViewModel.goal` / `pedometerEnabled`.

## §1 Colores compartidos (T-01) — `ui/theme/Theme.kt`
- `TabataColors` gana `Accent`, `Tile`, `Sheet`, `TextSecondary`, `Danger` (mismos valores que la portada).
- `HomeScreen.kt`: sus colores privados pasan a apuntar a `TabataColors` (sin cambio visual).

## §2 Pantalla (T-01) — `ui/settings/SettingsScreen.kt`
- La pantalla va dentro de `TabataTrainerTheme(darkTheme = true)`: oscura siempre, también con el móvil en modo claro.
- Fuera `TopAppBar` y `Section`. `Scaffold` con fondo `#121212` y cabecera propia (`SettingsHeader`): flecha,
  «TABATA TRAINER» naranja (letterSpacing 3 sp) y «Ajustes».
- `BoxWithConstraints`: columnas = 3 si `maxWidth ≥ 600 dp`, si no 2; ancho máximo 840 dp, centrado. Cuadrícula con
  `Row`/`Column` dentro del scroll de siempre (sin `LazyVerticalGrid`: son seis y así no hay scroll anidado).
- `SettingsTile(accent, icon, title, value, detail, detailIsError, onClick)`: franja de 3 dp del color, icono, nombre,
  dato (20 sp, negrita), línea gris (12 sp). Alto igual por fila.
- Enumeración privada `SettingsPage { PROFILE, ZONES, RIDE, STEPS, BACKUP }`; la abierta en
  `rememberSaveable` (sigue abierta al girar). Dispositivos no es página: abre `DevicesSheet` como hoy.
- `SettingsSheet(title, accent, onDismiss, content)`: `ModalBottomSheet` (`skipPartiallyExpanded`, fondo `#1E1E1E` como la de Dispositivos (con `#2D2D2D` la pastilla elegida no se veía: es el `secondaryContainer` del tema),
  texto blanco), columna con scroll, `imePadding()`, título con punto de color. El contenido es la función de siempre
  de cada apartado.
- Textos de los mosaicos: funciones puras pequeñas en el mismo archivo (sin lógica de negocio: solo formatean lo que
  ya dan `ProfileInput`, `HrZones.reference`, `BackupStatusText` y los `label` de los enum). Para la hora de la copia,
  `BackupStatusText.moment` pasa de privada a interna (`shortMoment`) sin cambiar lo que devuelve.

## §3 Campos y botones (T-02)
- `OutlinedTextField` con colores de la portada (fondo `#1E1E1E`, borde gris, naranja al escribir, etiqueta gris).
- `OutlinedButton` con borde naranja y texto blanco; `FilterChip` seleccionado en naranja suave; `Switch` en naranja.
- Se hace con un `MaterialTheme` local dentro de la hoja (colores `primary`, `surfaceVariant`, `onSurfaceVariant`,
  `outline`) para no tocar cada panel por dentro.

## §4 Pruebas
- Solo UI: no hay tests nuevos de lógica. `./gradlew test` debe seguir en verde (lo lanza el usuario).
- Prueba en S22 Ultra y Tab S9 con capturas (ver `tasks.md`).
