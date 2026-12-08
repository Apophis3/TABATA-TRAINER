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

## §3 Naranja en las hojas (T-02) — spec P6, P7
- `MaterialTheme` local dentro de `SettingsSheet` con `primary = Accent` (interruptores, borde del campo al escribir,
  botones con borde), `onSurfaceVariant`/`outline` grises de la portada. No hace falta tocar cada panel para eso.
- Pastilla elegida con fondo naranja y texto blanco: `FilterChipDefaults.filterChipColors(selectedContainerColor =
  Accent, selectedLabelColor = White)` en `Options` de `RideSettingsPanel.kt` (y en el de `ActivityLapDialog.kt` si
  es el mismo selector, para que la hoja del engranaje de Ruta Libre se vea igual).
- Títulos de cada ajuste (`Setting` de `RideSettingsPanel.kt`) en naranja.
- `PulseZoneLines` (`ui/components/ActivityLapDialog.kt`): punto de color por zona, con el mismo color que la tabla
  de Zonas. `zoneColor()` sale de `SettingsScreen.kt` a `ui/components/` para compartirlo.

## §4 Copias de seguridad (T-03) — spec P8
- `BackupSection` (`SettingsScreen.kt`): recuadro de estado (`Tile`, esquinas 12 dp) con icono en círculo
  (verde `TabataColors.Connected` / rojo `Danger` / gris), «Última copia», la hora en 20 sp y las sesiones; el error
  debajo en rojo. «Hacer copia ahora» como `Button` relleno naranja; «Importar copia…» con borde naranja. Textos los
  de siempre (`BackupStatusText`).

## §5 Dispositivos (T-04) — spec P9
- `ui/devices/DevicesSheet.kt`: `inUse = card.slot != null && card.signals.any { it.fresh }`. Si está en uso: borde
  naranja de 2 dp, etiqueta «EN USO · HR1» con fondo naranja y texto blanco. Sin señal: título y textos al 60 %.
- Orden: las en uso primero, por hueco (HR1 antes que HR2); el resto, como hoy. Solo cambia el orden en pantalla, no
  la lista del `DevicesViewModel`.

## §6 Pruebas
- Solo UI: no hay tests nuevos de lógica. `./gradlew test` debe seguir en verde (lo lanza el usuario).
- Prueba en S22 Ultra y Tab S9 con capturas (ver `tasks.md`).
