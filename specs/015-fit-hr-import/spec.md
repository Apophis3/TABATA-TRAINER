# Spec 015 — Importar el pulso de un archivo .fit a una ruta

Estado: **aprobada por el usuario el 2026-12-04** (escrita el mismo día). Pedida por el usuario en el chat
(2026-12-04): «en la ruta que hice con Garmin sí me lo cogió… por si a lo mejor puede sincronizar una ruta con la
otra». Rama: `main`. **Empieza cuando el usuario lo diga**; conviene después de la T-05 de la 013 (tarjetas de
zonas del detalle), que es donde más se nota el pulso importado. La interfaz la decide el agente.

## Motivo (evidencia)
Ruta `d5de7f7c` (2026-12-04, 11:29:15–12:08:56, 39:41 de reloj, 2367 s de cronómetro, Bici): el Bluetooth estaba
apagado al iniciar (spec 014) y solo hay pulso desde las 11:58 (651 de 2382 segundos). El Garmin del usuario grabó
la misma salida (`documentos/rutas/MontanaArinaga.fit`, 11:29:50–12:08:45, 2336 registros, todos con pulso, FC media
144, máx 183) **con la misma banda** (XOSS, que emite por ANT+ y BLE a la vez).
Comprobado con `herramientas/fit_records.py` (lector FIT mínimo en Python) sobre una copia de la base del S22:
- Donde coinciden, la diferencia media es de 1,66 lpm tal cual y de **0,29 lpm moviendo el Garmin 5 s**: los relojes
  (o el envío) van desfasados unos segundos. Hay que alinear (D3).
- Faltan **1696 segundos** de pulso que el .fit tiene; 57 de ellos ya tienen fila en `sensor_readings` (con pasos o
  cadencia, sin pulso) y el resto no tiene fila (la app solo guarda una lectura si hay algún dato).

## Decisiones (propuestas del agente)
- **D1** Solo **pulso**: del .fit se lee el `heart_rate` de cada registro (`record`). La ruta, la distancia, la
  velocidad y la cadencia de la app no se tocan (son de la app).
- **D2** Solo **rellena huecos**: un segundo de la sesión sin pulso (ni HR1 ni HR2) recibe el del .fit en **HR1**.
  Un segundo que ya tiene pulso de la app no cambia.
- **D3** **Alineado automático**: si hay al menos 60 s con pulso en los dos, se busca el desfase entre −30 y +30 s
  que da menos diferencia media; si no, desfase 0. Se enseña al usuario antes de importar («desfase +5 s, diferencia
  media 0,3 lpm»).
- **D4** Solo se puede importar si el .fit **se solapa** con la sesión al menos el 50 % de su duración; si no, aviso
  «Este archivo no es de esta ruta» y no se importa nada.
- **D5** **Sin migración de Room**: las filas nuevas van a `sensor_readings` con `phase = "FIT_HR"`; las que ya
  existían y reciben pulso pasan a `phase = "FIT_HR_FILL"`. Así se puede **deshacer** (borrar las `FIT_HR` y dejar sin
  pulso las `FIT_HR_FILL`, que vuelven a `FREE_RIDE`).
- **D6** Tras importar (o deshacer) se recalculan: pulso medio, máximo y mínimo de la sesión (HR1) y el pulso medio y
  máximo de **cada vuelta guardada** (AUTO, MANUAL y de actividad) por su intervalo de tiempo. **Las vueltas por
  actividad no se rehacen** (se crearon en directo con lo que había); las zonas de toda la ruta se ven en las tarjetas
  «Tiempo en zonas» y «Tramos por zonas» de la 013 (T-05), que salen de las lecturas.
- **D7** Solo rutas (`FREE_RIDE`). En Tabata, cada lectura lleva fase y ronda del timer: fuera de alcance.
- **D8** Lector FIT **propio**, en Kotlin puro, sin dependencias nuevas (el SDK de Garmin no hace falta para leer el
  pulso). Admite cabeceras normales y de tiempo comprimido, campos de desarrollador (se saltan) y los dos órdenes de
  bytes. No comprueba el CRC (un archivo cortado se lee hasta donde llegue).
- **D9** En la **nota** de la sesión queda «Pulso importado de MontanaArinaga.fit: 1696 s, desfase +5 s».

## Requisitos
### R1 — Importar
- **RF-1.1** En el detalle de una ruta, botón **«Importar pulso (.fit)»** junto a «Excel». Abre el selector de
  archivos del sistema (sin permisos nuevos).
- **RF-1.2** Leído el archivo, ventana de confirmación: hora de inicio y fin del .fit, segundos que se rellenan,
  desfase y diferencia media (D3), y botones **Importar** / Cancelar. Si D4 no se cumple, solo el aviso.
- **RF-1.3** Al importar: filas nuevas y rellenas (D2, D5), recálculo (D6), nota (D9) y aviso «Pulso importado:
  1696 s». El detalle se actualiza solo (gráfica de pulso, medias, vueltas).
- **RF-1.4** Importar dos veces el mismo archivo no duplica nada (los segundos ya con pulso no cambian, D2).

### R2 — Deshacer
- **RF-2.1** Con pulso importado, el botón pasa a **«Quitar pulso importado»** (con confirmación) y deja la sesión
  como estaba (D5, D6).

### R3 — Errores
- **RF-3.1** Archivo que no es FIT o sin pulso: «El archivo no tiene pulso» y nada cambia.

## Fuera de alcance
- Importar la ruta GPS, la cadencia, la potencia o la altitud del .fit; importar .gpx o .tcx.
- Crear una sesión nueva desde un .fit.
- Rehacer las vueltas por actividad con el pulso importado (podría ser un botón aparte más adelante).
- Sesiones de Tabata (D7).
