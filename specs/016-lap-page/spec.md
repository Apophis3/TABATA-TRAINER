# Spec 016 — Ventana «Vueltas»: tiempos y distancias de la vuelta y del total

Estado: **pedida por el usuario en el chat (2026-12-04, ~12:55)**, tras la prueba de la 014. La interfaz la decide el
agente. Rama: `main`. Sustituye, solo en la ventana 3 (vuelta manual en curso), a la spec 006 RF-8.7 y a la spec 011
RF-3.2.

## Motivo (evidencia)
Captura del S22 (2026-12-04, 12:54, «Vuelta manual M4»): **Tiempo 00:03, Distancia 0,69 km y «Vel. media vuelta»
829,8 km/h**. La vuelta M3 acababa de cerrarse (05:53 a 7,1 km/h ≈ 0,69 km): al pulsar NUEVA VUELTA el tiempo de la
vuelta vuelve a 0 en el acto, pero la distancia de la vuelta solo se recalcula con la siguiente lectura de GPS (y el
GPS iba mal: se había activado a mitad). 690 m ÷ 3 s = 828 km/h. Usuario: «Velocidad media de vuelta no me gusta…
tiene un fallo brutal» y «quitaría velocidad máxima y velocidad media de vuelta».

## Decisiones (agente)
- **D1** Casillas, en este orden y **igual a pie y en bici** («para correr es muy similar»):
  Tiempo vuelta · Tiempo total · Distancia vuelta · Distancia total · Velocidad · HR1 · (HR2) · Cadencia · Desnivel +.
  Salen **Vel. media vuelta** y **Vel. máx vuelta** (bici) y **Ritmo vuelta** y **Pasos** (a pie): el ritmo de la
  vuelta tenía el mismo fallo que la velocidad media.
- **D2** (pedido por el usuario, 2026-12-04: «tiempo y tiempo total… colores similares; distancia y distancia
  total… colores muy similares») Cada pareja con su tono: **tiempo en ámbar** (vuelta `#FFC107`, total `#FFE082`,
  más claro) y **distancia en verde** (vuelta `#66BB6A`, total `#C8E6C9`; azul no, se confundiría con el cian de HR2). El resto de casillas, en blanco; el
  pulso, con sus colores de siempre.
- **D3** La cadencia y el desnivel siguen como estaban: cadencia en rpm con cadenciómetro (en bici siempre rpm, «--»
  si no se pedalea) y pasos/min de la vuelta a pie sin él; desnivel + de la vuelta.
- **D4** HR2 solo con un pulsómetro asignado a ese hueco (spec 011, RF-3.7): 8 casillas sin él, 9 con él.
- **D5** La franja «Última vuelta» no cambia (sus datos son de una vuelta ya cerrada y están bien).

## Requisitos
- **RF-1** La ventana 3, en vertical (2 columnas) y en horizontal (3 columnas), muestra las casillas de D1.
- **RF-2** Al pulsar NUEVA VUELTA, la **distancia de la vuelta vuelve a 0 en el acto**, igual que el tiempo (antes se
  quedaba con la de la vuelta anterior hasta la siguiente lectura de GPS).
- **RF-3** Sin dato → «--», nunca 0 (como antes). La velocidad «--» por debajo de 0,5 km/h.

## Fuera de alcance
- Las demás ventanas, la tabla de vueltas (ventana 4) y el detalle de la sesión.
- Que el GPS no vuelva solo al activarlo con la ruta en marcha (hubo que pulsar refrescar): lo evita el aviso de GPS
  de la spec 014 (D7); si sigue pasando, otra spec.
