# Tasks 022 — Aspecto de Ajustes (mosaicos)

Reglas: el agente **no** ejecuta Gradle ni `adb install` (Clave 5). Rama `main`. Una tarea cada vez. Spec aprobada por
el usuario el 08/12 (13.º hilo, plan aceptado con la propuesta C).

- [x] T-01 **Mosaicos y hoja** (plan §1–§2): colores compartidos, cabecera, cuadrícula con datos y hoja inferior con
  el contenido de siempre.
  - Código hecho (13.º hilo): `TabataColors.Accent/Tile/Sheet/TextSecondary/Danger` en `Theme.kt` (la portada los
    usa, mismos valores); `SettingsScreen.kt` con `SettingsHeader`, `SettingsTile`, `SettingsSheet` y la página
    abierta en `rememberSaveable`; `BackupStatusText.shortMoment`. Instalada y validada por el usuario con capturas (08/12, 12:13–12:14): «quedó bonito».
- [x] T-02 **Naranja en las hojas** (plan §3): pastillas, interruptores, botones, campos y títulos en naranja; zonas
  con su color.
  - Código hecho (13.º hilo): tema local en `SettingsSheet` (`primary` naranja: interruptores, campo al escribir,
    texto de botones; ayudas en gris); `ui/components/TabataChips.kt` (`tabataChipColors`, opción elegida naranja)
    en los selectores de `RideSettingsPanel` y `ActivityLapDialog`; títulos de Ruta Libre en naranja; `zoneColor`
    pasa a `ui/components/ZoneColors.kt` y `PulseZoneLines` pone el punto de color; botón del widget con borde
    naranja. Tests del usuario **778/778** (08/12, 12:23, con T-02 dentro). Validada por el usuario: «todo ok».
- [x] T-03 **Copias de seguridad vistosa** (plan §4).
  Código hecho: recuadro de estado (verde bien / rojo falló / gris ninguna o no disponible) con la hora grande y las
  sesiones; «Hacer copia ahora» naranja relleno; «Recuperar una copia» con «Importar copia…» de borde naranja;
  carpeta al pie. Tests 778/778 (12:46).
  Validada por el usuario en el móvil: «todo ok comprobado».
- [x] T-04 **Dispositivos: el activo resaltado** (plan §5).
  Código hecho en `DevicesSheet.kt` (la misma hoja en todas las pantallas): en uso = hueco + dato llegando; borde
  naranja, etiqueta «EN USO · HR1» naranja, nombre naranja en negrita; las en uso arriba por hueco; sin dato, título
  y textos al 60 %. Clave por tarjeta para que los diálogos no salten al reordenar.
  Captura 13:04 (1.6.242): XOSS con borde, «EN USO · HR1» y arriba; Device 33951 y Geonaute apagados.
  Validada por el usuario: «todo esto dado ok» (también cadencia). Tests de después de T-04: sin resultados nuevos.
- [x] T-05 **Prueba del usuario:** S22 Ultra y Tab S9, vertical y horizontal; abrir cada mosaico, cambiar el peso y
  cerrar con el teclado abierto (se guarda y el mosaico cambia), girar con una hoja abierta, abrir Ajustes con una
  ruta en marcha (importar sigue bloqueado), Dispositivos con la banda puesta (sale «EN USO»). Capturas.
