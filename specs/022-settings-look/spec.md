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

## Requisitos
- **RF-1** Colores de la portada compartidos en el tema (mismo valor; la portada no cambia).
- **RF-2** Cabecera, cuadrícula de mosaicos con sus datos y hoja inferior (P1–P5).
- **RF-3** Campos y botones de dentro de la hoja con los colores de la portada (campo oscuro, borde naranja al
  escribir, botones a juego).

## Fuera de alcance
- Cambiar qué ajustes hay o cómo funcionan. Navegación (`NavGraph.kt`), servicios, Room y Gradle no se tocan.
- La hoja de Dispositivos por dentro (ya tiene su estilo).
