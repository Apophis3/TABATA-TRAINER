# Spec 022 — Aspecto de Ajustes (mosaicos)

Estado: **APROBADA (2026-12-08, 13.º hilo)**. Plan en `plan.md` y tareas en `tasks.md`. Rama `main`.

## Problema
- La pantalla Ajustes (spec 012) desentona con la portada. Captura del usuario del 08/12 (11:58): seis rótulos
  iguales en tarjetas gris-lila, sin icono ni dato; «muy fea».
- Causa del gris-lila: las tarjetas usan `colorScheme.surfaceVariant`, que el tema oscuro de la app no define, y
  Material pone el suyo por defecto (`#49454F`). La barra de arriba es la genérica de Material.

## Decisión del usuario (2026-12-08, 13.º hilo)
- **D1 Propuesta C «Mosaicos»** (elegida entre tres maquetas: A tarjetas como la portada, B lista agrupada,
  C mosaicos): cuadrícula con el dato clave de cada apartado; al tocar uno sube una hoja desde abajo con sus campos.

## Propuestas del agente (por defecto si el usuario no dice otra cosa)
- **P1 Mismo aspecto que la portada:** fondo `#121212`, mosaicos `#252525` con esquinas de 16 dp, rótulo naranja
  «TABATA TRAINER» espaciado y «Ajustes» grande en blanco, con la flecha de volver.
- **P2 Seis mosaicos**, cada uno con franja de color arriba, icono, nombre corto (Perfil, Zonas, Ruta Libre, Pasos,
  Dispositivos, Copias; en la hoja, el nombre largo), dato grande y una línea gris:
  - Perfil (naranja): peso; abajo altura y edad. Sin datos: «Sin datos».
  - Zonas de pulso (rojo): FC de referencia de las zonas («185 lpm»); abajo «FC máx» o «FC máx por edad».
    Sin datos: «Sin datos» y «Pon tu FC máx».
  - Ruta Libre (verde): deporte (Auto / A pie / Bici); abajo la vuelta automática a pie y en bici.
  - Pasos del día (verde): meta («10.000»); abajo «Contando» o «Apagado».
  - Dispositivos (azul): «Sensores»; abajo «Bluetooth y ANT+». Abre directamente la hoja de Dispositivos de siempre.
  - Copias de seguridad (gris): hora de la última copia («hoy 10:51»); si la última falló, «Falló» en rojo.
- **P3 Columnas:** 2 en el móvil en vertical, 3 si el ancho es de tableta o en horizontal (≥ 600 dp).
- **P4 Hoja inferior** con el contenido de siempre del apartado (mismos campos, botones y avisos), con scroll y que
  deja ver el campo con el teclado abierto. Sigue abierta al girar la pantalla.
- **P5 Sin cambios de comportamiento:** lo que guarda cada campo, cuándo lo guarda (al salir del campo o al cerrar la
  hoja) y lo bloqueado con la ruta en marcha sigue igual.

## Petición del usuario tras probar T-01 (2026-12-08, 12:14)
- Mosaicos y hojas: «quedó bonito». Pero las hojas siguen sosas, en blanco y negro.
- **D2 El naranja siempre presente** en la app: es el color que quiere mantener.
- **D3 Copias de seguridad** más vistosa.
- **D4 Dispositivos:** no sabe cuál es el que está activo; el activo debe verse distinto (color, negrita).
- (Pasos de días anteriores, semana y mes: va en otra spec, no en esta.)

## Propuestas del agente para D2–D4
- **P6 Naranja en las hojas:** opción elegida de las pastillas con fondo naranja y texto blanco; interruptores en
  naranja; botones con borde y texto naranja (el principal, relleno naranja); campo con borde naranja al escribir;
  títulos de cada ajuste dentro de la hoja (Deporte, Vueltas…) en naranja.
- **P7 Zonas con su color:** en Ruta Libre (líneas Rep…R4) y en Zonas de pulso, cada zona con su punto de color, como
  la tabla de Zonas.
- **P8 Copias de seguridad:** recuadro de estado arriba con icono grande (verde = bien, rojo = falló, gris = ninguna),
  «Última copia» y hora en grande y las sesiones debajo; «Hacer copia ahora» relleno naranja; «Importar copia…» con
  borde naranja; carpeta y ayudas en gris pequeño.
- **P9 Dispositivos, el activo resaltado:** «activo» = tiene hueco (HR1, HR2, C1, C2) **y** señal llegando ahora. Su
  tarjeta lleva borde naranja, la etiqueta «EN USO · HR1» y el nombre en negrita; sale la primera de la lista. Con
  señal pero sin hueco: tarjeta normal. Sin señal: atenuada. Solo se lee lo que la hoja ya sabe (`DeviceCard.slot` y
  `signals[].fresh`); no se toca `SensorManager`.

## Requisitos
- **RF-1** Colores de la portada compartidos en el tema (mismo valor; la portada no cambia).
- **RF-2** Cabecera, cuadrícula de mosaicos con sus datos y hoja inferior (P1–P5).
- **RF-3** Campos y botones de dentro de la hoja con los colores de la portada y el naranja (P6, P7) (campo oscuro, borde naranja al
  escribir, botones a juego).

- **RF-4** Copias de seguridad vistosa (P8).
- **RF-5** Dispositivos: el activo resaltado y el primero (P9).

## Fuera de alcance
- Cambiar qué ajustes hay o cómo funcionan. Navegación (`NavGraph.kt`), servicios, Room y Gradle no se tocan.
- Pasos de días anteriores (semana, mes): otra spec.
