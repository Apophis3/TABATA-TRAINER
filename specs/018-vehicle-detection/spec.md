# Spec 018 — Detección de vehículo en Ruta Libre

Estado: **BORRADOR, sin aprobar** (propuesta del agente, 2026-12-06 por la noche). Va **después de la 012 T-05**
(Auto abierto), porque usa el mismo detector y las mismas rutas reales para fijar umbrales. Toca la pausa del
servicio: necesita análisis de impacto (Clave 3) antes de programar.

## Problema
- Rutas `6d3cee03` (2026-12-06 12:44, 19 km) y `0aed3fb7` (16:20, 5 km): el usuario fue en **coche** con la ruta
  grabando. Velocidad 40–97 km/h, sin pasos ni cadencia de bici. Distancia, media, vueltas y deporte salen mal.
- Hoy nada lo detecta: con Auto, el tramo en coche cuenta como «A pie» (sin cadencia).

## Decisiones (propuestas)
- **D1 Solo con Deporte Auto.** Con A pie o Bici forzados, no se detecta nada (el usuario ya ha dicho qué hace).
- **D2 Señal:** velocidad GPS sostenida **sin cadencia de bici y sin pasos**. Umbrales de partida (los fija un port
  en Python con las rutas reales, como la T-05; `python -I` sobre una copia de la base en solo lectura):
  - **≥ 50 km/h durante 20 s**, o
  - **≥ 30 km/h durante 90 s** sin ningún segundo con cadencia > 0 ni pasos/min > 0.
  - **Cuidado con las bajadas en bici:** sin pedalear también hay 0 rpm y puedes ir a 50 km/h. Por eso, si la ruta va
    en **Bici** y hubo cadencia en los últimos 3 min, el umbral sube a **≥ 70 km/h durante 30 s**. El port tiene que
    dar **cero** falsos «en vehículo» en todas las rutas de bici guardadas (bajadas incluidas).
- **D3 Qué hace:** pasa a **«🚗 En vehículo»** y **pausa la ruta sola** desde el principio del tramo detectado
  (los segundos y metros de ese tramo se quitan, igual que si se hubiera pausado a mano en ese punto).
  - Aviso en pantalla (cartel arriba, como el de Sin GPS de la 014) + una vibración larga: «Vas en vehículo: ruta en
    pausa» con botón **«No, sigo»** (deshace la pausa, devuelve el tramo y no vuelve a detectar en esa ruta).
  - La pausa automática deja el GPS escuchando sin contar distancia, para poder reanudar sola.
- **D4 Reanudar sola:** al bajar a **< 10 km/h durante 30 s y con pasos o cadencia**, la ruta se reanuda sola con
  aviso «Ruta reanudada» (una vibración corta). Con el botón Reanudar, también, como siempre.
- **D5 En la base:** sin cambios de Room. El tramo en vehículo no se graba (es una pausa). Logcat: «🚗 En vehículo
  desde Ns (V km/h)» / «🚗 Reanudada sola en Ns».

## Requisitos (borrador)
- **RF-1** Detección según D1–D2, en el tic de 1 s, en un `VehicleDetector` de Kotlin puro (testeable).
- **RF-2** Pausa automática con recorte del tramo (D3) y botón «No, sigo».
- **RF-3** Reanudar sola (D4).
- **RF-4** Ajustes de la ruta: interruptor «Detectar vehículo» (encendido por defecto con Deporte Auto).

## Riesgos
- Recortar el tramo hacia atrás afecta a distancia, vueltas automáticas y vueltas por actividad ya calculadas en
  directo: el plan tiene que decidir si se recorta de verdad o solo se pausa desde el momento de la detección (más
  sencillo; se pierden 20–90 s en coche contados como ruta). **Propuesta del agente: empezar sin recorte**
  (pausa desde la detección) y medir con el port cuánto se cuela.
- GPS en túneles o con mala precisión (saltos de velocidad): usar la velocidad suavizada, no la de un solo punto.
- Tren / autobús parado en estaciones: la reanudación pide pasos o cadencia, así que no se reanuda sola en una
  parada sin andar.

## Preguntas para el usuario
1. Al detectar el coche, ¿pausa automática (propuesto) o solo aviso y decides tú?
2. ¿Quieres el interruptor en Ajustes (propuesto) o siempre encendido con Auto?
