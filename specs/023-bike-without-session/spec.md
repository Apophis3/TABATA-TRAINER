# Spec 023 — Bici sin sesión: contar las vueltas del cadenciómetro sin abrir Tabata ni Ruta libre

Estado: **APROBADA (2026-12-09, 14.º hilo)**: «Sí, aprobada». Plan en `plan.md` y tareas en
`tasks.md`. Rama `main`.

## Problema
- El usuario se sube a la bici de spinning sin abrir sesión y el widget de pasos no sube nada (09/12). Es lo esperado
  hoy: la bici solo suma con un Tabata o una Ruta libre en marcha (spec 020, P2), porque la app solo se conecta a los
  sensores durante una sesión. Que los aparatos estén memorizados solo sirve para que se conecten solos al empezar.
- Además, con la sesión en marcha el widget no sube mientras se pedalea: se refresca al guardar la sesión y, desde
  el podómetro, solo cuando hay pasos andando (que en la estática no hay).
- Lo que quiere el usuario: pedalear sin tocar la app y que los pasos de bici del día suban solos.

## Decisión del usuario (2026-12-09, 14.º hilo)
- **D1** «Sí, escríbela» a la propuesta: el servicio del podómetro escucha el cadenciómetro Bluetooth memorizado en
  bajo consumo; al pedalear se conecta y cuenta las vueltas con el contador del sensor; al parar se desconecta. No
  crea sesión ni sale en el Historial. Solo Bluetooth (no ANT+).

## Propuestas del agente (por defecto si el usuario no dice otra cosa)
- **P1 Conexión que espera al sensor, sin escanear.** A cada cadenciómetro memorizado con señal Bluetooth se le deja
  una conexión «en espera» (la de Android que conecta sola cuando el aparato aparece). El sensor duerme en reposo y
  se despierta al mover la biela; entonces Android conecta. No hay escaneo continuo: es lo que menos batería gasta.
- **P2 Contar vueltas, no promediar rpm.** Se usa el **contador de vueltas acumuladas** que manda el sensor (como
  pedía la spec 020, P3): las vueltas son exactas aunque se pierdan paquetes. 1 vuelta = 2 pasos (spec 020, D1).
- **P3 Sin perder el arranque.** Entre que se empieza a pedalear y que conecta pasan unos segundos. Si el contador
  del sensor sigue la cuenta de la última conexión (no ha bajado, han pasado 30 min o menos y no supone más de 200
  rpm), esas vueltas también cuentan. Si no, la primera lectura solo fija la base.
- **P4 Con los sensores de la app en marcha, cuenta por ellos (cambiada el 2026-12-09, 15.º hilo: «Sí, cámbialo»).**
  Mientras la app usa los sensores (portada, Tabata, Ruta libre esperando el play o grabando, Dispositivos), la
  escucha suelta su conexión (muchos sensores aceptan una sola) y toma el contador de vueltas de la conexión de la
  app. Así cuenta aunque la app esté abierta o en segundo plano sin sesión. **En cada minuto con vueltas de una
  sesión y del contador cuenta el mayor de los dos, nunca la suma** (miden el mismo pedaleo; la sesión no ve lo
  pedaleado antes del play, en pausa ni tras terminar). Al apagarse los sensores de la app vuelve a su conexión en
  espera. (Primero era «manda la sesión»; cambiado a «el mayor» el mismo día tras el Tabata de prueba: «Sí,
  cámbialo, pero solo si es la opción correcta».)
  - Motivo: en la primera prueba (1.6.246) la portada arranca los sensores al abrir la app y no los suelta mientras
    la app sigue en memoria; con la P4 antigua («se aparta y no suma») no se contaba nada.
- **P5 Una fila por minuto.** Las vueltas sin sesión se guardan por minuto en una tabla nueva (como los pasos del
  podómetro). Entran en el total del día igual que las de las sesiones: bici del día, minutos con pedaleo (que no
  suman como «caminando», spec 021 P5), tiempo de actividad y barras por hora.
- **P6 El widget sube mientras se pedalea.** Cada minuto con pedaleo (con o sin sesión) se refrescan el widget y el
  aviso «Contando pasos». Fuera del pedaleo, como ahora (cada 5 min si hay pasos).
- **P7 Interruptor en Ajustes → Pasos del día:** «Contar la bici sin abrir sesión», **encendido** por defecto. Solo
  funciona con «Contar pasos todo el día» encendido (vive en el mismo servicio) y con el permiso de Bluetooth.
- **P8 Qué sensores.** Todos los cadenciómetros memorizados que tengan señal Bluetooth (los ANT+ solos no). Si el de
  la estática no está memorizado, se memoriza como siempre en Dispositivos durante una sesión.
- **P9 Calorías de estos minutos** (para la pantalla «Pasos de hoy», spec 021 T-05): sin pulso, por tiempo (MET 6),
  como una salida en bici sin pulso. Sin distancia (en la estática no hay).

## Requisitos
- **RF-1** Cálculo puro con tests: vueltas nuevas desde el contador del sensor (desbordamiento de 16 bits, base,
  P3) y suma de las vueltas sin sesión al resumen del día (P5), el mayor de sesión y contador en cada minuto (P4).
- **RF-2** Tabla de vueltas por minuto y migración de la base, con la copia previa.
- **RF-3** Escucha en el servicio del podómetro (P1, P4, P6) e interruptor en Ajustes (P7).

## Fuera de alcance
- ANT+ sin sesión (exige la radio ANT+ encendida todo el día).
- Pulso sin sesión.
- Crear una sesión o una entrada en el Historial con estas vueltas.
- Días anteriores (historial de pasos): otra spec.
