# Plan 012 — Ajustes

Estado: **borrador, pendiente de aprobación del usuario** (junto con `spec.md`).

## 1. Sonido y vibración: `util/AlertSettings` (R4)
- `@Singleton`, preferencias `alerts`, claves `sound` y `vibration` (las dos `true` por defecto), con
  `StateFlow<Boolean>` y `setSound` / `setVibration`. Mismo patrón que `util/RideSportSettings`.
- Puntos de corte (uno por camino, sin tocar ciclo de vida ni contratos):
  - `util/SoundPlayer.playSound`: si `sound = false`, vuelve sin reproducir. Cubre `FreeRideService` (aviso de km) y
    `WorkoutService` (todos los pitidos de Tabata).
  - `FreeRideService.vibrate(effect)` y `WorkoutService.vibrate(durationMs)`: si `vibration = false`, vuelven sin
    vibrar. Todas las vibraciones de cada servicio pasan ya por ese único método.
- La comprobación va en un objeto puro `util/AlertPolicy` (`shouldPlay(soundOn)`, `shouldVibrate(vibrationOn)`) para
  poder probarla sin Android. Se lee el valor en cada aviso: un cambio en Ajustes vale desde el siguiente (RF-4.3).

## 2. Pantalla: `ui/settings/` (R2, R3, R5)
- `SettingsViewModel` (Hilt) junta `SensorDeviceRegistry.devices`, `RideSportSettings`, `ActivityLapSettings`,
  `RawLogSettings` y `AlertSettings` en un `StateFlow<SettingsUiState>`. La UI solo pinta (constitución, punto 2).
- `util/settings/SettingsSensorRows.of(devices): List<SensorRow>` (puro): una fila por hueco HR1, HR2, C1, C2 con el
  alias o nombre del aparato de ese hueco, o «Sin asignar» (RF-2.1).
- `SettingsScreen`: `TopAppBar` «Ajustes» con flecha atrás y una `LazyColumn` con cuatro apartados (cabecera de
  apartado + filas). Sensores: al tocar, la `DevicesSheet` existente (`screen = "Settings"`, `liveSession = false`),
  igual que en Home (RF-2.2). Ruta Libre: filas con valor que al tocarlas pasan al siguiente (`next()` de cada modo,
  como las pastillas) y su línea de explicación. Sonido y vibración: `Switch`. Acerca de: `versionName` con la misma
  lectura que `HomeScreen.kt` (se saca a una función común si hace falta).
- Mismo tema oscuro que la principal (`TabataColors`); en horizontal y en la Tab S9, columna centrada con ancho máximo.

## 3. Navegación (Clave 3, análisis de impacto)
| Punto | Cambio | Riesgo y cómo se evita |
|---|---|---|
| `NavGraph.kt` | `composable(Screen.Settings.route) { SettingsScreen(onBack = { navController.popBackStack() }) }` (la ruta ya existe) | Destino hoja: no recibe argumentos ni devuelve resultado; no cambia ninguna otra ruta |
| Home | `onNavigateToSettings = { navController.navigate(Screen.Settings.route) { launchSingleTop = true } }` | Doble toque no apila dos Ajustes (RF-1.2) |
| `HomeScreen.kt` | Botón «Ajustes» con `Icons.Outlined.Settings` | Solo texto e icono |
| Servicios | Solo el corte de §1 dentro de `vibrate()` | Ni `onStartCommand`, ni `onDestroy`, ni notificación, ni binder |
| `DevicesSheet` | Se reutiliza tal cual | Ya funciona fuera de sesión (Home) |

## 4. Riesgos
- **Convivencia con la Spec 011:** las dos tocan `FreeRideService` y los ajustes de la Ruta (la fase B de la 011 añade
  el criterio de bici). Por eso la 012 se programa **con la 011 parada en un punto commiteado** (tras su T-07) y no a
  la vez en la misma copia de `main`.
- **Pitidos de Tabata en silencio:** con «Sonidos» apagado, el Tabata no da pitidos de cuenta atrás. Es lo que pide
  RF-4.1; la vibración sigue avisando si está encendida.
