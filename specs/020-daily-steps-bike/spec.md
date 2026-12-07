# Spec 020 — Pasos del día con la bici (widget en la pantalla de inicio)

Estado: **APROBADA (2026-12-07, 9.º hilo).** El usuario: «ponte a hacer ya lo del widget… céntrate únicamente» →
P1–P7 aceptadas con los valores por defecto de abajo; las preguntas abiertas se cierran sin preguntar más.
Plan en `plan.md`, tareas en `tasks.md`.

## Problema
- El widget de pasos de Samsung Health solo cuenta pasos andando. Una hora en bici no suma nada.
- Ejemplo real, 07/12: «5.000 y pico» pasos en el widget; esa mañana 82 min en bici (Garmin: **2.600 vueltas de
  pedal**, 52 rpm de media, unos 50 min pedaleando). Con la bici sumada serían unos **10.200**. El usuario: «es lo
  que más o menos tengo pensado que he hecho».

## Decisiones del usuario (2026-12-07, 9.º hilo)
- **D1 Equivalencia: 1 vuelta de pedal = 2 pasos.** «Cada vez que muevo un pie, es un paso… La otra pierna baja,
  otra zancada. Con lo que una vuelta son 2 zancadas.»
- **D2 Total del día = pasos del móvil + 2 × vueltas de pedal del día.**
- **D3 Widget en la pantalla de inicio del móvil**, con el aspecto del de pasos de Samsung Health. El usuario lo
  coloca él mismo en lugar del de Samsung.
- **D4 En Ajustes de la app, una opción para que el widget salga en la pantalla de inicio** (no es un permiso: es
  ponerlo).
- **D5 (elegida antes en este hilo) Tarjeta en Inicio** de la app con la misma cifra.
- **D6 Unidades como Samsung Health** (captura de «Unidades de medida» del S22): cm, kg, °C, km, mg/dl, mmHg, %, ml.
  Apuntadas en `docs/unidades-de-medida.md` para toda la app.

## Propuestas del agente (aceptadas 2026-12-07)
- **P1 Pasos del móvil desde Health Connect** — **ACEPTADA por el usuario (2026-12-07: «Sí, Health Connect»).** Hoy la app **no** lee los pasos de Samsung: usa el contador de pasos
  del teléfono solo mientras graba una Ruta libre, así que no sabe cuántos llevas en el día. La única forma de dar la
  misma cifra que el widget de Samsung es leerla de **Health Connect** (la aplicación de Android donde Samsung
  Health deja los pasos). Supone:
  - una dependencia nueva (`androidx.health.connect:connect-client`);
  - dar permiso **una vez** a la app en Health Connect para leer pasos, también en segundo plano (si no, el widget
    solo se actualiza al abrir la app);
  - que en Samsung Health esté activada la sincronización con Health Connect (se comprueba en el S22 antes de
    programar).
- **P2 Vueltas de pedal del día:** las de todas las sesiones de hoy con cadenciómetro (Ruta libre en bici y Tabata en
  rodillo), no las de la papelera. A pie no se suma nada: esos pasos ya los cuenta el móvil.
- **P3 Contar vueltas, no promediar rpm.** Los dos tipos de cadenciómetro (Bluetooth y ANT+) mandan un **contador de
  vueltas acumuladas**. Guardar ese contador da las vueltas reales aunque falten segundos de datos. Hoy la app solo
  guarda las rpm de cada segundo: con eso, la salida del 07/12 da **1.353 vueltas** (le faltan datos) frente a las
  **2.600** del Garmin. Para sesiones viejas se usa la suma de las rpm guardadas (lo que haya).
- **P4 Aspecto del widget:** anillo de progreso hacia la meta del día, la cifra grande de pasos, debajo «👣 5.000 ·
  🚴 5.200» y la meta. Toque = abre la app. Se ajusta con una captura del widget de Samsung del S22.
- **P5 Meta del día:** se pone en Ajustes (por defecto **6.000**, la de Samsung de fábrica). Creo que la meta de
  Samsung Health no se puede leer desde otra app (sin confirmar).
- **P6 Ajustes → sección «Pasos del día»:** botón **«Poner el widget en la pantalla de inicio»** (Android pregunta
  dónde colocarlo y se coloca), la meta, y el estado de Health Connect (con botón para dar el permiso si falta).
- **P7 Cuándo se actualiza:** al abrir la app, al guardar una sesión y cada 15–30 min en segundo plano (Android no
  deja más a menudo). Cambia de día a medianoche.

## Requisitos (borrador)
- **RF-1** Cálculo del total del día (D1, D2, P2) — Kotlin puro y con tests.
- **RF-2** Lectura de los pasos del día desde Health Connect (P1), con aviso claro si falta el permiso o la
  sincronización de Samsung.
- **RF-3** Vueltas de pedal contadas con el contador del sensor (P3).
- **RF-4** Widget de la pantalla de inicio (D3, P4, P7).
- **RF-5** Sección «Pasos del día» en Ajustes (D4, P5, P6).
- **RF-6** Tarjeta en Inicio de la app (D5).

## Preguntas cerradas (por defecto, sin preguntar)
1. Health Connect: sí (usuario).
2. Aspecto: el de P4; se retoca cuando haya una captura del widget de Samsung (la saca el agente por `adb` cuando el
   S22 se vea, sin preguntar).
3. Meta: 6.000 por defecto, cambiable en Ajustes.
4. **P3 (contar vueltas con el contador del sensor) va en una tarea aparte (T-02)**: toca `SensorManager` y la base.
   Hasta entonces las vueltas salen de las rpm guardadas (el 07/12 daría ~7.700 en vez de ~10.200).

## Cambios en la base (si se acepta P3)
- Probablemente una columna en `sensor_readings` o en `workout_sessions` para las vueltas contadas. Migración con
  copia previa de la base del S22. Se concreta en `plan.md`.
