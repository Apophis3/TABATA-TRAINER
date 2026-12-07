# Spec 017 — Copia de seguridad automática de las rutas

Estado: **aprobada por el usuario el 2026-12-07** (respuestas: Documentos/TabataTrainer/Copias y copia tras cada
sesión, lo propuesto). El diseño lo propone el agente (el usuario pidió que las decisiones de interfaz las tome el
agente). Plan en `plan.md`, tareas en `tasks.md`.

## Problema
- El 2026-12-06 a las 11:44 se instaló la app desde el otro PC, con otra clave de firma: hubo que desinstalar y se
  borró la base. La ruta de la mañana (~8:30) se perdió: no estaba en ninguna copia.
- Hoy las copias (`backup_db_*`) se hacen a mano desde el PC con `adb`. Si no se hacen, no hay nada.
- Los datos de la app (`/data/data/…`) se borran al desinstalar; la carpeta **Documentos** del móvil, no.

## Decisiones (propuestas)
- **D1 Dónde:** `Documentos/TabataTrainer/Copias/` en el móvil (MediaStore, sin permisos nuevos en Android 10+).
  Sobrevive a desinstalar y se ve desde el PC por USB.
- **D2 Cuándo:** solo, **tras guardar cada sesión** (Ruta Libre y Tabata), en segundo plano, sin aviso si sale bien.
  Si falla: una línea en el Logcat y un aviso discreto la próxima vez que se abra Home («La última copia falló»).
- **D3 Qué:** un solo archivo SQLite con toda la base, hecho con `VACUUM INTO` en la caché y copiado después a
  Documentos (así la copia es coherente aunque Room use WAL, y no hay que cerrar la base). Nombre:
  `tabata_AAAAMMDD_HHMM_vNN.db` (NN = versión del esquema de Room, hoy 13).
- **D4 Cuántas:** las **10 últimas** y, además, la última de cada uno de los 7 días anteriores; las demás se borran.
  (Una base de ~30 rutas ocupa pocos MB.)
- **D5 Recuperar («Importar copia»)** en Ajustes → apartado nuevo **«Copias de seguridad»**:
  - Botón «Hacer copia ahora» y la línea «Última copia: hoy 16:42 (27 rutas)».
  - Botón «Importar copia…»: abre el selector de archivos del sistema (tras reinstalar con otra firma la app ya no
    es dueña de sus copias viejas; el selector sí puede leerlas).
  - **Juntar, no sustituir:** entran las sesiones de la copia que no estén ya en el móvil (mismo `id` = ya está),
    con sus puntos GPS, vueltas y lecturas de sensores. Lo que hay en el móvil no se toca.
  - También entran los **sensores emparejados** (registro de dispositivos) que falten.
  - Al acabar: «Importadas N sesiones (M ya estaban)».
  - Copia de otra versión del esquema: si es **más antigua**, se abre en la caché con las migraciones de Room y luego
    se junta; si es **más nueva** que la app, no se importa («Actualiza la app para importar esta copia»).
- **D6 Sin Room nuevo:** no cambian entidades ni versión; ni DAO nuevos: la importación copia fila a fila en una
  transacción de Room (`plan.md` §4) desde un `BackupManager` en `data/backup/`.

## Requisitos (borrador)
- **RF-1** Tras guardar una sesión, se hace una copia (D2, D3). No retrasa ni bloquea el guardado de la ruta.
- **RF-2** Limpieza de copias viejas (D4) tras cada copia.
- **RF-3** Ajustes → «Copias de seguridad»: última copia, «Hacer copia ahora», «Importar copia…» (D5).
- **RF-4** Importar junta sin duplicar ni borrar (D5); informa del resultado.
- **RF-5** Logcat: «💾 Copia hecha: <archivo> (N sesiones, X KB)» / «💾 Copia fallida: <motivo>».

## Fuera de alcance
- Copias en la nube (Drive, etc.): necesitarían cuenta y permisos; otra spec si se quiere.
- Ajustes y Perfil (SharedPreferences): se pueden añadir en una versión 2 como un JSON al lado de la base.
- Clave de firma compartida (`signingConfigs` en el repo): es otra propuesta; con esta spec, perder la base deja de
  ser grave aunque vuelva a pasar.

## Casos límite (añadidos al aprobarla, 2026-12-07)
- **Android 9 o anterior** (minSdk 26): escribir en Documentos pide permiso de almacenamiento → no hay copia
  automática; en Ajustes, «Copias automáticas: necesitan Android 10 o superior». (S22 y Tab S9 van con Android 14+.)
- **Limpieza (D4) solo de las copias propias:** tras reinstalar con otra firma, la app no ve ni borra las copias de la
  instalación anterior (Android lo impide); se quedan en la carpeta hasta que el usuario las borre.
- **Nombre repetido** (dos copias en el mismo minuto): Android añade « (1)»; se acepta.
- **Copia que no es de la app** (otro archivo, base dañada): «Este archivo no es una copia de Tabata Trainer»; no se
  toca nada.
- **Copia demasiado antigua** (esquema sin migración hasta hoy, p. ej. anterior a la v4): «Copia demasiado antigua
  para importarla».
- **Sesión a medias en la copia** (`isCompleted = 0` de una ruta que se estaba grabando): entra igual; es lo que había.
- Importar con una ruta o un Tabata en marcha: el botón sale en gris («Detén la sesión para importar»).

## Preguntas para el usuario (respondidas el 2026-12-07)
1. ¿Documentos/TabataTrainer/Copias o Descargas? → **Documentos/TabataTrainer/Copias.**
2. ¿Copia tras cada sesión o solo tras las rutas? → **Tras cada sesión** (Ruta Libre y Tabata).
