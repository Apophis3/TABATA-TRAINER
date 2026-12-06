# Tasks 014 — Aviso antes de Iniciar sin Bluetooth ni pincho ANT+

Reglas: el agente **no** compila ni instala (Clave 5). Se trabaja en `main`.

- [ ] T-01 **Aviso en Ruta Libre y Tabata** (plan; RF-1.1 a RF-1.4, D1–D5). `RadioWarning`, `RadioGuardedStart`,
  `FreeRideScreen`, `WorkoutScreen`. Test: `RadioWarningTest`.
  - **Tests: 613/613 (2026-12-04, XML de las 12:34 UTC; `RadioWarningTest` 4), sin fallos.**
  - **Primera prueba (2026-12-04, 12:37–12:39, S22):** aviso 1 bien; «Activar Bluetooth» → el sistema pregunta
    Rechazar / Permitir → Permitir: lo enciende y la ruta **empieza sola** (Logcat «Bluetooth activado, iniciada»,
    12:39:15). Cambios pedidos por el usuario: título «Sin Bluetooth ni ANT+» y botones más visibles, «Iniciar sin
    sensores» justo debajo de «Activar Bluetooth» (D6). Hechos; sin tests nuevos (solo textos y disposición).
    Falta: volver a ver el aviso 1, el aviso 2, el caso con Bluetooth encendido y Tabata.
  - Usuario: ejecutar solo los tests (el agente lee el total del XML), instalar y probar con el pincho ANT+ quitado:
    1. Bluetooth apagado → Iniciar en Ruta Libre: aviso 1; «Iniciar sin sensores» → aviso 2; «Iniciar igualmente»
       → empieza. Detener.
    2. Bluetooth apagado → Iniciar → «Activar Bluetooth» → aceptar en el sistema: empieza sola y conecta la banda.
    3. Bluetooth encendido → Iniciar: sin avisos.
    4. Lo mismo en el Timer Tabata (punto 1).
    Evidencia: capturas de los dos avisos y el Logcat «Iniciar: …».

- [ ] T-02 **Aviso de GPS en Ruta Libre** (D7, RF-2.1 a RF-2.3). `RadioWarning`, `RadioGuardedStart`,
  `FreeRideScreen`. Test: `RadioWarningTest` (+3).
  - Segunda prueba de la T-01 (2026-12-04, ~12:50, S22): aviso de Bluetooth y botones bien. Sin ubicación no avisó
    nada (de ahí esta tarea).
  - Usuario: ejecutar solo los tests, instalar y, con la ubicación **y** el Bluetooth apagados:
    1. Ruta Libre → Iniciar: aviso «Sin GPS» → «Activar GPS» → aceptar en el sistema → sale el aviso de Bluetooth →
       «Activar Bluetooth» → aceptar: empieza sola. Detener.
    2. Apagar de nuevo los dos → Iniciar → «Iniciar sin GPS» → avisos de Bluetooth 1 y 2 → «Iniciar igualmente».
    3. Timer Tabata con la ubicación apagada: sin aviso de GPS (solo el de Bluetooth si está apagado).
    Evidencia: captura del aviso «Sin GPS» y el Logcat `RadioWarning`.
