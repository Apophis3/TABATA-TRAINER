# Tasks 022 — Aspecto de Ajustes (mosaicos)

Reglas: el agente **no** ejecuta Gradle ni `adb install` (Clave 5). Rama `main`. Una tarea cada vez. Spec aprobada por
el usuario el 08/12 (13.º hilo, plan aceptado con la propuesta C).

- [ ] T-01 **Mosaicos y hoja** (plan §1–§2): colores compartidos, cabecera, cuadrícula con datos y hoja inferior con
  el contenido de siempre.
  - Código hecho (13.º hilo): `TabataColors.Accent/Tile/Sheet/TextSecondary/Danger` en `Theme.kt` (la portada los
    usa, mismos valores); `SettingsScreen.kt` con `SettingsHeader`, `SettingsTile`, `SettingsSheet` y la página
    abierta en `rememberSaveable`; `BackupStatusText.shortMoment`. **Falta: compilar, tests y captura del usuario.**
- [ ] T-02 **Campos y botones a juego** (plan §3).
- [ ] T-03 **Prueba del usuario:** S22 Ultra y Tab S9, vertical y horizontal; abrir cada mosaico, cambiar el peso y
  cerrar con el teclado abierto (se guarda y el mosaico cambia), girar con una hoja abierta, abrir Ajustes con una
  ruta en marcha (importar sigue bloqueado). Captura de la pantalla y de una hoja.
