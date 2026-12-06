# Traspaso — 2026-12-06 (noche): rama unificada en `main`, T-03 hecha

Para el hilo nuevo. Leer antes `AGENTS.md` (5 Claves), `docs/constitution.md`, `00_estado_proyecto_y_memoria.md`
(entrada «2026-12-06 (noche)») y `specs/012-settings/` (`spec.md`, `plan.md`, `tasks.md`). Todo en español con el
usuario. El usuario abre los hilos nuevos; avisar y dejar esto al día hacia los ~200 000 tokens.

## Estado de git (unificado)
- **`main` = `union-dia4-ajustes`** en GitHub (avance rápido el 2026-12-06 por la noche, sin force). Este PC ya
  trabaja en **`main`**. `union-dia4-ajustes` y `rescate-dia4` se quedan como copia; no se usan más.
- **En el otro PC, antes de nada:** `git fetch`, `git switch main`, `git pull` (su `main` estaba en `1f09424`, avanza
  sin conflictos). Y **no instalar desde allí** hasta copiar la clave (abajo).
- Regla: commit y push al acabar cada tarea; `git status` + `git pull` al empezar en cualquier PC.

## App en el S22
- **BUILD 209** instalada (18:37). Tests del usuario **648/648** (XML 18:36). Contiene la T-03 y el arreglo de la
  notificación al Reconectar.
- **Sin compilar todavía:** el cambio de color de la etiqueta del sensor (abajo). La próxima BUILD será la 210.
- Compila e instala el usuario (Clave 5): sincronizar Gradle, Ctrl+F9, Mayús+F10, sin desinstalar nunca.

## Hecho en este hilo
- **012 · T-03 validada** (engranaje en Ruta Libre, hoja «Ajustes de la ruta», «Perfil y zonas» y volver sin cortar
  la ruta, en marcha y en pausa, vertical y horizontal). Logcat y detalle en `tasks.md`.
- `FreeRideService`: `onStartCommand` repone la última notificación; «Reconectar» con ruta ya no pone «Pulsa iniciar»
  (plan §3, análisis de impacto).
- **007 R6.1 (petición del usuario, 2026-12-06):** con señal, el texto del hueco (HR1, C1…) va del color de su
  recuadro: azul BLE, verde ANT+. `SensorSlotBadge` (`color = signal ?: labelColor`). **Sin compilar.** Prueba:
  mirar la barra de sensores de Ruta Libre y Tabata con sensores BLE (y ANT+ si hay pincho).

## Pendiente de la 012 (por orden; Clave 4: una cada vez y con permiso del usuario)
1. **T-02c (Pulso): falta la prueba en ruta** (tests en verde). Usuario: «Vueltas» → Pulso (zonas con FC máx 185:
   R0 < 130 · R1 130–147 · R2 148–166 · R3 167–180 · R3+ 181–185 · R4 ≥ 186), ruta corta pasando de zona; el agente
   lee en el Logcat «Vueltas por actividad: … (Pulso · …; FC ref. de zonas 185)» y «Cambio confirmado a R…».
2. **T-04 (cambios en marcha, plan §4):** siguiente tarea de código. Toca el servicio (análisis de impacto ya en el
   plan). Hasta entonces, lo cambiado en la hoja con la ruta en marcha se aplica en la ruta siguiente.
3. T-05 (Auto abierto).

## Claves de firma (causa de la pérdida de datos)
- Este PC firma con `5d2f6c10…` (la que está en el S22, decisión del usuario); el otro PC con `583a55c0…`. Instalar
  con la otra obliga a desinstalar y borra todo (pasó el 2026-12-06 a las 11:44).
- **Falta (usuario):** copiar `C:\Users\Apo\.android\debug.keystore` de este PC al otro (`C:\Users\<usuario>\.android\`,
  renombrando antes la de allí).
- Antes de instalar desde un PC distinto: comprobar la clave de la APK (`apksigner verify --print-certs`) contra la
  del móvil (`adb shell pm path` + `adb pull`).

## Datos
- El S22 tiene 22 rutas del 2–4 dic, las de hoy (12:44 coche 19 km, 16:20 5 km) y pruebas de la tarde.
  Copias (ignoradas por git) en `backup_db_*`; la buena es `backup_db_20261206_unida_27rutas/`.
- **Ruta de la mañana del 2026-12-06 (~8:30): perdida** con la desinstalación de las 11:44; no está en ninguna copia
  de este PC. Solo podría estar en el otro PC si allí hay un `backup_db_20261206*` anterior a las 11:44.
- Sensores: el usuario los vuelve a emparejar (no había copia del registro).

## Propuestas sin decidir (spec antes que código, Clave 2)
1. **Detección de vehículo** («🚗 En vehículo» en Auto → pausa automática). Rutas `6d3cee03` (12:44) y `0aed3fb7`
   (16:20): coche 40–97 km/h sin pasos ni cadencia. Cuidado con bajadas en bici. Encaja en la T-05.
2. **Copia de seguridad automática (spec 017):** tras cada ruta, copia de la base en Documentos del móvil (sobrevive a
   desinstalar) y botón para importarla y juntarla. Se le propuso al usuario el 2026-12-06; no contestó aún.
3. Clave de firma compartida en el repo (`signingConfigs`): necesita spec. De momento basta copiar el keystore.
